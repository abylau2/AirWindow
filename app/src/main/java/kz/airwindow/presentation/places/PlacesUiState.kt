package kz.airwindow.presentation.places

import kz.airwindow.domain.model.Place
import kz.airwindow.presentation.components.UiText

sealed interface PlacesContent {
    data object Loading : PlacesContent
    data object Empty : PlacesContent
    data class Data(val places: List<Place>) : PlacesContent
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
