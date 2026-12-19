package kz.airwindow.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.airwindow.domain.model.AuthState
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.usecase.auth.ObserveAuthUseCase
import kz.airwindow.domain.usecase.auth.SignOutUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import kz.airwindow.domain.usecase.settings.SetLimitUseCase
import kz.airwindow.domain.usecase.settings.SetMetricUseCase
import kz.airwindow.domain.usecase.settings.SetQuietHoursUseCase
import kz.airwindow.domain.usecase.settings.SetThemeUseCase
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeSettings: ObserveSettingsUseCase,
    observeAuth: ObserveAuthUseCase,
    private val setMetric: SetMetricUseCase,
    private val setLimit: SetLimitUseCase,
    private val setTheme: SetThemeUseCase,
    private val setQuietHours: SetQuietHoursUseCase,
    private val signOut: SignOutUseCase,
) : ViewModel() {

    private val local = MutableStateFlow(LocalUi())
    private var latestSettings = UserSettings()

    val state: StateFlow<SettingsUiState> = combine(
        observeSettings().catch { emit(UserSettings()) },
        observeAuth().catch { emit(AuthState.SignedOut) },
        local,
    ) { settings, auth, l ->
        latestSettings = settings
        SettingsUiState(
            settings = settings,
            userEmail = (auth as? AuthState.SignedIn)?.user?.email,
            showSignOutDialog = l.showSignOutDialog,
            signedOutDone = l.signedOutDone,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.SelectMetric -> viewModelScope.launch {
                setMetric(if (event.isPm25) Metric.PM25 else Metric.US_AQI)
            }
            is SettingsEvent.LimitPm25Changed -> viewModelScope.launch {
                setLimit.pm25(event.value)
            }
            is SettingsEvent.LimitUsAqiChanged -> viewModelScope.launch {
                setLimit.usAqi(event.value)
            }
            is SettingsEvent.SelectTheme -> viewModelScope.launch {
                val mode = ThemeMode.entries.firstOrNull { it.name == event.name } ?: ThemeMode.SYSTEM
                setTheme(mode)
            }
            is SettingsEvent.ShiftQuietFrom -> viewModelScope.launch {
                val nextFrom = latestSettings.quietFrom.plusHours(event.deltaHours.toLong())
                setQuietHours(nextFrom, latestSettings.quietTo)
            }
            is SettingsEvent.ShiftQuietTo -> viewModelScope.launch {
                val nextTo = latestSettings.quietTo.plusHours(event.deltaHours.toLong())
                setQuietHours(latestSettings.quietFrom, nextTo)
            }
            SettingsEvent.AskSignOut -> local.update { it.copy(showSignOutDialog = true) }
            SettingsEvent.DismissSignOut -> local.update { it.copy(showSignOutDialog = false) }
            SettingsEvent.ConfirmSignOut -> {
                local.update { it.copy(showSignOutDialog = false) }
                viewModelScope.launch {
                    signOut()
                    local.update { it.copy(signedOutDone = true) }
                }
            }
        }
    }

    private data class LocalUi(
        val showSignOutDialog: Boolean = false,
        val signedOutDone: Boolean = false,
    )
}
