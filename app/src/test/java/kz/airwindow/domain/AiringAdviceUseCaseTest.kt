package kz.airwindow.domain

import kz.airwindow.domain.model.AiringMode
import kz.airwindow.domain.model.WeatherHour
import kz.airwindow.domain.usecase.air.AiringAdviceUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AiringAdviceUseCaseTest {
    private val useCase = AiringAdviceUseCase()
    private val at = LocalDateTime.of(2026, 1, 10, 12, 30)

    private fun w(t: Double?, wind: Double? = 1.0, p: Double? = 0.0, s: Double? = 0.0) =
        listOf(WeatherHour(LocalDateTime.of(2026, 1, 10, 12, 0), t, wind, p, s))

    @Test fun frost_is5Wide() {
        val a = useCase(w(-10.0), at)!!
        assertEquals(5, a.minutes); assertEquals(AiringMode.WIDE, a.mode)
    }

    @Test fun cold_is10Wide() = assertEquals(10, useCase(w(0.0), at)!!.minutes)

    @Test fun cool_is15Wide() = assertEquals(15, useCase(w(10.0), at)!!.minutes)

    @Test fun warm_is30Tilt() {
        val a = useCase(w(20.0), at)!!
        assertEquals(30, a.minutes); assertEquals(AiringMode.TILT, a.mode)
    }

    @Test fun nullTemperature_is10Wide() {
        val a = useCase(w(null), at)!!
        assertEquals(10, a.minutes); assertEquals(AiringMode.WIDE, a.mode)
    }

    @Test fun strongWind_reducesMinutes() = assertEquals(10, useCase(w(15.0, wind = 6.0), at)!!.minutes)

    @Test fun strongWind_floorIs3() = assertEquals(3, useCase(w(-5.0, wind = 8.0), at)!!.minutes)

    @Test fun snowing_flags() {
        val a = useCase(w(-3.0, p = 1.0, s = 0.5), at)!!
        assertTrue(a.isSnowing); assertFalse(a.isRaining)
    }

    @Test fun raining_flags() {
        val a = useCase(w(5.0, p = 0.5), at)!!
        assertTrue(a.isRaining); assertFalse(a.isSnowing)
    }

    @Test fun nearestWithinOneHour() = assertNotNull(useCase(w(5.0), LocalDateTime.of(2026, 1, 10, 13, 10)))

    @Test fun noMatchingHour_null() {
        assertNull(useCase(w(5.0), LocalDateTime.of(2026, 1, 11, 12, 0)))
        assertNull(useCase(emptyList(), at))
    }
}
