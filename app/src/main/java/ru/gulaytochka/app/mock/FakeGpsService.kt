package ru.gulaytochka.app.mock

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
        engine = FakeGpsEngine(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopInternal()
                return START_NOT_STICKY
            }
            else -> startInternal()
        }
        return START_STICKY
    }

    private fun startInternal() {
        val notification = buildNotification("Запуск…")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive) {
                val target = resolveTarget()
                if (target == null) {
                    engine.shutdown()
                    updateNotification("Ожидание слота расписания")
                } else {
                    try {
                        engine.push(target.lat, target.lng)
                        val until = target.untilMinutes?.let { " до ${ScheduleEvaluator.formatMinutes(it)}" }.orEmpty()
                        updateNotification("Сейчас: ${target.label}$until")
                    } catch (_: SecurityException) {
                        updateNotification("Выберите приложение в «Фиктивные местоположения»")
                    }
                }
                delay(1000)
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
        val slots = app.container.schedules.enabledWithPlaces()
        return ScheduleEvaluator.pickActive(slots)
    }

    private fun stopInternal() {
        loopJob?.cancel()
        loopJob = null
        engine.shutdown()
        stopForeground(STOP_FOREGROUND_REMOVE)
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
            .setSmallIcon(R.drawable.ic_splash_mark)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    override fun onDestroy() {
        loopJob?.cancel()
        engine.shutdown()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "ru.gulaytochka.app.STOP_FAKE_GPS"
        private const val NOTIF_ID = 42

        fun start(context: Context) {
            val i = Intent(context, FakeGpsService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun stop(context: Context) {
            val i = Intent(context, FakeGpsService::class.java).setAction(ACTION_STOP)
            context.startService(i)
        }

        fun refresh(context: Context) {
            start(context)
        }
    }
}
