package kz.airwindow.data.mapper

import com.google.firebase.Timestamp
import kz.airwindow.data.local.entity.PlaceEntity
import kz.airwindow.data.remote.firestore.PlaceDoc
import kz.airwindow.domain.model.Place
import java.util.Date

fun PlaceEntity.toDomain(): Place = Place(
    id = id,
    name = name,
    district = district,
    lat = lat,
    lon = lon,
    notify = notify,
    updatedAt = updatedAt,
)

fun Place.toEntity(): PlaceEntity = PlaceEntity(
    id = id,
    name = name,
    district = district,
    lat = lat,
    lon = lon,
    notify = notify,
    updatedAt = updatedAt,
)

fun Place.toDoc(): PlaceDoc = PlaceDoc(
    name = name,
    district = district,
    lat = lat,
    lon = lon,
    notify = notify,
    updatedAt = Timestamp(Date(updatedAt)),
)

fun PlaceDoc.toDomain(id: String): Place = Place(
    id = id,
    name = name,
    district = district,
    lat = lat,
    lon = lon,
    notify = notify,
    updatedAt = updatedAt?.toDate()?.time ?: 0L,
)
