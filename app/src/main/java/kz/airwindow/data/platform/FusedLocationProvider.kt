package kz.airwindow.data.platform

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kz.airwindow.domain.model.Coordinates
import kz.airwindow.domain.repository.LocationProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Сначала Google Play services (быстро и экономно), а если их нет или они молчат —
 * системный LocationManager. Каждый шаг ограничен таймаутом, чтобы кнопка «Определить» не висела.
 */
@Singleton
class FusedLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocationProvider {

    override suspend fun getCurrentLocation(): Result<Coordinates> = runCatching {
        val loc = fromPlayServices() ?: fromLocationManager() ?: error("Location unavailable")
        Coordinates(lat = loc.latitude, lon = loc.longitude)
    }

    @SuppressLint("MissingPermission")
    private suspend fun fromPlayServices(): Location? = runCatching {
        withTimeoutOrNull(PLAY_TIMEOUT_MS) {
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token).await()
                ?: client.lastLocation.await()
        }
    }.getOrNull()

    @SuppressLint("MissingPermission")
    private suspend fun fromLocationManager(): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = manager.getProviders(true)
        if (providers.isEmpty()) return null
        val lastKnown = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < FRESH_MS) return lastKnown
        val provider = when {
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            else -> providers.first()
        }
        return withTimeoutOrNull(MANAGER_TIMEOUT_MS) { currentFrom(manager, provider) } ?: lastKnown
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentFrom(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                manager.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        manager.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }
                }
                cont.invokeOnCancellation { manager.removeUpdates(listener) }
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }
        }

    private companion object {
        const val PLAY_TIMEOUT_MS = 6_000L
        const val MANAGER_TIMEOUT_MS = 12_000L
        const val FRESH_MS = 10 * 60 * 1000L
    }
}
