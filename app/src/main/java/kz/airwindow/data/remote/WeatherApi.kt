package kz.airwindow.data.remote

import kz.airwindow.data.remote.dto.WeatherResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface WeatherApi {
    @GET("https://api.open-meteo.com/v1/forecast")
    suspend fun getHourlyWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "temperature_2m,wind_speed_10m,precipitation,snowfall",
        @Query("wind_speed_unit") windSpeedUnit: String = "ms",
        @Query("timezone") timezone: String = "Asia/Almaty",
        @Query("forecast_days") forecastDays: Int = 3,
    ): WeatherResponse
}
