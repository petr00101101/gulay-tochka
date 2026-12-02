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
import java.util.Calendar

object ScheduleAlarms {
    private const val BOUNDARY_BASE = 1000
    private const val BOUNDARY_MAX = 64
    private const val HOURLY_CODE = 999

    fun reschedule(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val app = context.applicationContext as? GulayApp ?: return@launch
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val snap = app.container.prefs.snapshot()
            val slots = app.container.schedules.enabledWithPlaces()

            // Do not keep firing alarms when schedule is off or there are no slots
            if (!snap.scheduleEnabled || slots.isEmpty()) {
                cancelAll(context, am)
                return@launch
            }

            cancelAll(context, am)

            val boundaries = slots
                .flatMap { listOf(it.slot.startMinutes, it.slot.endMinutes) }
                .distinct()
                .take(BOUNDARY_MAX)

            boundaries.forEachIndexed { index, minutes ->
                val cal = nextOccurrence(minutes)
                val pi = PendingIntent.getBroadcast(
                    context,
                    BOUNDARY_BASE + index,
                    Intent(context, ScheduleAlarmReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setExact(am, cal.timeInMillis, pi)
            }

            val hourly = Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 5)
                set(Calendar.MILLISECOND, 0)
            }
            val hourlyPi = PendingIntent.getBroadcast(
                context,
                HOURLY_CODE,
                Intent(context, ScheduleAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setExact(am, hourly.timeInMillis, hourlyPi)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAll(context, am)
    }

    private fun cancelAll(context: Context, am: AlarmManager) {
        for (i in 0 until BOUNDARY_MAX) {
            cancelCode(context, am, BOUNDARY_BASE + i)
        }
        cancelCode(context, am, HOURLY_CODE)
    }

    private fun cancelCode(context: Context, am: AlarmManager, code: Int) {
        val pi = PendingIntent.getBroadcast(
            context,
            code,
            Intent(context, ScheduleAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }

    private fun setExact(am: AlarmManager, triggerAt: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } catch (_: Exception) {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: Exception) {
        }
    }

    private fun nextOccurrence(minutesOfDay: Int): Calendar {
        val clamped = minutesOfDay.coerceIn(0, 24 * 60 - 1)
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, clamped / 60)
            set(Calendar.MINUTE, clamped % 60)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target
    }
}
