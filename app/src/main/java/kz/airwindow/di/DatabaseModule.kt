package kz.airwindow.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kz.airwindow.data.local.AirDatabase
import kz.airwindow.data.local.dao.HourDao
import kz.airwindow.data.local.dao.PlaceDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AirDatabase =
        Room.databaseBuilder(context, AirDatabase::class.java, "air_window.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun providePlaceDao(db: AirDatabase): PlaceDao = db.placeDao()

    @Provides
    fun provideHourDao(db: AirDatabase): HourDao = db.hourDao()
}
