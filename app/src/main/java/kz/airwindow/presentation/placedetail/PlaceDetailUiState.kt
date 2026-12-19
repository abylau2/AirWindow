package kz.airwindow.presentation.placedetail

import kz.airwindow.domain.model.AirGuidance
import kz.airwindow.domain.model.DayOutlook
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.WindowsResult
import kz.airwindow.presentation.components.UiText
import java.time.LocalDate

sealed interface PlaceDetailContent {
    data object Loading : PlaceDetailContent
    data object Deleted : PlaceDetailContent
    data class Error(val message: UiText) : PlaceDetailContent
    data class Data(
        val place: Place,
        val metric: Metric,
        val limit: Double,
        val windowsResult: WindowsResult,
        val guidance: AirGuidance,
        val dayOutlooks: List<DayOutlook>,
        val today: LocalDate,
        val isRefreshing: Boolean,
    ) : PlaceDetailContent
}

data class PlaceDetailUiState(
    val content: PlaceDetailContent = PlaceDetailContent.Loading,
    val showDeleteDialog: Boolean = false,
    val showNotificationRationale: Boolean = false,
    val notificationDeniedNotice: Boolean = false,
    val snackbar: UiText? = null,
    val deletedDone: Boolean = false,
    val shownOnToday: Boolean = false,
)

sealed interface PlaceDetailEvent {
    data object Retry : PlaceDetailEvent
    data class ToggleNotify(val requested: Boolean, val hasSystemPermission: Boolean) : PlaceDetailEvent
    data object DismissRationale : PlaceDetailEvent
    data object ConfirmRationaleLaunch : PlaceDetailEvent
    data class NotificationPermissionResult(val granted: Boolean) : PlaceDetailEvent
    data object AskDelete : PlaceDetailEvent
    data object ConfirmDelete : PlaceDetailEvent
    data object DismissDelete : PlaceDetailEvent
    data object ShowOnToday : PlaceDetailEvent
    data object NavigatedToToday : PlaceDetailEvent
    data object SnackbarShown : PlaceDetailEvent
}
