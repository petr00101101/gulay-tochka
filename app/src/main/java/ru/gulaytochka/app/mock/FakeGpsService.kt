package ru.gulaytochka.app.mock

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ru.gulaytochka.app.GulayApp
import ru.gulaytochka.app.MainActivity
import ru.gulaytochka.app.R
import ru.gulaytochka.app.domain.ActiveTarget
import ru.gulaytochka.app.domain.ScheduleEvaluator

class FakeGpsService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null
    private lateinit var engine: FakeGpsEngine

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        engine = FakeGpsEngine(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            else -> {
                if (!hasLocationPermission(this)) {
                    Log.w(TAG, "No location permission")
                    stopSelf()
                    return START_NOT_STICKY
                }
                // Sticky restart / cold start: do not raise FGS if nothing to mock
                val shouldRun = try {
                    runBlocking {
                        val snap = (application as GulayApp).container.prefs.snapshot()
                        snap.scheduleEnabled || snap.manualActive
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "prefs check failed", e)
                    true
                }
                if (!shouldRun) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!enterForeground("Гуляй, точка! работает")) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startLoop()
            }
        }
        return START_STICKY
    }

    private fun enterForeground(text: String): Boolean {
        return try {
            val notification = buildNotification(text)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            false
        }
    }

    private fun startLoop() {
        // Restart so a fresh start after fixing mock-app selection clears fail streak
        loopJob?.cancel()
        engine.resetDenied()
        loopJob = scope.launch {
            var failStreak = 0
            while (isActive) {
                val target = resolveTarget()
                if (target == null) {
                    val snap = (application as GulayApp).container.prefs.snapshot()
                    if (!snap.scheduleEnabled && !snap.manualActive) {
                        updateNotification("Подмена выключена")
                        delay(300)
                        stopEverything()
                        return@launch
                    }
                    updateNotification("Ожидание слота / точки")
                    delay(2_000)
                    continue
                }
                val ok = try {
                    engine.push(target.lat, target.lng)
                } catch (e: Exception) {
                    Log.e(TAG, "push crash guarded", e)
                    false
                }
                if (ok) {
                    failStreak = 0
                    val until = target.untilMinutes
                        ?.let { " до ${ScheduleEvaluator.formatMinutes(it)}" }
                        .orEmpty()
                    updateNotification("Сейчас: ${target.label}$until")
                    delay(2_000) // slower = kinder to emulator
                } else {
                    failStreak++
                    updateNotification("Нужен mock location app в Developer options")
                    if (failStreak >= 5) {
                        // Stop hammering a broken emulator/provider setup
                        updateNotification("Подмена остановлена — настройте mock app")
                        delay(400)
                        stopEverything()
                        return@launch
                    }
                    delay(3_000)
                }
            }
        }
    }

    private suspend fun resolveTarget(): ActiveTarget? {
        val app = application as GulayApp
        val prefs = app.container.prefs.snapshot()
        if (prefs.manualActive && prefs.manualLat != null && prefs.manualLng != null) {
            return ActiveTarget(
                label = prefs.manualLabel ?: "Ручная точка",
                lat = prefs.manualLat,
                lng = prefs.manualLng,
                placeId = prefs.manualPlaceId,
                untilMinutes = null,
                source = "manual",
            )
        }
        if (!prefs.scheduleEnabled) return null
        return ScheduleEvaluator.pickActive(app.container.schedules.enabledWithPlaces())
    }

    private fun stopEverything() {
        loopJob?.cancel()
        loopJob = null
        try {
            engine.shutdown()
        } catch (_: Exception) {
        }
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, GulayApp.CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(text: String) {
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        isRunning = false
        loopJob?.cancel()
        loopJob = null
        try {
            engine.shutdown()
        } catch (_: Exception) {
        }
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "FakeGpsService"
        const val ACTION_STOP = "ru.gulaytochka.app.STOP_FAKE_GPS"
        private const val NOTIF_ID = 42

        @Volatile
        private var isRunning: Boolean = false

        fun hasLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
        }

        fun start(context: Context): Boolean {
            if (!hasLocationPermission(context)) return false
            val i = Intent(context, FakeGpsService::class.java)
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(i)
                } else {
                    context.startService(i)
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "start failed", e)
                false
            }
        }

        fun stop(context: Context) {
            // Only stopService — never startForegroundService(ACTION_STOP) (FGS timeout crash)
            try {
                context.stopService(Intent(context, FakeGpsService::class.java))
            } catch (_: Exception) {
            }
        }

        fun refresh(context: Context) {
            if (!hasLocationPermission(context)) return
            start(context)
        }
    }
}
