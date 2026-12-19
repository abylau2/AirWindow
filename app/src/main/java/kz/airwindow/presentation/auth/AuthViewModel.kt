package kz.airwindow.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.airwindow.R
import kz.airwindow.domain.usecase.auth.SignInUseCase
import kz.airwindow.domain.usecase.auth.SignUpUseCase
import kz.airwindow.presentation.components.UiText
import kz.airwindow.presentation.components.toUiText
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val signIn: SignInUseCase,
    private val signUp: SignUpUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun onEvent(event: AuthEvent) {
        when (event) {
            is AuthEvent.EmailChanged -> _state.update {
                it.copy(email = event.value, emailError = null)
            }
            is AuthEvent.PasswordChanged -> _state.update {
                it.copy(password = event.value, passwordError = null)
            }
            AuthEvent.ToggleMode -> _state.update {
                it.copy(
                    isSignUp = !it.isSignUp,
                    emailError = null,
                    passwordError = null,
                )
            }
            AuthEvent.Submit -> submit()
            AuthEvent.SnackbarShown -> _state.update { it.copy(snackbar = null) }
        }
    }

    private fun submit() {
        val current = _state.value
        val emailTrimmed = current.email.trim()
        val emailErr = when {
            emailTrimmed.isEmpty() -> UiText.StringResource(R.string.auth_err_empty_email)
            !EMAIL_REGEX.matches(emailTrimmed) -> UiText.StringResource(R.string.auth_err_invalid_email)
            else -> null
        }
        val passErr = when {
            current.password.length < 6 -> UiText.StringResource(R.string.auth_err_short_password)
            else -> null
        }

        if (emailErr != null || passErr != null) {
            _state.update { it.copy(emailError = emailErr, passwordError = passErr) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, snackbar = null) }
            val result = if (current.isSignUp) {
                signUp(emailTrimmed, current.password)
            } else {
                signIn(emailTrimmed, current.password)
            }
            result.fold(
                onSuccess = {
                    _state.update { it.copy(isSubmitting = false, authenticated = true) }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            snackbar = error.toUiText(),
                        )
                    }
                },
            )
        }
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
