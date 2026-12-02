package ru.gulaytochka.app.mock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.gulaytochka.app.GulayApp
import ru.gulaytochka.app.domain.ScheduleEvaluator
import java.util.Calendar

object ScheduleAlarms {
    fun reschedule(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val app = context.applicationContext as? GulayApp ?: return@launch
            val slots = app.container.schedules.enabledWithPlaces()
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val boundaries = slots.flatMap { listOf(it.slot.startMinutes, it.slot.endMinutes) }.distinct()
            boundaries.forEachIndexed { index, minutes ->
                val cal = nextOccurrence(minutes)
                val pi = PendingIntent.getBroadcast(
                    context,
                    1000 + index,
                    Intent(context, ScheduleAlarmReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
            }
            // Also tick every hour as safety net
            val hourly = Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 5)
            }
            val hourlyPi = PendingIntent.getBroadcast(
                context,
                999,
                Intent(context, ScheduleAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hourly.timeInMillis, hourlyPi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, hourly.timeInMillis, hourlyPi)
            }
        }
    }

    private fun nextOccurrence(minutesOfDay: Int): Calendar {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
            set(Calendar.MINUTE, minutesOfDay % 60)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.before(now) || ScheduleEvaluator.nowMinutes(now) >= minutesOfDay) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target
    }
}
