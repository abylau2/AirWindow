package kz.airwindow.presentation.compare

import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.usecase.air.ComparisonResult
import kz.airwindow.presentation.components.UiText

sealed interface CompareContent {
    data object Loading : CompareContent
    data object NotEnoughPlaces : CompareContent
    data class Error(val message: UiText) : CompareContent
    data class Data(
        val places: List<Place>,
        val comparison: ComparisonResult,
        val metric: Metric,
        val limit: Double,
    ) : CompareContent
}

data class CompareUiState(
    val content: CompareContent = CompareContent.Loading,
)

sealed interface CompareEvent {
    data object Retry : CompareEvent
    data class SelectPlaceA(val placeId: String) : CompareEvent
    data class SelectPlaceB(val placeId: String) : CompareEvent
    data object SwapPlaces : CompareEvent
}
