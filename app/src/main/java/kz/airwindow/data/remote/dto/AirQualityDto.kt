package kz.airwindow.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AirQualityResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String = "Asia/Almaty",
    @SerialName("hourly_units")
    val hourlyUnits: HourlyUnitsDto = HourlyUnitsDto(),
    val hourly: HourlyDto = HourlyDto(),
)

@Serializable
data class HourlyUnitsDto(
    @SerialName("pm2_5")
    val pm25: String = "μg/m³",
    val pm10: String? = null,
    @SerialName("us_aqi")
    val usAqi: String = "",
)

@Serializable
data class HourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("pm2_5")
    val pm25: List<Double?> = emptyList(),
    val pm10: List<Double?> = emptyList(),
    @SerialName("us_aqi")
    val usAqi: List<Int?> = emptyList(),
)
