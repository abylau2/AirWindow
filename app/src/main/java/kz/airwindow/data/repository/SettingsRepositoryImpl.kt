package kz.airwindow.data.repository

import kotlinx.coroutines.flow.Flow
import kz.airwindow.data.local.prefs.SettingsDataStore
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.repository.SettingsRepository
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: SettingsDataStore,
) : SettingsRepository {
    override val settings: Flow<UserSettings> = dataStore.settings
    override suspend fun setMetric(metric: Metric) = dataStore.setMetric(metric)
    override suspend fun setLimitPm25(limit: Double) = dataStore.setLimitPm25(limit)
    override suspend fun setLimitUsAqi(limit: Int) = dataStore.setLimitUsAqi(limit)
    override suspend fun setTheme(theme: ThemeMode) = dataStore.setTheme(theme)
    override suspend fun setQuietHours(from: LocalTime, to: LocalTime) = dataStore.setQuietHours(from, to)
    override suspend fun setSelectedPlaceId(placeId: String?) = dataStore.setSelectedPlaceId(placeId)
    override suspend fun getLastNotifiedWindowStart(placeId: String): String? =
        dataStore.getLastNotifiedWindowStart(placeId)

    override suspend fun setLastNotifiedWindowStart(placeId: String, windowStartIso: String) =
        dataStore.setLastNotifiedWindowStart(placeId, windowStartIso)
}
