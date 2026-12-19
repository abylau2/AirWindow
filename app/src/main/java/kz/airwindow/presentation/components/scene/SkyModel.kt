package kz.airwindow.presentation.components.scene

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos

/** Цвет неба в конкретный час: верх и низ градиента и «дневность» 0..1. */
data class SkyColors(val top: Color, val bottom: Color, val day: Float)

private data class SkyKey(val hour: Float, val top: Color, val bottom: Color, val day: Float)

// DESIGN.md §3.2
private val SkyKeys = listOf(
    SkyKey(0f, Color(0xFF0E1A33), Color(0xFF2A3B5E), 0f),
    SkyKey(5f, Color(0xFF111E3A), Color(0xFF30436A), 0f),
    SkyKey(7f, Color(0xFF3A5594), Color(0xFFF2B48A), 0.45f),
    SkyKey(9f, Color(0xFF4F8FD8), Color(0xFFCFE2F5), 1f),
    SkyKey(15f, Color(0xFF4F8FD8), Color(0xFFCFE2F5), 1f),
    SkyKey(17f, Color(0xFF2E4277), Color(0xFFF0957A), 0.4f),
    SkyKey(19f, Color(0xFF142245), Color(0xFF34476F), 0.05f),
    SkyKey(24f, Color(0xFF0E1A33), Color(0xFF2A3B5E), 0f),
)

fun skyAt(hour: Float): SkyColors {
    val h = ((hour % 24f) + 24f) % 24f
    for (i in 0 until SkyKeys.lastIndex) {
        val a = SkyKeys[i]
        val b = SkyKeys[i + 1]
        if (h >= a.hour && h <= b.hour) {
            val t = (h - a.hour) / (b.hour - a.hour)
            return SkyColors(lerp(a.top, b.top, t), lerp(a.bottom, b.bottom, t), a.day + (b.day - a.day) * t)
        }
    }
    return SkyColors(SkyKeys[0].top, SkyKeys[0].bottom, 0f)
}

/** Цвет смога: днём охра, ночью подсвечен городом снизу. */
fun smogColor(day: Float): Color = lerp(Color(0xFF6B5440), Color(0xFFBFA685), day)

/** Насколько грязно для картинки: 0 — видно снег на вершинах, 1 — гор не видно. */
fun smogLevel(pm25: Double?): Float =
    if (pm25 == null) 0.45f else ((pm25.toFloat() - 5f) / 70f).coerceIn(0f, 1f)

/** Обратный пересчёт US AQI → PM2.5 (EPA 2024), когда в часе нет PM2.5. */
fun pm25FromAqi(aqi: Int?): Double? {
    if (aqi == null) return null
    val table = listOf(
        doubleArrayOf(0.0, 50.0, 0.0, 9.0),
        doubleArrayOf(51.0, 100.0, 9.1, 35.4),
        doubleArrayOf(101.0, 150.0, 35.5, 55.4),
        doubleArrayOf(151.0, 200.0, 55.5, 125.4),
        doubleArrayOf(201.0, 300.0, 125.5, 225.4),
    )
    val row = table.firstOrNull { aqi <= it[1] } ?: return 250.0
    return row[2] + (aqi - row[0]) * (row[3] - row[2]) / (row[1] - row[0])
}

/** Цвет «окружения» для подкраски фона приложения (небо + смог выбранного часа). */
fun ambientColor(hour: Float, pm25: Double?): Color {
    val sky = skyAt(hour)
    return lerp(lerp(sky.top, sky.bottom, 0.5f), smogColor(sky.day), smogLevel(pm25) * 0.7f)
}

/**
 * Рассвет и закат в Алматы (UTC+5), приближённо по дню года: декабрь ≈ 08:13 / 17:08, июнь ≈ 05:00 / 20:10.
 * Точная астрономия здесь не нужна — это подписи в ленте дня.
 */
object AlmatySun {
    private fun wave(date: LocalDate): Double = cos(2 * PI * (date.dayOfYear + 10) / 365.0)
    fun sunriseHour(date: LocalDate): Double = 6.6 + 1.6 * wave(date)
    fun sunsetHour(date: LocalDate): Double = 18.65 - 1.55 * wave(date)
}

/** Детерминированный генератор: у каждого места свой силуэт города. */
internal class SceneRandom(seed: Int) {
    private var a = seed * -1640531535

    fun next(): Float {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return ((t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0).toFloat()
    }
}

/** Устойчивый seed из id, названия и района (гарантирует разные архитектурные виды для разных районов). */
fun sceneSeedOf(id: String, name: String? = null, district: String? = null): Int {
    val base = (id.fold(7) { acc, c -> acc * 31 + c.code } and 0x7FFFFFF0)
    fun matchStyle(text: String?): Int? {
        val lower = text?.trim()?.lowercase().orEmpty()
        if (lower.isEmpty()) return null
        return when {
            "медеу" in lower || "горы" in lower || "шымбулак" in lower -> 0
            "центр" in lower || "center" in lower || "кок-тобе" in lower || "кбту" in lower || "kbtu" in lower -> 1
            "бостандык" in lower || "дом" in lower || "dom" in lower || "home" in lower -> 2
            "алмал" in lower || "офис" in lower || "школ" in lower || "office" in lower -> 3
            "аэропорт" in lower || "airport" in lower -> 4
            else -> null
        }
    }
    val forcedStyle = matchStyle(name) ?: matchStyle(district) ?: matchStyle(id)
    return if (forcedStyle != null) (base / 5) * 5 + forcedStyle else (base and 0x7FFFFFFF)
}
