package kz.airwindow.domain.usecase.place

import kz.airwindow.domain.model.Coordinates
import java.net.URLDecoder

/** Достаёт координаты из ссылок 2ГИС / Google Maps / Яндекс Карт и из «голого» текста. */
object MapLinkParser {

    private const val NUM = """-?\d+(?:\.\d+)?"""
    private const val PAIR = """($NUM)\s*,\s*($NUM)"""

    private val google3d4d = Regex("""!3d($NUM)!4d($NUM)""")
    private val googleAt = Regex("""@$PAIR""")
    private val googleParam = Regex("""[?&#](?:q|query|ll|center)=$PAIR""")
    private val yandexParam = Regex("""[?&#](?:ll|pt)=$PAIR""")
    private val yandexWhatshere = Regex("""whatshere\[point]=$PAIR""")
    private val gisM = Regex("""[?&#]m=$PAIR""")
    private val gisGeo = Regex("""/geo/(?:\d+/)?$PAIR""")
    private val gisPoints = Regex("""/directions/points/(.*)""")
    private val pair = Regex(PAIR)
    private val bare = Regex("""^($NUM)\s*[,;\s]\s*($NUM)$""")

    fun parse(text: String): Coordinates? {
        val s = decode(text.trim())
        if (s.isEmpty()) return null
        val lower = s.lowercase()

        bare.find(s)?.let { m -> return build(m.groupValues[1], m.groupValues[2]) }

        google3d4d.find(s)?.let { m -> build(m.groupValues[1], m.groupValues[2])?.let { return it } }

        if ("yandex" in lower) {
            yandexWhatshere.find(s)?.let { m -> return build(m.groupValues[2], m.groupValues[1]) }
            yandexParam.find(s)?.let { m -> return build(m.groupValues[2], m.groupValues[1]) }
            return null
        }

        if ("2gis" in lower) {
            gisM.find(s)?.let { m -> return build(m.groupValues[2], m.groupValues[1]) }
            gisGeo.find(s)?.let { m -> return build(m.groupValues[2], m.groupValues[1]) }
            gisPoints.find(s)?.let { p ->
                pair.findAll(p.groupValues[1]).lastOrNull()?.let { m ->
                    return build(m.groupValues[2], m.groupValues[1])
                }
            }
            return null
        }

        googleAt.find(s)?.let { m -> build(m.groupValues[1], m.groupValues[2])?.let { return it } }
        googleParam.find(s)?.let { m -> return build(m.groupValues[1], m.groupValues[2]) }
        return null
    }

    private fun decode(s: String): String =
        try {
            URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
        } catch (e: IllegalArgumentException) {
            s
        }

    private fun build(lat: String, lon: String): Coordinates? {
        val la = lat.toDoubleOrNull() ?: return null
        val lo = lon.toDoubleOrNull() ?: return null
        if (la !in -90.0..90.0 || lo !in -180.0..180.0) return null
        return Coordinates(la, lo)
    }
}
