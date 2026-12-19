package kz.airwindow.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kz.airwindow.data.local.dao.HourDao
import kz.airwindow.data.mapper.toDomain
import kz.airwindow.data.mapper.toHourEntities
import kz.airwindow.data.remote.AirQualityApi
import kz.airwindow.di.IoDispatcher
import kz.airwindow.domain.model.AppError
import kz.airwindow.domain.model.AppException
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.repository.AirRepository
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AirRepositoryImpl @Inject constructor(
    private val api: AirQualityApi,
    private val hourDao: HourDao,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AirRepository {

    override fun observeForecast(placeId: String): Flow<List<HourPoint>> =
        hourDao.observeByPlace(placeId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun refreshForecast(place: Place, force: Boolean): Result<List<HourPoint>> =
        withContext(ioDispatcher) {
            try {
                val nowMs = clock.millis()
                if (!force) {
                    val lastFetched = hourDao.getLatestFetchedAt(place.id)
                    if (lastFetched != null && nowMs - lastFetched < CACHE_TTL_MS) {
                        val cached = hourDao.getByPlace(place.id).map { it.toDomain() }
                        if (cached.isNotEmpty()) return@withContext Result.success(cached)
                    }
                }

                val response = fetchWithSingleRetry(place)
                val entities = response.toHourEntities(placeId = place.id, fetchedAt = nowMs)
                if (entities.isNotEmpty()) {
                    hourDao.deleteByPlace(place.id)
                    hourDao.upsertAll(entities)
                }
                Result.success(entities.map { it.toDomain() })
            } catch (e: IOException) {
                Result.failure(AppException(AppError.NoNetwork, e))
            } catch (e: Exception) {
                Result.failure(AppException(AppError.Unknown, e))
            }
        }

    private suspend fun fetchWithSingleRetry(place: Place) = try {
        api.getHourlyAirQuality(latitude = place.lat, longitude = place.lon)
    } catch (_: IOException) {
        api.getHourlyAirQuality(latitude = place.lat, longitude = place.lon)
    }

    companion object {
        const val CACHE_TTL_MS = 30L * 60L * 1000L // 30 min
    }
}
