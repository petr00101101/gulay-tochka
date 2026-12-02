package ru.gulaytochka.app.mock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.gulaytochka.app.GulayApp
import ru.gulaytochka.app.domain.ScheduleEvaluator
import java.util.Calendar

object ScheduleAlarms {
    private const val BOUNDARY_BASE = 1000
    private const val BOUNDARY_MAX = 64
    private const val HOURLY_CODE = 999

    private val mutex = Mutex()

    fun reschedule(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                val app = appContext as? GulayApp ?: return@withLock
                val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val snap = app.container.prefs.snapshot()
                val slots = app.container.schedules.enabledWithPlaces()

                if (!snap.scheduleEnabled || slots.isEmpty()) {
                    cancelAll(appContext, am)
                    return@withLock
                }

                cancelAll(appContext, am)

                // Re-check after cancel — user may have disabled schedule mid-flight
                val snap2 = app.container.prefs.snapshot()
                if (!snap2.scheduleEnabled) {
                    return@withLock
                }

                val boundaries = slots
                    .flatMap { listOf(it.slot.startMinutes, it.slot.endMinutes) }
                    .distinct()
                    .sorted()
                    .take(BOUNDARY_MAX)

                boundaries.forEachIndexed { index, minutes ->
                    val cal = nextOccurrence(minutes, slots.map { it.slot.daysMask })
                    val pi = PendingIntent.getBroadcast(
                        appContext,
                        BOUNDARY_BASE + index,
                        Intent(appContext, ScheduleAlarmReceiver::class.java),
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
                    appContext,
                    HOURLY_CODE,
                    Intent(appContext, ScheduleAlarmReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setExact(am, hourly.timeInMillis, hourlyPi)
            }
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                cancelAll(appContext, am)
            }
        }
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

    /**
     * Next wall-clock occurrence of [minutesOfDay], preferring a day that any slot mask allows.
     * Falls back to tomorrow if no mask match within a week.
     */
    private fun nextOccurrence(minutesOfDay: Int, dayMasks: List<Int>): Calendar {
        val clamped = minutesOfDay.coerceIn(0, 24 * 60 - 1)
        val unionMask = dayMasks.fold(0) { acc, m -> acc or m }.let { if (it == 0) 0b1111111 else it }
        val now = Calendar.getInstance()

        for (offset in 0..7) {
            val target = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, clamped / 60)
                set(Calendar.MINUTE, clamped % 60)
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
            }
            if (!target.after(now)) continue
            val bit = ScheduleEvaluator.dayBit(target)
            if ((unionMask shr bit) and 1 == 1) return target
        }

        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, clamped / 60)
            set(Calendar.MINUTE, clamped % 60)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
