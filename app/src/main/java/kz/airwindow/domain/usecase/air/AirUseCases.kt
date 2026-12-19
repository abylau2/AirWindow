package kz.airwindow.domain.usecase.air

import kotlinx.coroutines.flow.Flow
import kz.airwindow.domain.model.ActivityAdvice
import kz.airwindow.domain.model.ActivityKind
import kz.airwindow.domain.model.ActivityLevel
import kz.airwindow.domain.model.AirGuidance
import kz.airwindow.domain.model.AirScaleStatus
import kz.airwindow.domain.model.AirSeverity
import kz.airwindow.domain.model.DayOutlook
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.VentWindow
import kz.airwindow.domain.model.WindowsResult
import kz.airwindow.domain.repository.AirRepository
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

class ComputeWindowsUseCase @Inject constructor() {
    operator fun invoke(
        hours: List<HourPoint>,
        metric: Metric,
        limit: Double,
        now: LocalDateTime,
    ): WindowsResult {
        val from = now.truncatedTo(ChronoUnit.HOURS)
        val end = from.plusHours(24)
        val slice = hours
            .filter { !it.time.isBefore(from) && it.time.isBefore(end) }
            .sortedBy { it.time }

        val windows = mutableListOf<VentWindow>()
        var run = emptyList<Pair<HourPoint, Double>>()

        fun flush() {
            if (run.isNotEmpty()) {
                val values = run.map { it.second }
                windows += VentWindow(
                    start = run.first().first.time,
                    endExclusive = run.last().first.time.plusHours(1),
                    avgValue = values.average(),
                    maxValue = values.maxOrNull() ?: values.average(),
                )
            }
            run = emptyList()
        }

        for (hour in slice) {
            val value = hour.valueFor(metric)
            val contiguous = run.lastOrNull()?.first?.time?.plusHours(1) == hour.time
            if (run.isNotEmpty() && !contiguous) {
                flush()
            }
            if (value != null && value <= limit) {
                run = run + (hour to value)
            } else {
                flush()
            }
        }
        flush()

        val validPairs = slice.mapNotNull { h -> h.valueFor(metric)?.let { h to it } }
        val cleanest = validPairs.minByOrNull { it.second }
        val gaps = slice.count { it.valueFor(metric) == null }

        return WindowsResult(
            slice = slice,
            windows = windows,
            next = windows.firstOrNull { it.endExclusive.isAfter(now) },
            longest = windows.maxByOrNull { it.hours },
            cleanestHour = cleanest?.first,
            cleanestValue = cleanest?.second,
            openHours = windows.sumOf { it.hours },
            gaps = gaps,
            allMissing = validPairs.isEmpty(),
        )
    }
}

class ObserveForecastUseCase @Inject constructor(
    private val airRepository: AirRepository,
) {
    operator fun invoke(placeId: String): Flow<List<HourPoint>> =
        airRepository.observeForecast(placeId)
}

class RefreshForecastUseCase @Inject constructor(
    private val airRepository: AirRepository,
) {
    suspend operator fun invoke(place: Place, force: Boolean = false): Result<List<HourPoint>> =
        airRepository.refreshForecast(place, force)
}

data class ComparisonResult(
    val placeA: Place,
    val placeB: Place,
    val resultA: WindowsResult,
    val resultB: WindowsResult,
    val hoursDiff: Int,
    val betterPlaceName: String?,
)

class CompareRegionsUseCase @Inject constructor(
    private val computeWindows: ComputeWindowsUseCase,
) {
    operator fun invoke(
        placeA: Place,
        hoursA: List<HourPoint>,
        placeB: Place,
        hoursB: List<HourPoint>,
        metric: Metric,
        limit: Double,
        now: LocalDateTime,
    ): ComparisonResult {
        val resultA = computeWindows(hoursA, metric, limit, now)
        val resultB = computeWindows(hoursB, metric, limit, now)
        val diff = resultA.openHours - resultB.openHours
        val better = when {
            diff > 0 -> placeA.name
            diff < 0 -> placeB.name
            else -> null
        }
        return ComparisonResult(
            placeA = placeA,
            placeB = placeB,
            resultA = resultA,
            resultB = resultB,
            hoursDiff = kotlin.math.abs(diff),
            betterPlaceName = better,
        )
    }
}

class EvaluateAirGuidanceUseCase @Inject constructor() {
    operator fun invoke(
        currentHour: HourPoint?,
        windowsResult: WindowsResult,
        metric: Metric,
        limit: Double,
    ): AirGuidance {
        val currentValue = currentHour?.valueFor(metric)
        val pm25Approx = currentHour?.pm25 ?: aqiToPm25(currentHour?.usAqi)

        val scale = computeScale(currentValue, pm25Approx, metric)

        if (currentValue == null && pm25Approx == null) {
            return AirGuidance(scale = scale, activities = emptyList())
        }

        val nextStart = windowsResult.next?.start
        val cleanestTime = windowsResult.cleanestHour?.time
        val refPm = pm25Approx ?: currentValue ?: 0.0

        val ventLevel = when {
            currentValue == null -> ActivityLevel.CAUTION
            currentValue <= limit -> ActivityLevel.GOOD
            currentValue <= limit * 1.25 -> ActivityLevel.CAUTION
            else -> ActivityLevel.AVOID
        }
        val walkLevel = when {
            refPm <= 25.0 -> ActivityLevel.GOOD
            refPm <= 45.0 -> ActivityLevel.CAUTION
            else -> ActivityLevel.AVOID
        }
        val sportLevel = when {
            refPm <= WHO_PM25_LIMIT -> ActivityLevel.GOOD
            refPm <= 30.0 -> ActivityLevel.CAUTION
            else -> ActivityLevel.AVOID
        }
        val maskLevel = when {
            refPm <= 35.0 -> ActivityLevel.GOOD
            refPm <= 55.0 -> ActivityLevel.CAUTION
            else -> ActivityLevel.AVOID
        }

        val activities = listOf(
            ActivityAdvice(
                kind = ActivityKind.VENTILATE,
                level = ventLevel,
                bestHour = if (ventLevel == ActivityLevel.GOOD) null else (nextStart ?: cleanestTime),
            ),
            ActivityAdvice(
                kind = ActivityKind.WALK,
                level = walkLevel,
                bestHour = if (walkLevel == ActivityLevel.GOOD) null else cleanestTime,
            ),
            ActivityAdvice(
                kind = ActivityKind.SPORT,
                level = sportLevel,
                bestHour = if (sportLevel == ActivityLevel.GOOD) null else cleanestTime,
            ),
            ActivityAdvice(
                kind = ActivityKind.MASK,
                level = maskLevel,
                bestHour = null,
            ),
        )
        return AirGuidance(scale = scale, activities = activities)
    }

    private fun computeScale(
        value: Double?,
        pm25Approx: Double?,
        metric: Metric,
    ): AirScaleStatus {
        if (value == null) {
            return AirScaleStatus(
                severity = AirSeverity.UNKNOWN,
                progress = 0f,
                whoRatio = null,
                pm25Approx = pm25Approx,
            )
        }
        val (b1, b2, b3, b4) = when (metric) {
            Metric.PM25 -> listOf(15.0, 35.0, 55.0, 100.0)
            Metric.US_AQI -> listOf(50.0, 100.0, 150.0, 250.0)
        }
        val severity = when {
            value <= b1 -> AirSeverity.CLEAN
            value <= b2 -> AirSeverity.MODERATE
            value <= b3 -> AirSeverity.SMOG
            else -> AirSeverity.HAZARDOUS
        }
        val progress = when {
            value <= 0.0 -> 0f
            value <= b1 -> (0.25 * (value / b1)).toFloat()
            value <= b2 -> (0.25 + 0.25 * ((value - b1) / (b2 - b1))).toFloat()
            value <= b3 -> (0.50 + 0.25 * ((value - b2) / (b3 - b2))).toFloat()
            else -> (0.75 + 0.25 * ((value - b3) / (b4 - b3)).coerceAtMost(1.0)).toFloat()
        }.coerceIn(0.03f, 0.97f)

        val whoRatio = pm25Approx?.let { it / WHO_PM25_LIMIT }
        return AirScaleStatus(
            severity = severity,
            progress = progress,
            whoRatio = whoRatio,
            pm25Approx = pm25Approx,
        )
    }

    private fun aqiToPm25(aqi: Int?): Double? {
        if (aqi == null) return null
        val table = listOf(
            doubleArrayOf(0.0, 50.0, 0.0, 9.0),
            doubleArrayOf(51.0, 100.0, 9.1, 35.4),
            doubleArrayOf(101.0, 150.0, 35.5, 55.4),
            doubleArrayOf(151.0, 200.0, 55.5, 125.4),
            doubleArrayOf(201.0, 300.0, 125.5, 225.4),
        )
        val row = table.firstOrNull { aqi <= it[1] } ?: return 250.0
        return row[2] + (aqi - row[0]) * (row[3] - row[2]) / (row[1] - row[0])
    }

    companion object {
        const val WHO_PM25_LIMIT = 15.0
    }
}

class ComputeDayOutlooksUseCase @Inject constructor() {
    operator fun invoke(
        hours: List<HourPoint>,
        metric: Metric,
        limit: Double,
        now: LocalDateTime,
    ): List<DayOutlook> {
        val today = now.toLocalDate()
        val grouped = hours
            .filter { !it.time.toLocalDate().isBefore(today) }
            .sortedBy { it.time }
            .groupBy { it.time.toLocalDate() }
            .entries
            .sortedBy { it.key }
            .take(3)

        return grouped.mapNotNull { (date, dayHours) ->
            val valid = dayHours.mapNotNull { h -> h.valueFor(metric)?.let { h to it } }
            if (valid.isEmpty()) return@mapNotNull null

            val windows = mutableListOf<VentWindow>()
            var run = emptyList<Pair<HourPoint, Double>>()
            fun flush() {
                if (run.isNotEmpty()) {
                    val vals = run.map { it.second }
                    windows += VentWindow(
                        start = run.first().first.time,
                        endExclusive = run.last().first.time.plusHours(1),
                        avgValue = vals.average(),
                        maxValue = vals.maxOrNull() ?: vals.average(),
                    )
                }
                run = emptyList()
            }
            for (h in dayHours) {
                val v = h.valueFor(metric)
                val contiguous = run.lastOrNull()?.first?.time?.plusHours(1) == h.time
                if (run.isNotEmpty() && !contiguous) flush()
                if (v != null && v <= limit) {
                    run = run + (h to v)
                } else {
                    flush()
                }
            }
            flush()

            DayOutlook(
                date = date,
                minValue = valid.minOf { it.second },
                maxValue = valid.maxOf { it.second },
                openHours = windows.sumOf { it.hours },
                totalHours = valid.size,
                bestWindow = windows.maxByOrNull { it.hours },
            )
        }
    }
}
