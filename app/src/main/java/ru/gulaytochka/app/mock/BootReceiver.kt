package ru.gulaytochka.app.mock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.gulaytochka.app.GulayApp

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as GulayApp
                val snap = app.container.prefs.snapshot()
                if (snap.scheduleEnabled || snap.manualActive) {
                    when {
                        snap.scheduleEnabled -> ScheduleAlarms.reschedule(context)
                        snap.manualActive -> ScheduleAlarms.ensureManualWatchdog(context)
                    }
                    if (FakeGpsService.hasLocationPermission(context)) {
                        FakeGpsService.start(context)
                    }
                    // Without location permission alarms still re-arm; FGS waits until grant
                } else {
                    ScheduleAlarms.cancel(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
