package kz.airwindow.presentation.compare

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
import kz.airwindow.di.DefaultDispatcher
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.usecase.air.CompareRegionsUseCase
import kz.airwindow.domain.usecase.air.ObserveForecastUseCase
import kz.airwindow.domain.usecase.air.RefreshForecastUseCase
import kz.airwindow.domain.usecase.place.ObservePlacesUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.toUiText
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CompareViewModel @Inject constructor(
    observePlaces: ObservePlacesUseCase,
    observeSettings: ObserveSettingsUseCase,
    private val observeForecast: ObserveForecastUseCase,
    private val refreshForecast: RefreshForecastUseCase,
    private val compareRegions: CompareRegionsUseCase,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val almatyZone = ZoneId.of("Asia/Almaty")
    private val selectedIds = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val retryTrigger = MutableStateFlow(0)
    private val errorState = MutableStateFlow<UiText?>(null)
    private val refreshedIds = mutableSetOf<String>()

    private val baseFlow = combine(
        observePlaces().catch { emit(emptyList()) },
        observeSettings().catch { emit(UserSettings()) },
        selectedIds,
        retryTrigger,
    ) { places, settings, sel, _ ->
        val placeA = places.firstOrNull { it.id == sel.first } ?: places.getOrNull(0)
        val placeB = places.firstOrNull { it.id == sel.second && it.id != placeA?.id }
            ?: places.firstOrNull { it.id != placeA?.id }

        if (placeA != null && refreshedIds.add(placeA.id)) refreshPlace(placeA)
        if (placeB != null && refreshedIds.add(placeB.id)) refreshPlace(placeB)

        Triple(places, settings, placeA to placeB)
    }

    val state: StateFlow<CompareUiState> = baseFlow
        .flatMapLatest { (places, settings, pair) ->
            val placeA = pair.first
            val placeB = pair.second
            if (places.size < 2 || placeA == null || placeB == null) {
                return@flatMapLatest flowOf(CompareUiState(CompareContent.NotEnoughPlaces))
            }
            combine(
                observeForecast(placeA.id).catch { emit(emptyList()) },
                observeForecast(placeB.id).catch { emit(emptyList()) },
                errorState,
            ) { hoursA, hoursB, err ->
                if (hoursA.isEmpty() && hoursB.isEmpty() && err != null) {
                    CompareUiState(CompareContent.Error(err))
                } else if (hoursA.isEmpty() && hoursB.isEmpty()) {
                    CompareUiState(CompareContent.Loading)
                } else {
                    val now = LocalDateTime.now(clock.withZone(almatyZone))
                    val result = compareRegions(
                        placeA = placeA,
                        hoursA = hoursA,
                        placeB = placeB,
                        hoursB = hoursB,
                        metric = settings.metric,
                        limit = settings.activeLimit,
                        now = now,
                    )
                    CompareUiState(
                        CompareContent.Data(
                            places = places,
                            comparison = result,
                            metric = settings.metric,
                            limit = settings.activeLimit,
                        ),
                    )
                }
            }
        }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CompareUiState(),
        )

    fun onEvent(event: CompareEvent) {
        when (event) {
            CompareEvent.Retry -> {
                refreshedIds.clear()
                errorState.value = null
                retryTrigger.update { it + 1 }
            }
            is CompareEvent.SelectPlaceA -> {
                selectedIds.update { it.copy(first = event.placeId) }
            }
            is CompareEvent.SelectPlaceB -> {
                selectedIds.update { it.copy(second = event.placeId) }
            }
        }
    }

    private fun refreshPlace(place: Place) {
        viewModelScope.launch {
            refreshForecast(place, force = false).onFailure { err ->
                errorState.value = err.toUiText()
            }
        }
    }
}
