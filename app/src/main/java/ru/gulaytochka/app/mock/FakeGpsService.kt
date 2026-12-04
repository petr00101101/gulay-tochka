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
import android.os.Looper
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.gulaytochka.app.GulayApp
import ru.gulaytochka.app.MainActivity
import ru.gulaytochka.app.R
import ru.gulaytochka.app.domain.ActiveTarget
import ru.gulaytochka.app.domain.ScheduleEvaluator
import ru.gulaytochka.app.util.MockStatus
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class FakeGpsService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val loopMutex = Mutex()
    private var loopJob: Job? = null
    private var providersIdle = true
    private lateinit var engine: FakeGpsEngine

    override fun onCreate() {
        super.onCreate()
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
                    signalStartResult(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                // Must enter FGS quickly (no runBlocking). Then verify prefs async.
                if (!enterForeground("Гуляй, точка! работает")) {
                    signalStartResult(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                signalStartResult(true)
                scope.launch {
                    val shouldRun = try {
                        val snap = (application as GulayApp).container.prefs.snapshot()
                        snap.scheduleEnabled || snap.manualActive
                    } catch (e: Exception) {
                        Log.w(TAG, "prefs check failed - stopping", e)
                        false
                    }
                    if (!shouldRun) {
                        stopEverything()
                        return@launch
                    }
                    startLoop()
                }
                // Sticky only after FGS is up; system may restart us while spoof is intended
                return START_STICKY
            }
        }
    }

    private fun signalStartResult(ok: Boolean) {
        pendingStart.getAndSet(null)?.let { gate ->
            gate.result.set(ok)
            gate.latch.countDown()
        }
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

    private suspend fun startLoop() {
        loopMutex.withLock {
            // Restart so a fresh start after fixing mock-app selection clears fail streak
            loopJob?.cancel()
            engine.resetDenied()
            providersIdle = true
            loopJob = scope.launch {
                var failStreak = 0
                while (isActive) {
                    if (!hasLocationPermission(this@FakeGpsService)) {
                        updateNotification("Нет разрешения геолокации - подмена остановлена")
                        stopEverything()
                        return@launch
                    }
                    val target = try {
                        resolveTarget()
                    } catch (e: Exception) {
                        Log.e(TAG, "resolveTarget failed - stopping", e)
                        stopEverything()
                        return@launch
                    }
                    if (target == null) {
                        val snap = try {
                            (application as GulayApp).container.prefs.snapshot()
                        } catch (e: Exception) {
                            Log.e(TAG, "prefs snapshot failed - stopping", e)
                            stopEverything()
                            return@launch
                        }
                        if (!snap.scheduleEnabled && !snap.manualActive) {
                            updateNotification("Подмена выключена")
                            delay(300)
                            stopEverything()
                            return@launch
                        }
                        // Soft-pause between slots: stop pushing but keep providers registered
                        // so the next slot can resume cleanly on emulator (full shutdown on stop only).
                        providersIdle = true
                        updateNotification("Ожидание слота / точки")
                        delay(2_000)
                        continue
                    }
                    if (providersIdle) {
                        engine.resetDenied()
                    }
                    val ok = try {
                        engine.push(target.lat, target.lng)
                    } catch (e: Exception) {
                        Log.e(TAG, "push crash guarded", e)
                        false
                    }
                    if (ok) {
                        failStreak = 0
                        providersIdle = false
                        val until = target.untilMinutes?.let { m ->
                            val t = ScheduleEvaluator.formatMinutes(m)
                            if (target.untilNextDay) " до $t (завтра)" else " до $t"
                        }.orEmpty()
                        updateNotification("Сейчас: ${target.label}$until")
                        delay(2_000) // slower = kinder to emulator
                    } else {
                        failStreak++
                        // Recover mid-loop after user picks mock app in Developer options
                        if (failStreak % 2 == 0) {
                            engine.resetDenied()
                        }
                        updateNotification("Выберите Гуляй, точка! в параметрах разработчика")
                        if (failStreak >= 8) {
                            updateNotification("Ждём настройки mock location - сервис активен")
                            engine.resetDenied()
                            failStreak = 0
                            delay(5_000)
                        } else {
                            delay(3_000)
                        }
                    }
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
        // Xiaomi/MIUI can be slow to deliver onStartCommand; keep under ANR but above OEM lag
        private const val START_WAIT_MS = 8_000L

        private data class StartGate(
            val latch: CountDownLatch = CountDownLatch(1),
            val result: AtomicBoolean = AtomicBoolean(false),
        )

        private val pendingStart = AtomicReference<StartGate?>(null)
        private val startLock = Any()

        fun hasLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
        }

        /**
         * Starts FGS and waits briefly until [startForeground] succeeds (or fails).
         * MUST be called off the main thread: [onStartCommand] also runs on main, so awaiting
         * the latch on main deadlocks until timeout (seen on Xiaomi Pad / MIUI).
         * Serialized: parallel start() must not overwrite each other's StartGate.
         */
        fun start(context: Context): Boolean {
            if (!hasLocationPermission(context)) return false
            if (!MockStatus.hasNotifications(context)) return false
            check(Looper.myLooper() != Looper.getMainLooper()) {
                "FakeGpsService.start must not run on main thread"
            }
            synchronized(startLock) {
                val gate = StartGate()
                pendingStart.set(gate)
                val i = Intent(context, FakeGpsService::class.java)
                return try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(i)
                    } else {
                        context.startService(i)
                    }
                    val signaled = gate.latch.await(START_WAIT_MS, TimeUnit.MILLISECONDS)
                    if (!signaled) {
                        pendingStart.compareAndSet(gate, null)
                        Log.w(TAG, "start not confirmed within ${START_WAIT_MS}ms - retrying refresh")
                        // Intent may still be in flight; fire-and-forget revive, keep prefs
                        refresh(context)
                        return true
                    }
                    gate.result.get()
                } catch (e: IllegalStateException) {
                    pendingStart.compareAndSet(gate, null)
                    Log.e(TAG, "startForegroundService not allowed", e)
                    false
                } catch (e: SecurityException) {
                    pendingStart.compareAndSet(gate, null)
                    Log.e(TAG, "start SecurityException", e)
                    false
                } catch (e: Exception) {
                    pendingStart.compareAndSet(gate, null)
                    Log.e(TAG, "start failed", e)
                    false
                }
            }
        }

        fun stop(context: Context) {
            // Only stopService - never startForegroundService(ACTION_STOP) (FGS timeout crash)
            pendingStart.getAndSet(null)?.let { gate ->
                gate.result.set(false)
                gate.latch.countDown()
            }
            try {
                context.stopService(Intent(context, FakeGpsService::class.java))
            } catch (_: Exception) {
            }
        }

        fun refresh(context: Context) {
            if (!hasLocationPermission(context)) return
            // Fire-and-forget revive - do not block receivers on start confirmation
            if (!MockStatus.hasNotifications(context)) return
            try {
                val i = Intent(context, FakeGpsService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(i)
                } else {
                    context.startService(i)
                }
            } catch (e: Exception) {
                Log.w(TAG, "refresh failed", e)
            }
        }
    }
}
