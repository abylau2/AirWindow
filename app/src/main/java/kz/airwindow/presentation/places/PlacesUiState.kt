package kz.airwindow.presentation.places

import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.presentation.components.UiText
import java.time.LocalTime

sealed interface TileStatus {
    data object Unknown : TileStatus
    data class OpenUntil(val time: LocalTime) : TileStatus
    data class OpensAt(val time: LocalTime) : TileStatus
    data object ClosedToday : TileStatus
}

data class PlaceTile(
    val place: Place,
    val metric: Metric,
    val value: Double?,
    val pm25: Double?,
    val status: TileStatus,
) {
    val isOpen: Boolean
        get() = status is TileStatus.OpenUntil
}

sealed interface PlacesContent {
    data object Loading : PlacesContent
    data object Empty : PlacesContent
    data class Data(
        val tiles: List<PlaceTile>,
        val hour: Float,
        val cleanest: PlaceTile?,
    ) : PlacesContent
    data class Error(val message: UiText) : PlacesContent
}

data class PlacesUiState(
    val content: PlacesContent = PlacesContent.Loading,
    val placeToDelete: Place? = null,
    val snackbar: UiText? = null,
)

sealed interface PlacesEvent {
    data object Retry : PlacesEvent
    data class AskDelete(val place: Place) : PlacesEvent
    data object ConfirmDelete : PlacesEvent
    data object DismissDelete : PlacesEvent
    data object SnackbarShown : PlacesEvent
}
