package ru.gulaytochka.app.mock

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.SystemClock
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FakeGpsEngine(context: Context) {
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val providers = buildList {
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add("fused")
        }
    }

    private var installed = false
    private var tick = 0

    @SuppressLint("WrongConstant")
    fun ensureProviders() {
        if (installed) return
        providers.forEach { name ->
            try {
                locationManager.removeTestProvider(name)
            } catch (_: Exception) {
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    locationManager.addTestProvider(
                        name,
                        ProviderProperties.Builder()
                            .setHasNetworkRequirement(false)
                            .setHasSatelliteRequirement(name == LocationManager.GPS_PROVIDER)
                            .setHasCellRequirement(false)
                            .setHasMonetaryCost(false)
                            .setHasAltitudeSupport(true)
                            .setHasSpeedSupport(true)
                            .setHasBearingSupport(true)
                            .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                            .setAccuracy(ProviderProperties.ACCURACY_FINE)
                            .build(),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    locationManager.addTestProvider(
                        name,
                        false,
                        false,
                        false,
                        false,
                        true,
                        true,
                        true,
                        android.location.Criteria.POWER_LOW,
                        android.location.Criteria.ACCURACY_FINE,
                    )
                }
                locationManager.setTestProviderEnabled(name, true)
                installed = true
            } catch (_: SecurityException) {
                // Not selected as mock location app
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    /** @return false if mock location app is not allowed */
    fun push(lat: Double, lng: Double): Boolean {
        ensureProviders()
        if (!installed) return false
        tick++
        val jitterMeters = 1.2 + Random.nextDouble() * 2.5
        val angle = (tick % 360) * Math.PI / 180.0
        val dLat = (jitterMeters * cos(angle)) / 111_320.0
        val dLng = (jitterMeters * sin(angle)) / (111_320.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.2))
        val accuracy = (3f + Random.nextDouble(0.0, 4.0)).toFloat()
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtimeNanos()
        var anyOk = false

        providers.forEach { name ->
            val loc = Location(name).apply {
                latitude = lat + dLat
                longitude = lng + dLng
                altitude = 150.0 + Random.nextDouble(-2.0, 2.0)
                this.accuracy = if (name == LocationManager.NETWORK_PROVIDER) accuracy + 8f else accuracy
                speed = Random.nextDouble(0.0, 0.35).toFloat()
                bearing = Random.nextDouble(0.0, 360.0).toFloat()
                time = now
                elapsedRealtimeNanos = elapsed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    bearingAccuracyDegrees = 12f
                    speedAccuracyMetersPerSecond = 0.4f
                    verticalAccuracyMeters = 4f
                }
            }
            try {
                locationManager.setTestProviderLocation(name, loc)
                anyOk = true
            } catch (_: SecurityException) {
                installed = false
            } catch (_: IllegalArgumentException) {
                installed = false
            }
        }
        return anyOk
    }

    fun shutdown() {
        providers.forEach { name ->
            try {
                locationManager.setTestProviderEnabled(name, false)
            } catch (_: Exception) {
            }
            try {
                locationManager.removeTestProvider(name)
            } catch (_: Exception) {
            }
        }
        installed = false
    }
}
