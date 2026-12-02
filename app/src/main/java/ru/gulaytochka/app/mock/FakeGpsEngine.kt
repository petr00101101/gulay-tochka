package ru.gulaytochka.app.mock

import android.annotation.SuppressLint
import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Stable mock injector for emulators and devices.
 * Uses only GPS + NETWORK — fused often crashes API 35+ emulator hardware services.
 */
class FakeGpsEngine(context: Context) {
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
    )

    private var ready = false
    private var denied = false
    /** After SecurityException, allow retry so fixing mock-app in Dev Options can recover mid-loop. */
    private var deniedUntilMs = 0L
    private var tick = 0

    @SuppressLint("WrongConstant")
    @Synchronized
    fun ensureProviders(): Boolean {
        val now = System.currentTimeMillis()
        if (denied && now < deniedUntilMs) return false
        if (denied) {
            // Cooldown elapsed — try again (user may have selected mock app)
            denied = false
            ready = false
        }
        if (ready) return true

        var okCount = 0
        var securityHit = false
        providers.forEach { name ->
            try {
                // Always try add — "already exists" is normal; never removeTestProvider
                try {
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
                        Criteria.POWER_LOW,
                        Criteria.ACCURACY_FINE,
                    )
                } catch (_: IllegalArgumentException) {
                    // Provider already registered
                }
                locationManager.setTestProviderEnabled(name, true)
                okCount++
            } catch (se: SecurityException) {
                Log.w(TAG, "Mock location not allowed for $name", se)
                securityHit = true
            } catch (e: Exception) {
                Log.w(TAG, "ensureProviders $name failed", e)
            }
        }
        if (okCount == 0 && securityHit) {
            denied = true
            deniedUntilMs = now + RETRY_MS
            return false
        }
        ready = okCount > 0
        return ready
    }

    /** @return false if mock app not selected / providers unavailable */
    @Synchronized
    fun push(lat: Double, lng: Double): Boolean {
        if (!ensureProviders()) return false
        tick++

        val jitterMeters = 0.4 + Random.nextDouble() * 0.8
        val angle = (tick % 360) * Math.PI / 180.0
        val dLat = (jitterMeters * cos(angle)) / 111_320.0
        val dLng = (jitterMeters * sin(angle)) /
            (111_320.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.2))

        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtimeNanos()
        var anyOk = false
        var securityHit = false

        providers.forEach { name ->
            val loc = Location(name).apply {
                latitude = lat + dLat
                longitude = lng + dLng
                altitude = 155.0
                accuracy = if (name == LocationManager.NETWORK_PROVIDER) 12f else 4f
                speed = 0f
                bearing = 0f
                time = now
                elapsedRealtimeNanos = elapsed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    bearingAccuracyDegrees = 5f
                    speedAccuracyMetersPerSecond = 0.5f
                    verticalAccuracyMeters = 3f
                }
            }
            try {
                locationManager.setTestProviderLocation(name, loc)
                anyOk = true
            } catch (se: SecurityException) {
                Log.w(TAG, "push denied", se)
                securityHit = true
                ready = false
            } catch (e: Exception) {
                Log.w(TAG, "push failed for $name", e)
                ready = false
            }
        }
        if (!anyOk && securityHit) {
            denied = true
            deniedUntilMs = System.currentTimeMillis() + RETRY_MS
        }
        return anyOk
    }

    @Synchronized
    fun shutdown() {
        providers.forEach { name ->
            try {
                locationManager.setTestProviderEnabled(name, false)
            } catch (_: Exception) {
            }
        }
        ready = false
    }

    @Synchronized
    fun resetDenied() {
        denied = false
        deniedUntilMs = 0L
        ready = false
    }

    companion object {
        private const val TAG = "FakeGpsEngine"
        private const val RETRY_MS = 5_000L
    }
}
