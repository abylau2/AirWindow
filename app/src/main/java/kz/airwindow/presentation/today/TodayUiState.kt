package kz.airwindow.presentation.today

import kz.airwindow.domain.model.AiringAdvice
import kz.airwindow.domain.model.WeatherHour
import kz.airwindow.domain.model.AirGuidance
import kz.airwindow.domain.model.DayOutlook
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.WindowsResult
import kz.airwindow.presentation.components.UiText
import java.time.LocalDateTime

sealed interface TodayContent {
    data object Loading : TodayContent
    data object Empty : TodayContent
    data class Error(val message: UiText) : TodayContent
    data class Data(
        val selectedPlace: Place,
        val places: List<Place>,
        val now: LocalDateTime,
        val currentHour: HourPoint?,
        val windowsResult: WindowsResult,
        val guidance: AirGuidance,
        val outlook: List<DayOutlook>,
        val weather: List<WeatherHour>,
        val airing: AiringAdvice?,
        val metric: Metric,
        val limit: Double,
        val fetchedAt: Long?,
        val isRefreshing: Boolean,
        val isOfflineBanner: Boolean,
        val isStale: Boolean,
    ) : TodayContent
}

data class TodayUiState(
    val content: TodayContent = TodayContent.Loading,
    val airingRemainingSec: Int? = null,
    val snackbar: UiText? = null,
)

sealed interface TodayEvent {
    data object Retry : TodayEvent
    data object Refresh : TodayEvent
    data class SelectPlace(val placeId: String) : TodayEvent
    data class LimitChanged(val value: Double) : TodayEvent
    data object StartAiringTimer : TodayEvent
    data object CancelAiringTimer : TodayEvent
    data object SnackbarShown : TodayEvent
}
