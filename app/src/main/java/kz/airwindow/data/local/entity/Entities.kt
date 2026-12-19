package kz.airwindow.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val district: String?,
    val lat: Double,
    val lon: Double,
    val notify: Boolean,
    val updatedAt: Long,
)

@Entity(
    tableName = "hours",
    primaryKeys = ["placeId", "epochHour"],
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("placeId")],
)
data class HourEntity(
    val placeId: String,
    val epochHour: Long,
    val pm25: Double?,
    val pm10: Double?,
    val usAqi: Int?,
    val fetchedAt: Long,
)
