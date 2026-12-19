package kz.airwindow.data.remote.firestore

import com.google.firebase.Timestamp

data class PlaceDoc(
    val name: String = "",
    val district: String? = null,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val notify: Boolean = false,
    val updatedAt: Timestamp? = null,
)
