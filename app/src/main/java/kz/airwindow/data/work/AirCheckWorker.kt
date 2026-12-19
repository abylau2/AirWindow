package kz.airwindow.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.flow.first
import kz.airwindow.presentation.widget.AirWidget
import kz.airwindow.domain.repository.Notifier
import kz.airwindow.domain.repository.PlaceRepository
import kz.airwindow.domain.repository.SettingsRepository
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.RefreshForecastUseCase
import java.time.Clock
import java.time.LocalDateTime
import java.time.LocalTime

@HiltWorker
class AirCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val placeRepository: PlaceRepository,
    private val settingsRepository: SettingsRepository,
    private val refreshForecast: RefreshForecastUseCase,
    private val computeWindows: ComputeWindowsUseCase,
    private val notifier: Notifier,
    private val clock: Clock,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = settingsRepository.settings.first()
        val nowTime = LocalTime.now(clock)
        if (isQuietHour(nowTime, settings.quietFrom, settings.quietTo)) {
            return Result.success()
        }

        val places = placeRepository.observeAll().first().filter { it.notify }
        val now = LocalDateTime.now(clock)

        places.forEach { place ->
            val hours = refreshForecast(place, force = false).getOrNull() ?: return@forEach
            val windows = computeWindows(hours, settings.metric, settings.activeLimit, now)
            val next = windows.next ?: return@forEach
            val key = next.start.toString()
            val lastNotified = settingsRepository.getLastNotifiedWindowStart(place.id)
            if (lastNotified != key && !next.start.isAfter(now.plusHours(3))) {
                notifier.showWindowAlert(
                    place = place,
                    window = next,
                    isNow = next.contains(now),
                    metric = settings.metric,
                )
                settingsRepository.setLastNotifiedWindowStart(place.id, key)
            }
        }
        runCatching { AirWidget().updateAll(applicationContext) }
        return Result.success()
    }

    private fun isQuietHour(now: LocalTime, from: LocalTime, to: LocalTime): Boolean =
        if (from <= to) {
            !now.isBefore(from) && now.isBefore(to)
        } else {
            !now.isBefore(from) || now.isBefore(to)
        }

    companion object {
        const val WORK_NAME = "air_window_periodic_check"
    }
}
