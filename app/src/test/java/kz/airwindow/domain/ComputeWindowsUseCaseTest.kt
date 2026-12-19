package kz.airwindow.domain

import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ComputeWindowsUseCaseTest {

    private val useCase = ComputeWindowsUseCase()
    private val now = LocalDateTime.of(2026, 12, 19, 10, 15)
    private val startHour = LocalDateTime.of(2026, 12, 19, 10, 0)

    private fun hours(values: List<Double?>, missingIndices: Set<Int> = emptySet()): List<HourPoint> =
        values.mapIndexedNotNull { idx, pm ->
            if (idx in missingIndices) null
            else HourPoint(
                time = startHour.plusHours(idx.toLong()),
                pm25 = pm,
                pm10 = pm?.times(1.5),
                usAqi = pm?.times(3)?.toInt(),
                fetchedAt = 0L,
            )
        }

    @Test
    fun `all hours below limit produces single 24h window`() {
        val result = useCase(hours(List(24) { 10.0 }), Metric.PM25, 15.0, now)
        assertEquals(1, result.windows.size)
        assertEquals(24, result.openHours)
        assertEquals(24, result.longest?.hours)
        assertFalse(result.allMissing)
        assertNotNull(result.next)
    }

    @Test
    fun `all hours above limit produces no windows and finds cleanest hour`() {
        val vals = List(24) { idx -> if (idx == 17) 18.0 else 40.0 }
        val result = useCase(hours(vals), Metric.PM25, 15.0, now)
        assertTrue(result.windows.isEmpty())
        assertNull(result.next)
        assertEquals(0, result.openHours)
        assertEquals(startHour.plusHours(17), result.cleanestHour?.time)
        assertEquals(18.0, result.cleanestValue ?: -1.0, 0.001)
    }

    @Test
    fun `value exactly equal to limit counts as open`() {
        val vals = List(24) { idx -> if (idx in 2..4) 15.0 else 30.0 }
        val result = useCase(hours(vals), Metric.PM25, 15.0, now)
        assertEquals(1, result.windows.size)
        assertEquals(3, result.openHours)
        assertEquals(startHour.plusHours(2), result.windows.first().start)
        assertEquals(startHour.plusHours(5), result.windows.first().endExclusive)
    }

    @Test
    fun `null value splits window into two`() {
        val vals = List(24) { idx ->
            when (idx) {
                0, 1, 3, 4 -> 10.0
                2 -> null
                else -> 40.0
            }
        }
        val result = useCase(hours(vals), Metric.PM25, 15.0, now)
        assertEquals(2, result.windows.size)
        assertEquals(4, result.openHours)
        assertEquals(1, result.gaps)
    }

    @Test
    fun `missing hour timestamp splits window into two`() {
        val vals = List(24) { idx -> if (idx in 0..4) 10.0 else 40.0 }
        val result = useCase(hours(vals, missingIndices = setOf(2)), Metric.PM25, 15.0, now)
        assertEquals(2, result.windows.size)
        assertEquals(4, result.openHours)
    }

    @Test
    fun `now inside active window returns it as next`() {
        val vals = List(24) { idx -> if (idx in 0..2) 12.0 else 50.0 }
        val result = useCase(hours(vals), Metric.PM25, 15.0, now)
        assertNotNull(result.next)
        assertTrue(result.next?.contains(now) == true)
    }

    @Test
    fun `all null values marks allMissing true`() {
        val result = useCase(hours(List(24) { null }), Metric.PM25, 15.0, now)
        assertTrue(result.allMissing)
        assertTrue(result.windows.isEmpty())
        assertEquals(24, result.gaps)
    }
}
