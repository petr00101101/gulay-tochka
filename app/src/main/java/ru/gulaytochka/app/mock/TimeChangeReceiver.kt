package ru.gulaytochka.app.mock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.gulaytochka.app.GulayApp

/** Re-arm schedule after wall-clock / timezone jumps. */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        // ACTION_TIME_CHANGED == "android.intent.action.TIME_SET"
        if (action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_DATE_CHANGED
        ) {
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReceiverWake.withLock(context, "time") {
                    val app = context.applicationContext as? GulayApp ?: return@withLock
                    val snap = app.container.prefs.snapshot()
                    when {
                        snap.scheduleEnabled -> {
                            ScheduleAlarms.rescheduleNow(context)
                            if (FakeGpsService.hasLocationPermission(context)) {
                                FakeGpsService.refresh(context)
                            }
                        }
                        snap.manualActive -> {
                            ScheduleAlarms.ensureManualWatchdogNow(context)
                            if (FakeGpsService.hasLocationPermission(context)) {
                                FakeGpsService.refresh(context)
                            }
                        }
                        else -> {
                            ScheduleAlarms.cancelNow(context)
                            FakeGpsService.stop(context)
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
