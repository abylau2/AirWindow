package kz.airwindow.presentation.settings

import kz.airwindow.domain.model.UserSettings

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val userEmail: String? = null,
    val showSignOutDialog: Boolean = false,
    val signedOutDone: Boolean = false,
)

sealed interface SettingsEvent {
    data class SelectMetric(val isPm25: Boolean) : SettingsEvent
    data class LimitPm25Changed(val value: Double) : SettingsEvent
    data class LimitUsAqiChanged(val value: Int) : SettingsEvent
    data class SelectTheme(val name: String) : SettingsEvent
    data class ShiftQuietFrom(val deltaHours: Int) : SettingsEvent
    data class ShiftQuietTo(val deltaHours: Int) : SettingsEvent
    data object AskSignOut : SettingsEvent
    data object DismissSignOut : SettingsEvent
    data object ConfirmSignOut : SettingsEvent
}
