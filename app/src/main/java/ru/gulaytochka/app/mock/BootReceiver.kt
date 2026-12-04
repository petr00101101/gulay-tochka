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
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        if (!isBoot) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReceiverWake.withLock(context, "boot") {
                    val app = context.applicationContext as GulayApp
                    val snap = app.container.prefs.snapshot()
                    if (snap.scheduleEnabled || snap.manualActive) {
                        when {
                            snap.scheduleEnabled -> ScheduleAlarms.rescheduleNow(context)
                            snap.manualActive -> ScheduleAlarms.ensureManualWatchdogNow(context)
                        }
                        if (FakeGpsService.hasLocationPermission(context) &&
                            ru.gulaytochka.app.util.MockStatus.hasNotifications(context)
                        ) {
                            FakeGpsService.start(context)
                        }
                    } else {
                        ScheduleAlarms.cancelNow(context)
                        FakeGpsService.stop(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
