package ru.gulaytochka.app.mock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        FakeGpsService.refresh(context)
        ScheduleAlarms.reschedule(context)
    }
}
