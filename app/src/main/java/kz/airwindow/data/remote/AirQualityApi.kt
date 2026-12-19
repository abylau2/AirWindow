package kz.airwindow.data.remote

import kz.airwindow.data.remote.dto.AirQualityResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun getHourlyAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "pm2_5,pm10,us_aqi",
        @Query("timezone") timezone: String = "Asia/Almaty",
        @Query("forecast_days") forecastDays: Int = 2,
    ): AirQualityResponse
}
