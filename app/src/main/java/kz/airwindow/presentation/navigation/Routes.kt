package kz.airwindow.presentation.navigation

sealed class Route(val path: String) {
    data object Auth : Route("auth")
    data object Today : Route("today")
    data object Places : Route("places")
    data object Compare : Route("compare")
    data object Settings : Route("settings")

    data object PlaceDetail : Route("place/{placeId}") {
        const val ARG_PLACE_ID = "placeId"
        fun of(placeId: String) = "place/$placeId"
    }

    data object PlaceEdit : Route("placeEdit?placeId={placeId}") {
        const val ARG_PLACE_ID = "placeId"
        fun of(placeId: String? = null) =
            if (placeId == null) "placeEdit" else "placeEdit?placeId=$placeId"
    }
}
