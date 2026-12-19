package kz.airwindow.domain.usecase.auth

import kotlinx.coroutines.flow.Flow
import kz.airwindow.domain.model.AuthState
import kz.airwindow.domain.model.AuthUser
import kz.airwindow.domain.repository.AuthRepository
import kz.airwindow.domain.repository.PlaceRepository
import javax.inject.Inject

class ObserveAuthUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    operator fun invoke(): Flow<AuthState> = authRepository.authState
}

class SignInUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): Result<AuthUser> =
        authRepository.signIn(email.trim(), password)
}

class SignUpUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): Result<AuthUser> =
        authRepository.signUp(email.trim(), password)
}

class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val placeRepository: PlaceRepository,
) {
    suspend operator fun invoke() {
        authRepository.signOut()
        placeRepository.clearLocal()
    }
}
