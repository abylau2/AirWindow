package kz.airwindow.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kz.airwindow.data.remote.firestore.FirebaseHolder
import kz.airwindow.data.remote.firestore.PlaceRemoteSource
import kz.airwindow.di.IoDispatcher
import kz.airwindow.domain.model.AppError
import kz.airwindow.domain.model.AppException
import kz.airwindow.domain.model.AuthState
import kz.airwindow.domain.model.AuthUser
import kz.airwindow.domain.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val firebase: FirebaseHolder,
    private val remoteSource: PlaceRemoteSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AuthRepository {

    override val authState: Flow<AuthState> = callbackFlow {
        val auth = firebase.auth
        if (auth == null) {
            trySend(AuthState.SignedOut)
            close()
            return@callbackFlow
        }

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user == null) {
                trySend(AuthState.SignedOut)
            } else {
                trySend(AuthState.SignedIn(AuthUser(uid = user.uid, email = user.email)))
            }
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signIn(email: String, password: String): Result<AuthUser> =
        withContext(ioDispatcher) {
            val auth = firebase.auth
                ?: return@withContext Result.failure(AppException(AppError.FirebaseNotConfigured))
            try {
                val result = auth.signInWithEmailAndPassword(email, password).await()
                val user = result.user ?: return@withContext Result.failure(AppException(AppError.Unknown))
                Result.success(AuthUser(uid = user.uid, email = user.email))
            } catch (e: Exception) {
                Result.failure(e.toAuthException())
            }
        }

    override suspend fun signUp(email: String, password: String): Result<AuthUser> =
        withContext(ioDispatcher) {
            val auth = firebase.auth
                ?: return@withContext Result.failure(AppException(AppError.FirebaseNotConfigured))
            try {
                val result = auth.createUserWithEmailAndPassword(email, password).await()
                val user = result.user ?: return@withContext Result.failure(AppException(AppError.Unknown))
                Result.success(AuthUser(uid = user.uid, email = user.email))
            } catch (e: Exception) {
                Result.failure(e.toAuthException())
            }
        }

    override suspend fun signOut() {
        firebase.auth?.signOut()
    }

    override suspend fun saveFcmToken(token: String) = withContext(ioDispatcher) {
        val uid = firebase.auth?.currentUser?.uid ?: return@withContext
        runCatching { remoteSource.saveFcmToken(uid, token) }
        Unit
    }

    private fun Throwable.toAuthException(): AppException {
        val err = when (this) {
            is FirebaseAuthInvalidCredentialsException,
            is FirebaseAuthInvalidUserException,
            -> AppError.WrongCredentials
            is FirebaseAuthUserCollisionException -> AppError.EmailAlreadyInUse
            is FirebaseAuthWeakPasswordException -> AppError.WeakPassword
            is FirebaseNetworkException -> AppError.NoNetwork
            else -> AppError.Unknown
        }
        return AppException(err, this)
    }
}
