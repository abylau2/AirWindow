package kz.airwindow.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kz.airwindow.data.platform.AndroidNotifier
import kz.airwindow.data.platform.FusedLocationProvider
import kz.airwindow.data.platform.OkHttpMapLinkResolver
import kz.airwindow.data.repository.AirRepositoryImpl
import kz.airwindow.data.repository.AuthRepositoryImpl
import kz.airwindow.data.repository.PlaceRepositoryImpl
import kz.airwindow.data.repository.SettingsRepositoryImpl
import kz.airwindow.data.repository.WeatherRepositoryImpl
import kz.airwindow.domain.repository.AirRepository
import kz.airwindow.domain.repository.AuthRepository
import kz.airwindow.domain.repository.LocationProvider
import kz.airwindow.domain.repository.MapLinkResolver
import kz.airwindow.domain.repository.Notifier
import kz.airwindow.domain.repository.PlaceRepository
import kz.airwindow.domain.repository.SettingsRepository
import kz.airwindow.domain.repository.WeatherRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAirRepository(impl: AirRepositoryImpl): AirRepository

    @Binds
    @Singleton
    abstract fun bindPlaceRepository(impl: PlaceRepositoryImpl): PlaceRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindLocationProvider(impl: FusedLocationProvider): LocationProvider

    @Binds
    @Singleton
    abstract fun bindNotifier(impl: AndroidNotifier): Notifier

    @Binds
    @Singleton
    abstract fun bindMapLinkResolver(impl: OkHttpMapLinkResolver): MapLinkResolver

    @Binds
    @Singleton
    abstract fun bindWeatherRepository(impl: WeatherRepositoryImpl): WeatherRepository
}
