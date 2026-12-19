package kz.airwindow.domain.repository

import kotlinx.coroutines.flow.Flow
import kz.airwindow.domain.model.AuthState
import kz.airwindow.domain.model.AuthUser
import kz.airwindow.domain.model.Coordinates
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.model.VentWindow
import kz.airwindow.domain.model.WeatherHour
import java.time.LocalTime

interface AirRepository {
    fun observeForecast(placeId: String): Flow<List<HourPoint>>
    suspend fun refreshForecast(place: Place, force: Boolean): Result<List<HourPoint>>
}

interface PlaceRepository {
    fun observeAll(): Flow<List<Place>>
    suspend fun get(id: String): Place?
    suspend fun upsert(place: Place): Result<Unit>
    suspend fun delete(id: String): Result<Unit>
    suspend fun startSync(uid: String)
    suspend fun clearLocal()
}

interface AuthRepository {
    val authState: Flow<AuthState>
    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun signUp(email: String, password: String): Result<AuthUser>
    suspend fun signOut()
    suspend fun saveFcmToken(token: String)
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setMetric(metric: Metric)
    suspend fun setLimitPm25(limit: Double)
    suspend fun setLimitUsAqi(limit: Int)
    suspend fun setTheme(theme: ThemeMode)
    suspend fun setQuietHours(from: LocalTime, to: LocalTime)
    suspend fun setSelectedPlaceId(placeId: String?)
    suspend fun getLastNotifiedWindowStart(placeId: String): String?
    suspend fun setLastNotifiedWindowStart(placeId: String, windowStartIso: String)
}

interface LocationProvider {
    suspend fun getCurrentLocation(): Result<Coordinates>
}

interface Notifier {
    fun showWindowAlert(
        place: Place,
        window: VentWindow,
        isNow: Boolean,
        metric: Metric,
    )

    fun showRawAlert(title: String, body: String, placeId: String? = null)
    fun showAiringDone(placeName: String, placeId: String? = null)
}

interface MapLinkResolver {
    /** Раскрывает короткую ссылку; возвращает финальный URL (или строку с координатами из тела страницы). */
    suspend fun expand(url: String): Result<String>
}

interface WeatherRepository {
    suspend fun getHourly(place: Place): Result<List<WeatherHour>>
}
