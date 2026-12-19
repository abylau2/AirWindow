package kz.airwindow.presentation.widget

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kz.airwindow.domain.repository.AirRepository
import kz.airwindow.domain.repository.PlaceRepository
import kz.airwindow.domain.repository.SettingsRepository
import kz.airwindow.domain.usecase.air.ComputeWindowsUseCase
import kz.airwindow.domain.usecase.air.EvaluateAirGuidanceUseCase
import java.time.Clock

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AirWidgetEntryPoint {
    fun placeRepository(): PlaceRepository
    fun airRepository(): AirRepository
    fun settingsRepository(): SettingsRepository
    fun computeWindows(): ComputeWindowsUseCase
    fun evaluateGuidance(): EvaluateAirGuidanceUseCase
    fun clock(): Clock
}
