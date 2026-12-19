package kz.airwindow.domain

import kz.airwindow.domain.usecase.place.MapLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MapLinkParserTest {

    private fun assertCoords(lat: Double, lon: Double, text: String) {
        val c = MapLinkParser.parse(text)
        assertNotNull(text, c)
        assertEquals(lat, c?.lat ?: Double.NaN, 1e-6)
        assertEquals(lon, c?.lon ?: Double.NaN, 1e-6)
    }

    @Test fun gis_m_param() =
        assertCoords(43.238293, 76.945465, "https://2gis.kz/almaty/geo/70000001023?m=76.945465%2C43.238293%2F17")

    @Test fun gis_geo_path() =
        assertCoords(43.23, 76.94, "https://2gis.kz/almaty/geo/76.94,43.23")

    @Test fun gis_directions_last_point() =
        assertCoords(43.3, 76.9, "https://2gis.kz/almaty/directions/points/76.1%2C43.1%3B76.9%2C43.3")

    @Test fun google_at() =
        assertCoords(43.2389, 76.8897, "https://www.google.com/maps/place/X/@43.2389,76.8897,15z")

    @Test fun google_3d4d_has_priority() =
        assertCoords(43.111, 76.222, "https://www.google.com/maps/place/X/@43.2,76.8,15z/data=!3m1!4b1!4m5!3d43.111!4d76.222")

    @Test fun google_q() =
        assertCoords(43.25, 76.95, "https://maps.google.com/?q=43.25,76.95")

    @Test fun yandex_ll_is_lon_lat() =
        assertCoords(43.2389, 76.8897, "https://yandex.kz/maps/?ll=76.8897%2C43.2389&z=15")

    @Test fun bare_text_comma_and_space() {
        assertCoords(43.2389, 76.8897, "43.2389, 76.8897")
        assertCoords(43.2389, 76.8897, "43.2389 76.8897")
    }

    @Test fun garbage_is_null() {
        assertNull(MapLinkParser.parse("hello world"))
        assertNull(MapLinkParser.parse(""))
    }

    @Test fun out_of_range_is_null() {
        assertNull(MapLinkParser.parse("123.0, 76.0"))
        assertNull(MapLinkParser.parse("https://google.com/maps?q=95.0,10.0"))
    }
}
