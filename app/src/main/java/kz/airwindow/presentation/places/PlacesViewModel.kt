package kz.airwindow.presentation.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.airwindow.R
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.usecase.place.DeletePlaceUseCase
import kz.airwindow.domain.usecase.place.ObservePlacesUseCase
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.toUiText
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlacesViewModel @Inject constructor(
    observePlaces: ObservePlacesUseCase,
    private val deletePlace: DeletePlaceUseCase,
) : ViewModel() {

    private val retry = MutableStateFlow(0)
    private val local = MutableStateFlow(LocalUi())

    val state: StateFlow<PlacesUiState> = retry
        .flatMapLatest {
            observePlaces()
                .map<List<Place>, PlacesContent> { list ->
                    if (list.isEmpty()) PlacesContent.Empty
                    else PlacesContent.Data(list)
                }
                .catch { err -> emit(PlacesContent.Error(err.toUiText())) }
        }
        .combine(local) { content, l ->
            PlacesUiState(
                content = content,
                placeToDelete = l.placeToDelete,
                snackbar = l.snackbar,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlacesUiState(),
        )

    fun onEvent(event: PlacesEvent) {
        when (event) {
            PlacesEvent.Retry -> retry.update { it + 1 }
            is PlacesEvent.AskDelete -> local.update { it.copy(placeToDelete = event.place) }
            PlacesEvent.DismissDelete -> local.update { it.copy(placeToDelete = null) }
            PlacesEvent.ConfirmDelete -> confirmDelete()
            PlacesEvent.SnackbarShown -> local.update { it.copy(snackbar = null) }
        }
    }

    private fun confirmDelete() {
        val target = local.value.placeToDelete ?: return
        local.update { it.copy(placeToDelete = null) }
        viewModelScope.launch {
            deletePlace(target.id).fold(
                onSuccess = {
                    local.update { it.copy(snackbar = UiText.StringResource(R.string.places_deleted)) }
                },
                onFailure = { err ->
                    local.update { it.copy(snackbar = err.toUiText()) }
                },
            )
        }
    }

    private data class LocalUi(
        val placeToDelete: Place? = null,
        val snackbar: UiText? = null,
    )
}
