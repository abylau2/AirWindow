package kz.airwindow.data.mapper

import kz.airwindow.data.local.entity.HourEntity
import kz.airwindow.data.remote.dto.AirQualityResponse
import kz.airwindow.domain.model.HourPoint
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

// Kazakhstan permanently switched to UTC+5 in March 2024; fixed offset avoids pre-2024a Android tzdata drift.
private val AlmatyZone: ZoneId = ZoneOffset.ofHours(5)

fun AirQualityResponse.toHourEntities(
    placeId: String,
    fetchedAt: Long,
): List<HourEntity> {
    val zone = if (timezone.equals("Asia/Almaty", ignoreCase = true) || timezone.isBlank()) {
        AlmatyZone
    } else {
        runCatching { ZoneId.of(timezone) }.getOrDefault(AlmatyZone)
    }
    return hourly.time.mapIndexedNotNull { index, rawTime ->
        val local = runCatching { LocalDateTime.parse(rawTime) }.getOrNull() ?: return@mapIndexedNotNull null
        val epochHour = local.atZone(zone).toInstant().epochSecond / 3600L
        HourEntity(
            placeId = placeId,
            epochHour = epochHour,
            pm25 = hourly.pm25.getOrNull(index),
            pm10 = hourly.pm10.getOrNull(index),
            usAqi = hourly.usAqi.getOrNull(index),
            fetchedAt = fetchedAt,
        )
    }
}

fun HourEntity.toDomain(zone: ZoneId = AlmatyZone): HourPoint = HourPoint(
    time = LocalDateTime.ofInstant(Instant.ofEpochSecond(epochHour * 3600L), zone),
    pm25 = pm25,
    pm10 = pm10,
    usAqi = usAqi,
    fetchedAt = fetchedAt,
)
