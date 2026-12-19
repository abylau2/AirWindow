package kz.airwindow.presentation.placedetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.airwindow.R
import kz.airwindow.di.DefaultDispatcher
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.usecase.air.ComputeDayOutlooksUseCase
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.EvaluateAirGuidanceUseCase
import kz.airwindow.domain.usecase.air.ObserveForecastUseCase
import kz.airwindow.domain.usecase.air.RefreshForecastUseCase
import kz.airwindow.domain.usecase.place.DeletePlaceUseCase
import kz.airwindow.domain.usecase.place.ObservePlacesUseCase
import kz.airwindow.domain.usecase.place.UpdatePlaceUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import kz.airwindow.domain.usecase.settings.SetSelectedPlaceUseCase
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.toUiText
import kz.airwindow.presentation.navigation.Route
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlaceDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observePlaces: ObservePlacesUseCase,
    observeSettings: ObserveSettingsUseCase,
    private val observeForecast: ObserveForecastUseCase,
    private val refreshForecast: RefreshForecastUseCase,
    private val computeWindows: ComputeWindowsUseCase,
    private val evaluateGuidance: EvaluateAirGuidanceUseCase,
    private val computeDayOutlooks: ComputeDayOutlooksUseCase,
    private val updatePlace: UpdatePlaceUseCase,
    private val deletePlace: DeletePlaceUseCase,
    private val setSelectedPlace: SetSelectedPlaceUseCase,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val placeId: String = savedStateHandle.get<String>(Route.PlaceDetail.ARG_PLACE_ID).orEmpty()
    private val retryTrigger = MutableStateFlow(0)
    private val local = MutableStateFlow(LocalUi())

    private var currentPlace: Place? = null
    private var hasFetched = false

    private val baseFlow = combine(
        observePlaces().catch { emit(emptyList()) },
        observeSettings().catch { emit(UserSettings()) },
        retryTrigger,
    ) { places, settings, _ ->
        val place = places.firstOrNull { it.id == placeId }
        currentPlace = place
        if (place != null && !hasFetched) {
            hasFetched = true
            fetch(place, force = false)
        }
        place to settings
    }

    val state: StateFlow<PlaceDetailUiState> = baseFlow
        .flatMapLatest { (place, settings) ->
            if (place == null) {
                flowOf(Triple(null, settings, emptyList()))
            } else {
                observeForecast(place.id)
                    .catch { err ->
                        local.update { it.copy(error = err.toUiText()) }
                        emit(emptyList())
                    }
                    .combine(flowOf(place to settings)) { hours, ps ->
                        Triple(ps.first, ps.second, hours)
                    }
            }
        }
        .combine(local) { (place, settings, hours), l ->
            val content = when {
                place == null && l.deletedDone -> PlaceDetailContent.Deleted
                place == null -> PlaceDetailContent.Deleted
                l.error != null && hours.isEmpty() -> PlaceDetailContent.Error(l.error)
                else -> {
                    val now = LocalDateTime.now(clock)
                    val result = computeWindows(hours, settings.metric, settings.activeLimit, now)
                    val guidance = evaluateGuidance(
                        currentHour = result.slice.firstOrNull(),
                        windowsResult = result,
                        metric = settings.metric,
                        limit = settings.activeLimit,
                    )
                    val outlooks = computeDayOutlooks(hours, settings.metric, settings.activeLimit, now)
                    PlaceDetailContent.Data(
                        place = place,
                        metric = settings.metric,
                        limit = settings.activeLimit,
                        windowsResult = result,
                        guidance = guidance,
                        dayOutlooks = outlooks,
                        today = now.toLocalDate(),
                        isRefreshing = l.isRefreshing,
                    )
                }
            }
            PlaceDetailUiState(
                content = content,
                showDeleteDialog = l.showDeleteDialog,
                showNotificationRationale = l.showNotificationRationale,
                notificationDeniedNotice = l.notificationDeniedNotice,
                snackbar = l.snackbar,
                deletedDone = l.deletedDone,
                shownOnToday = l.shownOnToday,
            )
        }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlaceDetailUiState(),
        )

    fun onEvent(event: PlaceDetailEvent) {
        when (event) {
            PlaceDetailEvent.Retry -> {
                val place = currentPlace ?: return
                fetch(place, force = true)
            }
            is PlaceDetailEvent.ToggleNotify -> {
                if (!event.requested) {
                    setNotify(enabled = false)
                } else if (event.hasSystemPermission) {
                    setNotify(enabled = true)
                } else {
                    local.update { it.copy(showNotificationRationale = true) }
                }
            }
            PlaceDetailEvent.DismissRationale -> {
                local.update {
                    it.copy(
                        showNotificationRationale = false,
                        notificationDeniedNotice = true,
                    )
                }
            }
            PlaceDetailEvent.ConfirmRationaleLaunch -> {
                local.update { it.copy(showNotificationRationale = false) }
            }
            is PlaceDetailEvent.NotificationPermissionResult -> {
                if (event.granted) {
                    local.update { it.copy(notificationDeniedNotice = false) }
                    setNotify(enabled = true)
                } else {
                    local.update { it.copy(notificationDeniedNotice = true) }
                }
            }
            PlaceDetailEvent.AskDelete -> local.update { it.copy(showDeleteDialog = true) }
            PlaceDetailEvent.DismissDelete -> local.update { it.copy(showDeleteDialog = false) }
            PlaceDetailEvent.ConfirmDelete -> confirmDelete()
            PlaceDetailEvent.ShowOnToday -> {
                viewModelScope.launch {
                    setSelectedPlace(placeId)
                    local.update { it.copy(shownOnToday = true) }
                }
            }
            PlaceDetailEvent.NavigatedToToday -> local.update { it.copy(shownOnToday = false) }
            PlaceDetailEvent.SnackbarShown -> local.update { it.copy(snackbar = null) }
        }
    }

    private fun fetch(place: Place, force: Boolean) {
        viewModelScope.launch {
            local.update { it.copy(isRefreshing = true, error = null) }
            refreshForecast(place, force).fold(
                onSuccess = {
                    local.update { it.copy(isRefreshing = false, error = null) }
                },
                onFailure = { err ->
                    local.update {
                        it.copy(
                            isRefreshing = false,
                            error = err.toUiText(),
                            snackbar = err.toUiText(),
                        )
                    }
                },
            )
        }
    }

    private fun setNotify(enabled: Boolean) {
        val place = currentPlace ?: return
        viewModelScope.launch {
            updatePlace(place.copy(notify = enabled, updatedAt = clock.millis())).fold(
                onSuccess = {
                    local.update {
                        it.copy(
                            notificationDeniedNotice = false,
                            snackbar = UiText.StringResource(
                                if (enabled) R.string.detail_notify_turned_on
                                else R.string.detail_notify_turned_off,
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    local.update { it.copy(snackbar = err.toUiText()) }
                },
            )
        }
    }

    private fun confirmDelete() {
        local.update { it.copy(showDeleteDialog = false) }
        viewModelScope.launch {
            deletePlace(placeId).fold(
                onSuccess = { local.update { it.copy(deletedDone = true) } },
                onFailure = { err -> local.update { it.copy(snackbar = err.toUiText()) } },
            )
        }
    }

    private data class LocalUi(
        val isRefreshing: Boolean = false,
        val error: UiText? = null,
        val showDeleteDialog: Boolean = false,
        val showNotificationRationale: Boolean = false,
        val notificationDeniedNotice: Boolean = false,
        val snackbar: UiText? = null,
        val deletedDone: Boolean = false,
        val shownOnToday: Boolean = false,
    )
}
