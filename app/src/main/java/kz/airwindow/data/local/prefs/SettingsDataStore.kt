package kz.airwindow.data.local.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.domain.model.UserSettings
import java.io.IOException
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val METRIC = stringPreferencesKey("metric")
        val LIMIT_PM25 = doublePreferencesKey("limit_pm25")
        val LIMIT_US_AQI = intPreferencesKey("limit_us_aqi")
        val QUIET_FROM = stringPreferencesKey("quiet_from")
        val QUIET_TO = stringPreferencesKey("quiet_to")
        val THEME = stringPreferencesKey("theme")
        val SELECTED_PLACE_ID = stringPreferencesKey("selected_place_id")
    }

    private fun lastNotifiedKey(placeId: String) =
        stringPreferencesKey("last_notified_window_$placeId")

    val settings: Flow<UserSettings> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            UserSettings(
                metric = prefs[Keys.METRIC]
                    ?.let { raw -> Metric.entries.firstOrNull { it.name == raw } }
                    ?: Metric.PM25,
                limitPm25 = prefs[Keys.LIMIT_PM25] ?: 15.0,
                limitUsAqi = prefs[Keys.LIMIT_US_AQI] ?: 50,
                quietFrom = prefs[Keys.QUIET_FROM]
                    ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                    ?: LocalTime.of(23, 0),
                quietTo = prefs[Keys.QUIET_TO]
                    ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                    ?: LocalTime.of(7, 0),
                theme = prefs[Keys.THEME]
                    ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
                    ?: ThemeMode.SYSTEM,
                selectedPlaceId = prefs[Keys.SELECTED_PLACE_ID],
            )
        }

    suspend fun setMetric(metric: Metric) {
        dataStore.edit { it[Keys.METRIC] = metric.name }
    }

    suspend fun setLimitPm25(limit: Double) {
        dataStore.edit { it[Keys.LIMIT_PM25] = limit }
    }

    suspend fun setLimitUsAqi(limit: Int) {
        dataStore.edit { it[Keys.LIMIT_US_AQI] = limit }
    }

    suspend fun setTheme(theme: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setQuietHours(from: LocalTime, to: LocalTime) {
        dataStore.edit {
            it[Keys.QUIET_FROM] = from.toString()
            it[Keys.QUIET_TO] = to.toString()
        }
    }

    suspend fun setSelectedPlaceId(placeId: String?) {
        dataStore.edit {
            if (placeId == null) it.remove(Keys.SELECTED_PLACE_ID)
            else it[Keys.SELECTED_PLACE_ID] = placeId
        }
    }

    suspend fun getLastNotifiedWindowStart(placeId: String): String? =
        dataStore.data
            .catch { err -> if (err is IOException) emit(emptyPreferences()) else throw err }
            .first()[lastNotifiedKey(placeId)]

    suspend fun setLastNotifiedWindowStart(placeId: String, windowStartIso: String) {
        dataStore.edit { it[lastNotifiedKey(placeId)] = windowStartIso }
    }
}
