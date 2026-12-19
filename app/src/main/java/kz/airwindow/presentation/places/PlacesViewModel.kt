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
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.ObserveForecastUseCase
import kz.airwindow.domain.usecase.air.RefreshForecastUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import kz.airwindow.presentation.components.scene.pm25FromAqi
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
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
    observeForecast: ObserveForecastUseCase,
    private val refreshForecast: RefreshForecastUseCase,
    computeWindows: ComputeWindowsUseCase,
    observeSettings: ObserveSettingsUseCase,
    clock: Clock,
) : ViewModel() {

    private val retry = MutableStateFlow(0)
    private val local = MutableStateFlow(LocalUi())
    private val inFlightIds = mutableSetOf<String>()

    val state: StateFlow<PlacesUiState> = retry
        .flatMapLatest {
            observePlaces()
                .flatMapLatest { list ->
                    if (list.isEmpty()) {
                        flowOf<PlacesContent>(PlacesContent.Empty)
                    } else {
                        list.forEach { refreshIfStale(it) }
                        val forecasts = list.map { place ->
                            observeForecast(place.id)
                                .catch { emit(emptyList()) }
                                .map { hours -> place to hours }
                        }
                        combine(combine(forecasts) { it.toList() }, observeSettings()) { pairs, settings ->
                            val now = LocalDateTime.now(clock)
                            val tiles = pairs.map { (place, hours) ->
                                buildTile(place, hours, settings, now, computeWindows)
                            }
                            PlacesContent.Data(
                                tiles = tiles,
                                hour = now.hour + now.minute / 60f,
                                cleanest = tiles.filter { it.value != null }.minByOrNull { it.value ?: Double.MAX_VALUE },
                            )
                        }
                    }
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

    private fun buildTile(
        place: Place,
        hours: List<HourPoint>,
        settings: UserSettings,
        now: LocalDateTime,
        computeWindows: ComputeWindowsUseCase,
    ): PlaceTile {
        val metric = settings.metric
        val current = hours.firstOrNull { it.time == now.truncatedTo(ChronoUnit.HOURS) }
        val pm25 = current?.pm25 ?: pm25FromAqi(current?.usAqi)
        val status = if (hours.isEmpty()) {
            TileStatus.Unknown
        } else {
            val result = computeWindows(hours, metric, settings.activeLimit, now)
            if (result.slice.isEmpty() || result.allMissing) {
                TileStatus.Unknown
            } else {
                val openNow = result.windows.firstOrNull { it.contains(now) }
                val next = result.next
                when {
                    openNow != null -> TileStatus.OpenUntil(openNow.endExclusive.toLocalTime())
                    next != null -> TileStatus.OpensAt(next.start.toLocalTime())
                    else -> TileStatus.ClosedToday
                }
            }
        }
        return PlaceTile(place, metric, current?.valueFor(metric), pm25, status)
    }

    private fun refreshIfStale(place: Place) {
        if (!inFlightIds.add(place.id)) return
        viewModelScope.launch {
            try {
                refreshForecast(place, force = false)
            } finally {
                inFlightIds.remove(place.id)
            }
        }
    }

    private data class LocalUi(
        val placeToDelete: Place? = null,
        val snackbar: UiText? = null,
    )
}
