package kz.airwindow.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kz.airwindow.data.local.entity.HourEntity
import kz.airwindow.data.local.entity.PlaceEntity

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places ORDER BY updatedAt DESC")
    suspend fun getAll(): List<PlaceEntity>

    @Query("SELECT * FROM places WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PlaceEntity?

    @Upsert
    suspend fun upsert(place: PlaceEntity)

    @Upsert
    suspend fun upsertAll(places: List<PlaceEntity>)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM places")
    suspend fun clearAll()
}

@Dao
interface HourDao {
    @Query("SELECT * FROM hours WHERE placeId = :placeId ORDER BY epochHour ASC")
    fun observeByPlace(placeId: String): Flow<List<HourEntity>>

    @Query("SELECT * FROM hours WHERE placeId = :placeId ORDER BY epochHour ASC")
    suspend fun getByPlace(placeId: String): List<HourEntity>

    @Query("SELECT MAX(fetchedAt) FROM hours WHERE placeId = :placeId")
    suspend fun getLatestFetchedAt(placeId: String): Long?

    @Upsert
    suspend fun upsertAll(hours: List<HourEntity>)

    @Query("DELETE FROM hours WHERE placeId = :placeId")
    suspend fun deleteByPlace(placeId: String)

    @Transaction
    suspend fun replaceForPlace(placeId: String, hours: List<HourEntity>) {
        deleteByPlace(placeId)
        upsertAll(hours)
    }
}
