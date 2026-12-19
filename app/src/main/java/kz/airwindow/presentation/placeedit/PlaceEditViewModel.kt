package kz.airwindow.presentation.placeedit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.airwindow.R
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.PlaceValidationResult.CoordError
import kz.airwindow.domain.model.PlaceValidationResult.NameError
import kz.airwindow.domain.repository.LocationProvider
import kz.airwindow.domain.usecase.air.ObserveForecastUseCase
import kz.airwindow.domain.usecase.place.AddPlaceUseCase
import kz.airwindow.domain.usecase.place.GetPlaceUseCase
import kz.airwindow.domain.usecase.place.ObservePlacesUseCase
import kz.airwindow.domain.usecase.place.ResolveMapLinkUseCase
import kz.airwindow.domain.usecase.place.UpdatePlaceUseCase
import kz.airwindow.domain.usecase.place.ValidatePlaceUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import kz.airwindow.domain.usecase.settings.SetSelectedPlaceUseCase
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.scene.MapPlacePin
import kz.airwindow.presentation.components.toUiText
import kz.airwindow.presentation.navigation.Route
import java.time.Clock
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class PlaceEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getPlace: GetPlaceUseCase,
    private val observePlaces: ObservePlacesUseCase,
    private val observeForecast: ObserveForecastUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val addPlace: AddPlaceUseCase,
    private val updatePlace: UpdatePlaceUseCase,
    private val validatePlace: ValidatePlaceUseCase,
    private val setSelectedPlace: SetSelectedPlaceUseCase,
    private val locationProvider: LocationProvider,
    private val resolveMapLink: ResolveMapLinkUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val editingId: String? = savedStateHandle
        .get<String>(Route.PlaceEdit.ARG_PLACE_ID)
        ?.takeIf { it.isNotBlank() }

    private val _state = MutableStateFlow(
        PlaceEditUiState(
            isEditing = editingId != null,
            isLoading = editingId != null,
            hour = LocalTime.now(clock).let { it.hour + it.minute / 60f },
        ),
    )
    val state: StateFlow<PlaceEditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { loadSavedPins() }
        if (editingId != null) {
            viewModelScope.launch {
                val place = getPlace(editingId)
                if (place != null) {
                    val loaded = PlaceFormData(
                        name = place.name,
                        district = place.district,
                        lat = formatCoord(place.lat),
                        lon = formatCoord(place.lon),
                        notify = place.notify,
                    )
                    _state.update {
                        it.copy(
                            isLoading = false,
                            form = loaded,
                            initialForm = loaded,
                        )
                    }
                } else {
                    _state.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun onEvent(event: PlaceEditEvent) {
        when (event) {
            is PlaceEditEvent.NameChanged -> _state.update {
                it.copy(form = it.form.copy(name = event.value), nameError = null)
            }
            is PlaceEditEvent.LatChanged -> _state.update {
                it.copy(form = it.form.copy(lat = event.value, district = null), latError = null)
            }
            is PlaceEditEvent.LonChanged -> _state.update {
                it.copy(form = it.form.copy(lon = event.value, district = null), lonError = null)
            }
            is PlaceEditEvent.SelectPreset -> _state.update {
                val name = if (it.form.name.isBlank()) event.preset.name else it.form.name
                it.copy(
                    form = it.form.copy(
                        name = name,
                        district = event.preset.name,
                        lat = formatCoord(event.preset.lat),
                        lon = formatCoord(event.preset.lon),
                    ),
                    nameError = null,
                    latError = null,
                    lonError = null,
                    locationDeniedNotice = false,
                )
            }
            is PlaceEditEvent.RequestLocation -> {
                if (event.hasPermission) {
                    fetchLocation()
                } else {
                    _state.update { it.copy(showLocationRationale = true) }
                }
            }
            PlaceEditEvent.DismissLocationRationale -> _state.update {
                it.copy(showLocationRationale = false, locationDeniedNotice = true)
            }
            PlaceEditEvent.ConfirmLocationRationale -> _state.update {
                it.copy(showLocationRationale = false)
            }
            is PlaceEditEvent.LocationPermissionResult -> {
                if (event.granted) {
                    _state.update { it.copy(locationDeniedNotice = false) }
                    fetchLocation()
                } else {
                    _state.update { it.copy(locationDeniedNotice = true) }
                }
            }
            PlaceEditEvent.Save -> save()
            is PlaceEditEvent.LinkChanged -> {
                // Вставка — это скачок длины сразу на много символов; при наборе по букве не дёргаем сеть.
                val pasted = "://" in event.value &&
                    event.value.length - _state.value.linkText.length > PASTE_MIN_CHARS
                _state.update { it.copy(linkText = event.value, linkError = null) }
                // Вставили ссылку целиком — сразу ищем в ней координаты, без лишнего нажатия.
                if (pasted) applyLink()
            }
            PlaceEditEvent.ApplyLink -> applyLink()
            PlaceEditEvent.OpenMap -> _state.update { it.copy(showMap = true) }
            PlaceEditEvent.CloseMap -> _state.update { it.copy(showMap = false) }
            is PlaceEditEvent.MapPicked -> _state.update {
                it.copy(showMap = false).withCoordinates(event.lat, event.lon)
            }
            PlaceEditEvent.RequestBack -> {
                if (_state.value.isDirty) {
                    _state.update { it.copy(showDiscardDialog = true) }
                } else {
                    _state.update { it.copy(discardConfirmed = true) }
                }
            }
            PlaceEditEvent.ConfirmDiscard -> _state.update {
                it.copy(showDiscardDialog = false, discardConfirmed = true)
            }
            PlaceEditEvent.DismissDiscard -> _state.update {
                it.copy(showDiscardDialog = false)
            }
            PlaceEditEvent.SnackbarShown -> _state.update { it.copy(snackbar = null) }
        }
    }

    private fun fetchLocation() {
        viewModelScope.launch {
            _state.update { it.copy(isLocating = true) }
            locationProvider.getCurrentLocation().fold(
                onSuccess = { coords ->
                    _state.update {
                        it.copy(
                            isLocating = false,
                            form = it.form.copy(
                                lat = formatCoord(coords.lat),
                                lon = formatCoord(coords.lon),
                                district = null,
                            ),
                            latError = null,
                            lonError = null,
                        )
                    }
                },
                onFailure = {
                    _state.update {
                        it.copy(
                            isLocating = false,
                            snackbar = UiText.StringResource(R.string.edit_location_unavailable),
                        )
                    }
                },
            )
        }
    }

    private fun save() {
        val form = _state.value.form
        val validation = validatePlace(form.name, form.lat, form.lon)
        if (!validation.isValid) {
            _state.update {
                it.copy(
                    nameError = when (validation.nameError) {
                        NameError.EMPTY -> UiText.StringResource(R.string.edit_err_name_empty)
                        NameError.TOO_LONG -> UiText.StringResource(R.string.edit_err_name_long)
                        null -> null
                    },
                    latError = if (validation.latError == CoordError.INVALID) {
                        UiText.StringResource(R.string.edit_err_lat)
                    } else null,
                    lonError = if (validation.lonError == CoordError.INVALID) {
                        UiText.StringResource(R.string.edit_err_lon)
                    } else null,
                )
            }
            return
        }

        val lat = form.lat.trim().replace(',', '.').toDoubleOrNull() ?: return
        val lon = form.lon.trim().replace(',', '.').toDoubleOrNull() ?: return
        val place = Place(
            id = editingId ?: UUID.randomUUID().toString(),
            name = form.name.trim(),
            district = form.district,
            lat = lat,
            lon = lon,
            notify = form.notify,
            updatedAt = clock.millis(),
        )

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            val result = if (editingId == null) addPlace(place) else updatePlace(place)
            result.fold(
                onSuccess = {
                    if (editingId == null) setSelectedPlace(place.id)
                    _state.update {
                        it.copy(
                            isSaving = false,
                            initialForm = it.form,
                            savedDone = true,
                        )
                    }
                },
                onFailure = { err ->
                    _state.update { it.copy(isSaving = false, snackbar = err.toUiText()) }
                },
            )
        }
    }

    private fun applyLink() {
        val text = _state.value.linkText.trim()
        if (text.isEmpty() || _state.value.isResolvingLink) return
        viewModelScope.launch {
            _state.update { it.copy(isResolvingLink = true, linkError = null) }
            resolveMapLink(text).fold(
                onSuccess = { coords ->
                    _state.update {
                        it.copy(
                            isResolvingLink = false,
                            linkText = "",
                            snackbar = UiText.StringResource(R.string.placeedit_link_done),
                        ).withCoordinates(coords.lat, coords.lon)
                    }
                },
                onFailure = {
                    _state.update {
                        it.copy(
                            isResolvingLink = false,
                            linkError = UiText.StringResource(R.string.placeedit_link_error),
                        )
                    }
                },
            )
        }
    }

    private fun PlaceEditUiState.withCoordinates(lat: Double, lon: Double) = copy(
        form = form.copy(lat = formatPrecise(lat), lon = formatPrecise(lon), district = null),
        latError = null,
        lonError = null,
    )

    private fun formatPrecise(value: Double): String =
        String.format(Locale.US, "%.5f", value)

    private suspend fun loadSavedPins() {
        runCatching {
            val settings = observeSettings().first()
            val places = observePlaces().first()
            val nowHour = LocalDateTime.now(clock).truncatedTo(ChronoUnit.HOURS)
            val pins = places.map { p ->
                val hours = observeForecast(p.id).first()
                val cur = hours.firstOrNull { it.time == nowHour }
                val value = cur?.valueFor(settings.metric)
                val clean = value?.let { it <= settings.activeLimit }
                val subtitle = value?.let { AirFormat.metricValueInt(it) }
                MapPlacePin(name = p.name, lat = p.lat, lon = p.lon, isClean = clean, subtitle = subtitle)
            }
            _state.update { it.copy(savedPins = pins) }
        }
    }

    private fun formatCoord(value: Double): String =
        String.format(Locale.US, "%.3f", value)

    private companion object {
        const val PASTE_MIN_CHARS = 8
    }
}
