package kz.airwindow.domain

import kz.airwindow.domain.model.ActivityKind
import kz.airwindow.domain.model.ActivityLevel
import kz.airwindow.domain.model.AirSeverity
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.usecase.air.ComputeDayOutlooksUseCase
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.EvaluateAirGuidanceUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class EvaluateAirGuidanceUseCaseTest {
    private val computeWindows = ComputeWindowsUseCase()
    private val evaluateGuidance = EvaluateAirGuidanceUseCase()
    private val computeOutlooks = ComputeDayOutlooksUseCase()

    private fun hourAt(base: LocalDateTime, offsetHours: Long, pm25: Double?, usAqi: Int? = null): HourPoint =
        HourPoint(
            time = base.plusHours(offsetHours),
            pm25 = pm25,
            pm10 = null,
            usAqi = usAqi,
            fetchedAt = 1L,
        )

    @Test
    fun `clean air gives GOOD across all four activities and WHO ratio under 1`() {
        val now = LocalDateTime.of(2026, 12, 20, 9, 0)
        val hours = (0L until 24L).map { hourAt(now, it, pm25 = 8.0, usAqi = 32) }
        val windows = computeWindows(hours, Metric.PM25, 15.0, now)

        val guidance = evaluateGuidance(hours.first(), windows, Metric.PM25, 15.0)

        assertEquals(AirSeverity.CLEAN, guidance.scale.severity)
        assertTrue(guidance.scale.progress in 0.03f..0.25f)
        assertNotNull(guidance.scale.whoRatio)
        assertTrue((guidance.scale.whoRatio ?: 9.0) < 1.0)
        assertEquals(4, guidance.activities.size)
        assertTrue(guidance.activities.all { it.level == ActivityLevel.GOOD })
        assertTrue(guidance.activities.all { it.bestHour == null })
    }

    @Test
    fun `heavy smog advises avoiding ventilation and sport and points to next clean window`() {
        val now = LocalDateTime.of(2026, 12, 20, 9, 0)
        val hours = (0L until 24L).map { idx ->
            val pm = if (idx in 4L..7L) 12.0 else 62.0
            hourAt(now, idx, pm25 = pm, usAqi = if (pm < 20) 48 else 155)
        }
        val windows = computeWindows(hours, Metric.PM25, 25.0, now)

        val guidance = evaluateGuidance(hours.first(), windows, Metric.PM25, 25.0)

        assertEquals(AirSeverity.HAZARDOUS, guidance.scale.severity)
        assertTrue(guidance.scale.progress >= 0.75f)
        val byKind = guidance.activities.associateBy { it.kind }
        assertEquals(ActivityLevel.AVOID, byKind[ActivityKind.VENTILATE]?.level)
        assertEquals(now.plusHours(4), byKind[ActivityKind.VENTILATE]?.bestHour)
        assertEquals(ActivityLevel.AVOID, byKind[ActivityKind.SPORT]?.level)
        assertEquals(ActivityLevel.AVOID, byKind[ActivityKind.MASK]?.level)
        assertNull(byKind[ActivityKind.MASK]?.bestHour)
    }

    @Test
    fun `missing hour yields UNKNOWN scale and empty activities`() {
        val now = LocalDateTime.of(2026, 12, 20, 9, 0)
        val windows = computeWindows(emptyList(), Metric.PM25, 25.0, now)

        val guidance = evaluateGuidance(null, windows, Metric.PM25, 25.0)

        assertEquals(AirSeverity.UNKNOWN, guidance.scale.severity)
        assertTrue(guidance.activities.isEmpty())
    }

    @Test
    fun `day outlooks group 72 hours into three distinct days with best windows`() {
        val now = LocalDateTime.of(2026, 12, 20, 0, 0)
        val hours = (0L until 72L).map { idx ->
            val day = idx / 24
            val pm = when (day) {
                0L -> if (idx % 24 in 11L..15L) 18.0 else 40.0
                1L -> 10.0
                else -> 50.0
            }
            hourAt(now, idx, pm25 = pm)
        }

        val outlooks = computeOutlooks(hours, Metric.PM25, 25.0, now)

        assertEquals(3, outlooks.size)
        assertEquals(5, outlooks[0].openHours)
        assertEquals(18.0, outlooks[0].minValue, 0.01)
        assertEquals(40.0, outlooks[0].maxValue, 0.01)
        assertEquals(24, outlooks[1].openHours)
        assertEquals(0, outlooks[2].openHours)
        assertNull(outlooks[2].bestWindow)
    }
}
