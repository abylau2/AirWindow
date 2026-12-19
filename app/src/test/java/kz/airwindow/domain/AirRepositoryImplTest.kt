package kz.airwindow.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kz.airwindow.data.local.dao.HourDao
import kz.airwindow.data.local.entity.HourEntity
import kz.airwindow.data.remote.AirQualityApi
import kz.airwindow.data.repository.AirRepositoryImpl
import kz.airwindow.domain.model.AppError
import kz.airwindow.domain.model.AppException
import kz.airwindow.domain.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class AirRepositoryImplTest {

    private val api: AirQualityApi = mockk()
    private val hourDao: HourDao = mockk(relaxed = true)
    private val fixedInstant = Instant.parse("2026-12-19T12:00:00Z")
    private val clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val dispatcher = StandardTestDispatcher()

    private val place = Place(
        id = "p1",
        name = "Центр",
        district = "Центр",
        lat = 43.24,
        lon = 76.89,
        notify = false,
        updatedAt = fixedInstant.toEpochMilli(),
    )

    @Test
    fun `fresh cache skips network call`() = runTest(dispatcher) {
        val freshTs = fixedInstant.toEpochMilli() - 5 * 60 * 1000L
        coEvery { hourDao.getLatestFetchedAt("p1") } returns freshTs
        coEvery { hourDao.getByPlace("p1") } returns listOf(
            HourEntity("p1", 499350L, 12.0, 20.0, 50, freshTs),
        )
        val repo = AirRepositoryImpl(api, hourDao, clock, dispatcher)

        val result = repo.refreshForecast(place, force = false)

        assertTrue(result.isSuccess)
        coVerify(exactly = 0) { api.getHourlyAirQuality(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `IOException maps to AppError NoNetwork`() = runTest(dispatcher) {
        coEvery { hourDao.getLatestFetchedAt("p1") } returns null
        coEvery {
            api.getHourlyAirQuality(any(), any(), any(), any(), any())
        } throws IOException("offline")
        val repo = AirRepositoryImpl(api, hourDao, clock, dispatcher)

        val result = repo.refreshForecast(place, force = true)

        assertTrue(result.isFailure)
        val err = result.exceptionOrNull() as? AppException
        assertEquals(AppError.NoNetwork, err?.error)
    }
}
