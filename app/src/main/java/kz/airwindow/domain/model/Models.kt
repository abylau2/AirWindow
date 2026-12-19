package kz.airwindow.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

enum class Metric {
    PM25,
    US_AQI,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    NEW_YEAR,
}

data class Place(
    val id: String,
    val name: String,
    val district: String?,
    val lat: Double,
    val lon: Double,
    val notify: Boolean,
    val updatedAt: Long,
)

data class DistrictPreset(
    val name: String,
    val lat: Double,
    val lon: Double,
)

object AlmatyPresets {
    val all: List<DistrictPreset> = listOf(
        DistrictPreset(name = "Центр", lat = 43.240, lon = 76.890),
        DistrictPreset(name = "Медеу", lat = 43.157, lon = 77.058),
        DistrictPreset(name = "Бостандык", lat = 43.213, lon = 76.905),
        DistrictPreset(name = "Алмалинский", lat = 43.255, lon = 76.925),
        DistrictPreset(name = "Кок-Тобе", lat = 43.228, lon = 76.975),
        DistrictPreset(name = "Аэропорт", lat = 43.352, lon = 77.040),
    )
}

data class HourPoint(
    val time: LocalDateTime,
    val pm25: Double?,
    val pm10: Double?,
    val usAqi: Int?,
    val fetchedAt: Long,
) {
    fun valueFor(metric: Metric): Double? = when (metric) {
        Metric.PM25 -> pm25
        Metric.US_AQI -> usAqi?.toDouble()
    }
}

data class ForecastSnapshot(
    val hours: List<HourPoint>,
    val fetchedAt: Long?,
    val isFromCache: Boolean,
    val isStale: Boolean,
    val error: AppError? = null,
)

data class VentWindow(
    val start: LocalDateTime,
    val endExclusive: LocalDateTime,
    val avgValue: Double,
    val maxValue: Double,
) {
    val hours: Int
        get() = ChronoUnit.HOURS.between(start, endExclusive).toInt().coerceAtLeast(1)

    fun contains(time: LocalDateTime): Boolean =
        !time.isBefore(start) && time.isBefore(endExclusive)
}

data class WindowsResult(
    val slice: List<HourPoint>,
    val windows: List<VentWindow>,
    val next: VentWindow?,
    val longest: VentWindow?,
    val cleanestHour: HourPoint?,
    val cleanestValue: Double?,
    val openHours: Int,
    val gaps: Int,
    val allMissing: Boolean,
)

enum class AirSeverity {
    CLEAN,
    MODERATE,
    SMOG,
    HAZARDOUS,
    UNKNOWN,
}

data class AirScaleStatus(
    val severity: AirSeverity,
    val progress: Float,
    val whoRatio: Double?,
    val pm25Approx: Double?,
)

enum class ActivityKind {
    VENTILATE,
    WALK,
    SPORT,
    MASK,
}

enum class ActivityLevel {
    GOOD,
    CAUTION,
    AVOID,
}

data class ActivityAdvice(
    val kind: ActivityKind,
    val level: ActivityLevel,
    val bestHour: LocalDateTime?,
)

data class AirGuidance(
    val scale: AirScaleStatus,
    val activities: List<ActivityAdvice>,
)

data class DayOutlook(
    val date: LocalDate,
    val minValue: Double,
    val maxValue: Double,
    val openHours: Int,
    val totalHours: Int,
    val bestWindow: VentWindow?,
)

data class UserSettings(
    val metric: Metric = Metric.PM25,
    val limitPm25: Double = 15.0,
    val limitUsAqi: Int = 50,
    val quietFrom: LocalTime = LocalTime.of(23, 0),
    val quietTo: LocalTime = LocalTime.of(7, 0),
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val selectedPlaceId: String? = null,
) {
    val activeLimit: Double
        get() = when (metric) {
            Metric.PM25 -> limitPm25
            Metric.US_AQI -> limitUsAqi.toDouble()
        }
}

data class AuthUser(
    val uid: String,
    val email: String?,
)

sealed interface AuthState {
    data object Unknown : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: AuthUser) : AuthState
}

data class Coordinates(
    val lat: Double,
    val lon: Double,
)

data class PlaceValidationResult(
    val nameError: NameError? = null,
    val latError: CoordError? = null,
    val lonError: CoordError? = null,
) {
    val isValid: Boolean
        get() = nameError == null && latError == null && lonError == null

    enum class NameError { EMPTY, TOO_LONG }
    enum class CoordError { INVALID }
}

sealed interface AppError {
    data object NoNetwork : AppError
    data object WrongCredentials : AppError
    data object EmailAlreadyInUse : AppError
    data object InvalidEmail : AppError
    data object WeakPassword : AppError
    data object FirebaseNotConfigured : AppError
    data object Unknown : AppError
}

class AppException(val error: AppError, cause: Throwable? = null) : Exception(error.toString(), cause)

data class WeatherHour(
    val time: LocalDateTime,
    val temperatureC: Double?,
    val windMs: Double?,
    val precipitationMm: Double?,
    val snowfallCm: Double?,
)

enum class AiringMode { WIDE, TILT }

data class AiringAdvice(
    val minutes: Int,
    val mode: AiringMode,
    val temperatureC: Double?,
    val windMs: Double?,
    val isSnowing: Boolean,
    val isRaining: Boolean,
)
