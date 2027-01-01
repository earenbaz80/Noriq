package com.nvgps.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat

data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val speed: Float,
    val bearing: Float,
    val altitude: Double,
)

class LocationTracker(
    context: Context,
    private val onLocation: (UserLocation) -> Unit,
) : LocationListener {

    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private var running = false

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        val manager = locationManager ?: return
        if (!hasPermission()) return

        running = true
        val updateProviders = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        ).filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        // La ubicación pasiva también sirve para arrancar con la última conocida.
        val historyProviders = (updateProviders + LocationManager.PASSIVE_PROVIDER)
            .distinct()
            .filter { provider ->
                runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            }

        val lastKnown = historyProviders
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
            .maxByOrNull { it.time }
        lastKnown?.let(::publish)

        updateProviders.forEach { provider ->
            try {
                manager.requestLocationUpdates(
                    provider,
                    1_000L,
                    1f,
                    this,
                    Looper.getMainLooper(),
                )
            } catch (_: SecurityException) {
                // The permission can change while the app is running. Skip this provider.
            } catch (_: IllegalArgumentException) {
                // The provider is not available on this device. Skip it.
            }
        }
    }

    fun stop() {
        if (!running) return
        running = false
        try {
            locationManager?.removeUpdates(this)
        } catch (_: SecurityException) {
            // Permission was revoked. There is nothing left to stop.
        }
    }

    override fun onLocationChanged(location: Location) {
        publish(location)
    }

    private fun publish(location: Location) {
        onLocation(
            UserLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracy = if (location.hasAccuracy()) location.accuracy else 0f,
                speed = if (location.hasSpeed()) location.speed else 0f,
                bearing = if (location.hasBearing()) location.bearing else 0f,
                altitude = if (location.hasAltitude()) location.altitude else 0.0,
            ),
        )
    }

    private fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }
}
