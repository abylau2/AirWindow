package kz.airwindow.domain.usecase.place

import kotlinx.coroutines.flow.Flow
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.PlaceValidationResult
import kz.airwindow.domain.model.PlaceValidationResult.CoordError
import kz.airwindow.domain.model.PlaceValidationResult.NameError
import kz.airwindow.domain.repository.PlaceRepository
import javax.inject.Inject

class ObservePlacesUseCase @Inject constructor(
    private val repository: PlaceRepository,
) {
    operator fun invoke(): Flow<List<Place>> = repository.observeAll()
}

class GetPlaceUseCase @Inject constructor(
    private val repository: PlaceRepository,
) {
    suspend operator fun invoke(id: String): Place? = repository.get(id)
}

class AddPlaceUseCase @Inject constructor(
    private val repository: PlaceRepository,
) {
    suspend operator fun invoke(place: Place): Result<Unit> = repository.upsert(place)
}

class UpdatePlaceUseCase @Inject constructor(
    private val repository: PlaceRepository,
) {
    suspend operator fun invoke(place: Place): Result<Unit> = repository.upsert(place)
}

class DeletePlaceUseCase @Inject constructor(
    private val repository: PlaceRepository,
) {
    suspend operator fun invoke(id: String): Result<Unit> = repository.delete(id)
}

class ValidatePlaceUseCase @Inject constructor() {
    operator fun invoke(name: String, latRaw: String, lonRaw: String): PlaceValidationResult {
        val trimmed = name.trim()
        val nameError = when {
            trimmed.isEmpty() -> NameError.EMPTY
            trimmed.length > 40 -> NameError.TOO_LONG
            else -> null
        }
        val lat = latRaw.trim().replace(',', '.').toDoubleOrNull()
        val latError = if (lat == null || !lat.isFinite() || lat !in -90.0..90.0) {
            CoordError.INVALID
        } else {
            null
        }
        val lon = lonRaw.trim().replace(',', '.').toDoubleOrNull()
        val lonError = if (lon == null || !lon.isFinite() || lon !in -180.0..180.0) {
            CoordError.INVALID
        } else {
            null
        }
        return PlaceValidationResult(
            nameError = nameError,
            latError = latError,
            lonError = lonError,
        )
    }
}
