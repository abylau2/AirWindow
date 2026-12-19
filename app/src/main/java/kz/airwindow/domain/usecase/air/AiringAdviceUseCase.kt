package kz.airwindow.domain.usecase.air

import kz.airwindow.domain.model.AiringAdvice
import kz.airwindow.domain.model.AiringMode
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.WeatherHour
import kz.airwindow.domain.repository.WeatherRepository
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.abs

class GetWeatherUseCase @Inject constructor(private val repo: WeatherRepository) {
    suspend operator fun invoke(place: Place) = repo.getHourly(place)
}

class AiringAdviceUseCase @Inject constructor() {
    operator fun invoke(weather: List<WeatherHour>, at: LocalDateTime): AiringAdvice? {
        val target = at.truncatedTo(ChronoUnit.HOURS)
        val hour = weather
            .filter { abs(Duration.between(it.time, target).toMinutes()) <= 60 }
            .minByOrNull { abs(Duration.between(it.time, target).toMinutes()) }
            ?: return null

        val t = hour.temperatureC
        val (baseMinutes, mode) = when {
            t == null -> 10 to AiringMode.WIDE
            t < 0.0 -> 5 to AiringMode.WIDE
            t < 10.0 -> 10 to AiringMode.WIDE
            t < 20.0 -> 15 to AiringMode.WIDE
            else -> 30 to AiringMode.TILT
        }
        val wind = hour.windMs
        val minutes = if (wind != null && wind >= 6.0) maxOf(3, baseMinutes * 2 / 3) else baseMinutes
        val snowing = (hour.snowfallCm ?: 0.0) > 0.0
        val raining = (hour.precipitationMm ?: 0.0) > 0.1 && !snowing
        return AiringAdvice(minutes, mode, t, wind, snowing, raining)
    }
}
