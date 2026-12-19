package kz.airwindow.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import kz.airwindow.data.local.dao.HourDao
import kz.airwindow.data.local.dao.PlaceDao
import kz.airwindow.data.local.entity.HourEntity
import kz.airwindow.data.local.entity.PlaceEntity

@Database(
    entities = [PlaceEntity::class, HourEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AirDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun hourDao(): HourDao
}
