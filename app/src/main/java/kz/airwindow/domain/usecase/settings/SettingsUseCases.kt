package kz.airwindow.domain.usecase.settings

import kotlinx.coroutines.flow.Flow
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.repository.SettingsRepository
import java.time.LocalTime
import javax.inject.Inject

class ObserveSettingsUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    operator fun invoke(): Flow<UserSettings> = repository.settings
}

class SetLimitUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    suspend fun pm25(limit: Double) = repository.setLimitPm25(limit)
    suspend fun usAqi(limit: Int) = repository.setLimitUsAqi(limit)
}

class SetMetricUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    suspend operator fun invoke(metric: Metric) = repository.setMetric(metric)
}

class SetThemeUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    suspend operator fun invoke(theme: ThemeMode) = repository.setTheme(theme)
}

class SetQuietHoursUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    suspend operator fun invoke(from: LocalTime, to: LocalTime) = repository.setQuietHours(from, to)
}

class SetSelectedPlaceUseCase @Inject constructor(
    private val repository: SettingsRepository,
) {
    suspend operator fun invoke(placeId: String?) = repository.setSelectedPlaceId(placeId)
}
