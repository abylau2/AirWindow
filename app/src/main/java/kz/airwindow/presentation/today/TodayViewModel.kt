package kz.airwindow.presentation.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.airwindow.R
import kz.airwindow.di.DefaultDispatcher
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.ObserveForecastUseCase
import kz.airwindow.domain.usecase.air.RefreshForecastUseCase
import kz.airwindow.domain.usecase.place.ObservePlacesUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import kz.airwindow.domain.usecase.settings.SetLimitUseCase
import kz.airwindow.domain.usecase.settings.SetSelectedPlaceUseCase
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.toUiText
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    observePlaces: ObservePlacesUseCase,
    observeSettings: ObserveSettingsUseCase,
    private val observeForecast: ObserveForecastUseCase,
    private val refreshForecast: RefreshForecastUseCase,
    private val computeWindows: ComputeWindowsUseCase,
    private val setLimit: SetLimitUseCase,
    private val setSelectedPlace: SetSelectedPlaceUseCase,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val almatyZone = ZoneId.of("Asia/Almaty")
    private val retryTrigger = MutableStateFlow(0)
    private val limitOverride = MutableStateFlow<Pair<Metric, Double>?>(null)
    private val localMeta = MutableStateFlow(LocalMeta())

    private var activePlace: Place? = null
    private var lastLoadedPlaceId: String? = null
    private var activeMetric: Metric = Metric.PM25

    init {
        viewModelScope.launch {
            limitOverride
                .filterNotNull()
                .debounce(300L)
                .distinctUntilChanged()
                .collect { (metric, value) ->
                    when (metric) {
                        Metric.PM25 -> setLimit.pm25(value)
                        Metric.US_AQI -> setLimit.usAqi(value.toInt())
                    }
                }
        }
    }

    private val placesAndSettings = combine(
        observePlaces().catch { emit(emptyList()) },
        observeSettings().catch { emit(UserSettings()) },
    ) { places, settings ->
        activeMetric = settings.metric
        val selected = places.firstOrNull { it.id == settings.selectedPlaceId } ?: places.firstOrNull()
        activePlace = selected
        if (selected != null && selected.id != lastLoadedPlaceId) {
            lastLoadedPlaceId = selected.id
            triggerRefresh(selected, force = false)
        }
        Triple(places, settings, selected)
    }

    private val forecastFlow = combine(placesAndSettings, retryTrigger) { triple, _ -> triple }
        .flatMapLatest { (places, settings, selected) ->
            if (selected == null) {
                flowOf(ForecastBundle(places, settings, null, emptyList()))
            } else {
                observeForecast(selected.id)
                    .map { hours -> ForecastBundle(places, settings, selected, hours) }
                    .catch { err ->
                        localMeta.update { it.copy(lastError = err.toUiText()) }
                        emit(ForecastBundle(places, settings, selected, emptyList()))
                    }
            }
        }

    val state: StateFlow<TodayUiState> = combine(
        forecastFlow,
        limitOverride,
        localMeta,
    ) { bundle, override, meta ->
        val selected = bundle.selectedPlace
        if (selected == null) {
            return@combine TodayUiState(
                content = TodayContent.Empty,
                snackbar = meta.snackbar,
            )
        }
        val metric = bundle.settings.metric
        val limit = if (override != null && override.first == metric) {
            override.second
        } else {
            bundle.settings.activeLimit
        }
        val now = LocalDateTime.now(clock.withZone(almatyZone))

        val content = when {
            bundle.hours.isEmpty() && meta.isRefreshing -> TodayContent.Loading
            bundle.hours.isEmpty() && meta.lastError != null -> TodayContent.Error(meta.lastError)
            bundle.hours.isEmpty() -> TodayContent.Loading
            else -> {
                val windows = computeWindows(bundle.hours, metric, limit, now)
                val fetchedAt = bundle.hours.maxOfOrNull { it.fetchedAt }
                val isStale = fetchedAt != null && (clock.millis() - fetchedAt) > STALE_THRESHOLD_MS
                TodayContent.Data(
                    selectedPlace = selected,
                    places = bundle.places,
                    now = now,
                    currentHour = windows.slice.firstOrNull(),
                    windowsResult = windows,
                    metric = metric,
                    limit = limit,
                    fetchedAt = fetchedAt,
                    isRefreshing = meta.isRefreshing,
                    isOfflineBanner = meta.offlineBanner,
                    isStale = isStale,
                )
            }
        }
        TodayUiState(content = content, snackbar = meta.snackbar)
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TodayUiState(),
        )

    fun onEvent(event: TodayEvent) {
        when (event) {
            TodayEvent.Retry -> {
                activePlace?.let { triggerRefresh(it, force = true) }
                retryTrigger.update { it + 1 }
            }
            TodayEvent.Refresh -> {
                activePlace?.let { triggerRefresh(it, force = true) }
            }
            is TodayEvent.SelectPlace -> {
                viewModelScope.launch {
                    setSelectedPlace(event.placeId)
                }
            }
            is TodayEvent.LimitChanged -> {
                limitOverride.value = activeMetric to event.value
            }
            TodayEvent.SnackbarShown -> {
                localMeta.update { it.copy(snackbar = null) }
            }
        }
    }

    private fun triggerRefresh(place: Place, force: Boolean) {
        viewModelScope.launch {
            localMeta.update { it.copy(isRefreshing = true, lastError = null) }
            val result = refreshForecast(place, force)
            result.fold(
                onSuccess = {
                    localMeta.update {
                        it.copy(isRefreshing = false, offlineBanner = false, lastError = null)
                    }
                },
                onFailure = { error ->
                    localMeta.update {
                        it.copy(
                            isRefreshing = false,
                            offlineBanner = true,
                            lastError = error.toUiText(),
                            snackbar = if (force) error.toUiText()
                            else UiText.StringResource(R.string.err_load_forecast),
                        )
                    }
                },
            )
        }
    }

    private data class ForecastBundle(
        val places: List<Place>,
        val settings: UserSettings,
        val selectedPlace: Place?,
        val hours: List<HourPoint>,
    )

    private data class LocalMeta(
        val isRefreshing: Boolean = false,
        val offlineBanner: Boolean = false,
        val lastError: UiText? = null,
        val snackbar: UiText? = null,
    )

    private companion object {
        const val STALE_THRESHOLD_MS = 3L * 60L * 60L * 1000L // 3 hours
    }
}
