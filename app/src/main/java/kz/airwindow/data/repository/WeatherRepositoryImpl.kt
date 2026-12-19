package kz.airwindow.data.repository

import kotlinx.coroutines.CancellationException
import kz.airwindow.data.remote.WeatherApi
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.WeatherHour
import kz.airwindow.domain.repository.WeatherRepository
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeatherRepositoryImpl @Inject constructor(
    private val api: WeatherApi,
    private val clock: Clock,
) : WeatherRepository {

    private class Entry(val fetchedAt: Long, val hours: List<WeatherHour>)

    private val cache = HashMap<String, Entry>()

    override suspend fun getHourly(place: Place): Result<List<WeatherHour>> {
        val key = "${place.id}:${place.lat}:${place.lon}"
        val now = clock.millis()
        synchronized(cache) {
            cache[key]?.let { if (now - it.fetchedAt < CACHE_TTL_MS) return Result.success(it.hours) }
        }
        return try {
            val response = api.getHourlyWeather(latitude = place.lat, longitude = place.lon)
            val h = response.hourly
            val hours = if (h == null) emptyList() else h.time.mapIndexedNotNull { i, t ->
                val time = runCatching { LocalDateTime.parse(t) }.getOrNull() ?: return@mapIndexedNotNull null
                WeatherHour(
                    time = time,
                    temperatureC = h.temperature2m.getOrNull(i),
                    windMs = h.windSpeed10m.getOrNull(i),
                    precipitationMm = h.precipitation.getOrNull(i),
                    snowfallCm = h.snowfall.getOrNull(i),
                )
            }
            synchronized(cache) { cache[key] = Entry(now, hours) }
            Result.success(hours)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val CACHE_TTL_MS = 30L * 60L * 1000L
    }
}
