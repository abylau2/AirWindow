package kz.airwindow.domain

import kz.airwindow.domain.model.PlaceValidationResult.CoordError
import kz.airwindow.domain.model.PlaceValidationResult.NameError
import kz.airwindow.domain.usecase.place.ValidatePlaceUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatePlaceUseCaseTest {

    private val validate = ValidatePlaceUseCase()

    @Test
    fun `valid input with comma decimal passes`() {
        val result = validate("Дом", "43,240", "76,890")
        assertTrue(result.isValid)
    }

    @Test
    fun `empty name fails`() {
        val result = validate("   ", "43.24", "76.89")
        assertFalse(result.isValid)
        assertEquals(NameError.EMPTY, result.nameError)
    }

    @Test
    fun `name longer than 40 chars fails`() {
        val result = validate("a".repeat(41), "43.24", "76.89")
        assertEquals(NameError.TOO_LONG, result.nameError)
    }

    @Test
    fun `out of range coordinates fail`() {
        val result = validate("Медеу", "95.0", "-200.0")
        assertEquals(CoordError.INVALID, result.latError)
        assertEquals(CoordError.INVALID, result.lonError)
    }
}
