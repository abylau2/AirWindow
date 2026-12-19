package kz.airwindow.presentation.auth

import kz.airwindow.presentation.components.UiText

data class AuthUiState(
    val isSignUp: Boolean = false,
    val email: String = "",
    val password: String = "",
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val isSubmitting: Boolean = false,
    val snackbar: UiText? = null,
    val authenticated: Boolean = false,
)

sealed interface AuthEvent {
    data class EmailChanged(val value: String) : AuthEvent
    data class PasswordChanged(val value: String) : AuthEvent
    data object ToggleMode : AuthEvent
    data object Submit : AuthEvent
    data object SnackbarShown : AuthEvent
}
