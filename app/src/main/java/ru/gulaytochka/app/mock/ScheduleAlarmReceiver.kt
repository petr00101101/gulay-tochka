package ru.gulaytochka.app.mock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.gulaytochka.app.GulayApp

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReceiverWake.withLock(context, "alarm") {
                    val app = context.applicationContext as? GulayApp
                    val snap = app?.container?.prefs?.snapshot()
                    if (snap != null && (snap.scheduleEnabled || snap.manualActive)) {
                        FakeGpsService.refresh(context)
                    }
                    when {
                        snap?.scheduleEnabled == true -> ScheduleAlarms.rescheduleNow(context)
                        snap?.manualActive == true -> ScheduleAlarms.ensureManualWatchdogNow(context)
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
