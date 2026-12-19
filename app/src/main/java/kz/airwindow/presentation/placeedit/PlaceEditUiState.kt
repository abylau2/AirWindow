package kz.airwindow.presentation.placeedit

import kz.airwindow.domain.model.DistrictPreset
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.scene.MapPlacePin

data class PlaceFormData(
    val name: String = "",
    val district: String? = null,
    val lat: String = "",
    val lon: String = "",
    val notify: Boolean = false,
)

data class PlaceEditUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val form: PlaceFormData = PlaceFormData(),
    val initialForm: PlaceFormData = PlaceFormData(),
    val nameError: UiText? = null,
    val latError: UiText? = null,
    val lonError: UiText? = null,
    val isSaving: Boolean = false,
    val isLocating: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val showLocationRationale: Boolean = false,
    val locationDeniedNotice: Boolean = false,
    val snackbar: UiText? = null,
    val savedDone: Boolean = false,
    val discardConfirmed: Boolean = false,
    val hour: Float = 12f,
    val linkText: String = "",
    val isResolvingLink: Boolean = false,
    val linkError: UiText? = null,
    val showMap: Boolean = false,
    val savedPins: List<MapPlacePin> = emptyList(),
) {
    val canSave: Boolean
        get() = form.name.isNotBlank() &&
            form.lat.trim().replace(',', '.').toDoubleOrNull() != null &&
            form.lon.trim().replace(',', '.').toDoubleOrNull() != null &&
            !isSaving

    val isDirty: Boolean
        get() = form != initialForm
}

sealed interface PlaceEditEvent {
    data class NameChanged(val value: String) : PlaceEditEvent
    data class LatChanged(val value: String) : PlaceEditEvent
    data class LonChanged(val value: String) : PlaceEditEvent
    data class SelectPreset(val preset: DistrictPreset) : PlaceEditEvent
    data class RequestLocation(val hasPermission: Boolean) : PlaceEditEvent
    data object DismissLocationRationale : PlaceEditEvent
    data object ConfirmLocationRationale : PlaceEditEvent
    data class LocationPermissionResult(val granted: Boolean) : PlaceEditEvent
    data object Save : PlaceEditEvent
    data object RequestBack : PlaceEditEvent
    data object ConfirmDiscard : PlaceEditEvent
    data object DismissDiscard : PlaceEditEvent
    data object SnackbarShown : PlaceEditEvent
    data class LinkChanged(val value: String) : PlaceEditEvent
    data object ApplyLink : PlaceEditEvent
    data object OpenMap : PlaceEditEvent
    data object CloseMap : PlaceEditEvent
    data class MapPicked(val lat: Double, val lon: Double) : PlaceEditEvent
}
