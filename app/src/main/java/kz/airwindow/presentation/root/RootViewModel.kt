package kz.airwindow.presentation.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kz.airwindow.domain.model.AuthState
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.domain.repository.PlaceRepository
import kz.airwindow.domain.usecase.auth.ObserveAuthUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import javax.inject.Inject

data class RootUiState(
    val authState: AuthState = AuthState.Unknown,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

@HiltViewModel
class RootViewModel @Inject constructor(
    observeAuth: ObserveAuthUseCase,
    observeSettings: ObserveSettingsUseCase,
    private val placeRepository: PlaceRepository,
) : ViewModel() {

    private var lastSyncedUid: String? = null

    val state: StateFlow<RootUiState> = combine(
        observeAuth()
            .onEach { auth ->
                if (auth is AuthState.SignedIn && auth.user.uid != lastSyncedUid) {
                    lastSyncedUid = auth.user.uid
                    placeRepository.startSync(auth.user.uid)
                } else if (auth is AuthState.SignedOut) {
                    lastSyncedUid = null
                }
            }
            .catch { emit(AuthState.SignedOut) },
        observeSettings().catch { },
    ) { auth, settings ->
        RootUiState(authState = auth, themeMode = settings.theme)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RootUiState(),
    )
}
