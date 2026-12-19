package kz.airwindow.presentation

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.UserSettings
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.ObserveForecastUseCase
import kz.airwindow.domain.usecase.air.RefreshForecastUseCase
import kz.airwindow.domain.usecase.place.DeletePlaceUseCase
import kz.airwindow.domain.usecase.settings.ObserveSettingsUseCase
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kz.airwindow.domain.usecase.place.ObservePlacesUseCase
import kz.airwindow.presentation.places.PlacesContent
import kz.airwindow.presentation.places.PlacesEvent
import kz.airwindow.presentation.places.PlacesViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PlacesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val observePlaces: ObservePlacesUseCase = mockk()
    private val deletePlace: DeletePlaceUseCase = mockk()

    private val observeForecast: ObserveForecastUseCase = mockk()
    private val refreshForecast: RefreshForecastUseCase = mockk(relaxed = true)
    private val observeSettings: ObserveSettingsUseCase = mockk()
    private val clock: Clock = Clock.fixed(Instant.parse("2026-01-01T07:00:00Z"), ZoneId.of("Asia/Almaty"))

    private fun newVm() = PlacesViewModel(
        observePlaces,
        deletePlace,
        observeForecast,
        refreshForecast,
        ComputeWindowsUseCase(),
        observeSettings,
        clock,
    )

    private val samplePlace = Place(
        id = "p1",
        name = "Дом",
        district = "Центр",
        lat = 43.24,
        lon = 76.89,
        notify = false,
        updatedAt = 100L,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { observeForecast(any()) } returns flowOf(emptyList())
        every { observeSettings() } returns flowOf(UserSettings())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `emits Empty when list is empty`() = runTest {
        every { observePlaces() } returns flowOf(emptyList())
        val vm = newVm()

        vm.state.test {
            assertEquals(PlacesContent.Loading, awaitItem().content)
            assertEquals(PlacesContent.Empty, awaitItem().content)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits Data when places are returned`() = runTest {
        every { observePlaces() } returns flowOf(listOf(samplePlace))
        val vm = newVm()

        vm.state.test {
            assertEquals(PlacesContent.Loading, awaitItem().content)
            val data = awaitItem().content as PlacesContent.Data
            assertEquals(1, data.tiles.size)
            assertEquals("Дом", data.tiles.first().place.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits Error when flow throws`() = runTest {
        every { observePlaces() } returns flow { throw IOException("boom") }
        val vm = newVm()

        vm.state.test {
            assertEquals(PlacesContent.Loading, awaitItem().content)
            assertTrue(awaitItem().content is PlacesContent.Error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ask delete sets dialog target and confirm invokes deletePlace`() = runTest {
        every { observePlaces() } returns flowOf(listOf(samplePlace))
        coEvery { deletePlace("p1") } returns Result.success(Unit)
        val vm = newVm()

        vm.state.test {
            awaitItem() // Loading
            awaitItem() // Data

            vm.onEvent(PlacesEvent.AskDelete(samplePlace))
            assertEquals(samplePlace, awaitItem().placeToDelete)

            vm.onEvent(PlacesEvent.ConfirmDelete)
            advanceUntilIdle()
            val after = expectMostRecentItem()
            assertNull(after.placeToDelete)
            coVerify(exactly = 1) { deletePlace("p1") }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
