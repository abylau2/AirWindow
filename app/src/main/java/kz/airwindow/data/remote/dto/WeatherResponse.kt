package kz.airwindow.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WeatherResponse(
    val hourly: WeatherHourlyDto? = null,
)

@Serializable
data class WeatherHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature2m: List<Double?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    val snowfall: List<Double?> = emptyList(),
)
