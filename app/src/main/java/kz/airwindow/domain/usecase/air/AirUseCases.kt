package kz.airwindow.domain.usecase.air

import kotlinx.coroutines.flow.Flow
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
