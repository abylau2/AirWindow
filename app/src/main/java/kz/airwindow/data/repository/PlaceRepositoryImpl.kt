package kz.airwindow.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kz.airwindow.data.local.dao.PlaceDao
import kz.airwindow.data.mapper.toDoc
import kz.airwindow.data.mapper.toDomain
import kz.airwindow.data.mapper.toEntity
import kz.airwindow.data.remote.firestore.PlaceRemoteSource
import kz.airwindow.di.IoDispatcher
import kz.airwindow.domain.model.AuthState
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.repository.AuthRepository
import kz.airwindow.domain.repository.PlaceRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaceRepositoryImpl @Inject constructor(
    private val placeDao: PlaceDao,
    private val remoteSource: PlaceRemoteSource,
    private val authRepository: AuthRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : PlaceRepository {

    override fun observeAll(): Flow<List<Place>> =
        placeDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(id: String): Place? = withContext(ioDispatcher) {
        placeDao.getById(id)?.toDomain()
    }

    override suspend fun upsert(place: Place): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            placeDao.upsert(place.toEntity())
            val uid = currentUid()
            if (uid != null) {
                runCatching { remoteSource.set(uid, place.id, place.toDoc()) }
            }
        }
    }

    override suspend fun delete(id: String): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            placeDao.deleteById(id)
            val uid = currentUid()
            if (uid != null) {
                runCatching { remoteSource.delete(uid, id) }
            }
        }
    }

    override suspend fun startSync(uid: String) = withContext(ioDispatcher) {
        runCatching {
            val remote = remoteSource.fetchAll(uid).map { (id, doc) -> doc.toDomain(id) }
            val local = placeDao.getAll().map { it.toDomain() }.associateBy { it.id }

            // Higher updatedAt wins; merge remote into local
            val merged = remote.mapNotNull { remotePlace ->
                val localPlace = local[remotePlace.id]
                if (localPlace == null || remotePlace.updatedAt >= localPlace.updatedAt) {
                    remotePlace
                } else {
                    null
                }
            }
            if (merged.isNotEmpty()) {
                placeDao.upsertAll(merged.map { it.toEntity() })
            }

            // Push newer local-only places to Firestore
            val remoteMap = remote.associateBy { it.id }
            local.values.forEach { localPlace ->
                val remotePlace = remoteMap[localPlace.id]
                if (remotePlace == null || localPlace.updatedAt > remotePlace.updatedAt) {
                    runCatching { remoteSource.set(uid, localPlace.id, localPlace.toDoc()) }
                }
            }
        }
        Unit
    }

    override suspend fun clearLocal() = withContext(ioDispatcher) {
        placeDao.clearAll()
    }

    private suspend fun currentUid(): String? =
        (authRepository.authState.first() as? AuthState.SignedIn)?.user?.uid
}
