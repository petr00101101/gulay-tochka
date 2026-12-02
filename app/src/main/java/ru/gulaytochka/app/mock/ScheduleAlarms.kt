package ru.gulaytochka.app.mock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.gulaytochka.app.GulayApp
import ru.gulaytochka.app.data.SlotWithPlace
import ru.gulaytochka.app.domain.ScheduleEvaluator
import java.util.Calendar

object ScheduleAlarms {
    private const val TAG = "ScheduleAlarms"
    private const val BOUNDARY_BASE = 1000
    private const val BOUNDARY_MAX = 96
    private const val HOURLY_CODE = 999

    private val mutex = Mutex()

    private data class Boundary(
        val minutes: Int,
        /** Calendar days when this wall-clock minute should fire (Mon=0…Sun=6). */
        val dayMask: Int,
    )

    /**
     * Awaitable arming - call from Boot/Alarm/Time receivers inside WakeLock
     * so Doze cannot freeze work before AlarmManager commits.
     */
    suspend fun rescheduleNow(context: Context) = mutex.withLock {
        val appContext = context.applicationContext
        val app = appContext as? GulayApp ?: return@withLock
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val snap = app.container.prefs.snapshot()
        val slots = app.container.schedules.enabledWithPlaces()

        if (!snap.scheduleEnabled) {
            cancelAll(appContext, am)
            // Manual pin still needs hourly revive after OEM kills FGS
            if (snap.manualActive) {
                scheduleHourly(appContext, am)
            }
            return@withLock
        }

        // Schedule ON but no enabled slots: keep hourly so OEM kill can revive FGS
        if (slots.isEmpty()) {
            cancelBoundaries(appContext, am)
            scheduleHourly(appContext, am)
            Log.i(TAG, "schedule on, no slots - hourly watchdog only")
            return@withLock
        }

        cancelAll(appContext, am)

        val snap2 = app.container.prefs.snapshot()
        if (!snap2.scheduleEnabled) {
            // Race: schedule flipped off after cancelAll - keep manual watchdog
            if (snap2.manualActive) {
                scheduleHourly(appContext, am)
            }
            return@withLock
        }

        val liveSlots = app.container.schedules.enabledWithPlaces()
        if (liveSlots.isEmpty()) {
            scheduleHourly(appContext, am)
            Log.i(TAG, "schedule on, slots cleared mid-arm - hourly only")
            return@withLock
        }

        val timed = collectBoundaries(liveSlots)
            .map { boundary ->
                boundary to nextOccurrence(boundary.minutes, boundary.dayMask).timeInMillis
            }
            .sortedBy { it.second }

        if (timed.size > BOUNDARY_MAX) {
            Log.w(TAG, "Boundary count ${timed.size} > $BOUNDARY_MAX - keeping nearest only")
        }

        timed.take(BOUNDARY_MAX)
            .forEachIndexed { index, (_, triggerAt) ->
                val pi = PendingIntent.getBroadcast(
                    appContext,
                    BOUNDARY_BASE + index,
                    Intent(appContext, ScheduleAlarmReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setExact(am, triggerAt, pi)
            }

        scheduleHourly(appContext, am)
    }

    suspend fun cancelNow(context: Context) = mutex.withLock {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAll(appContext, am)
    }

    suspend fun ensureManualWatchdogNow(context: Context) = mutex.withLock {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelBoundaries(appContext, am)
        scheduleHourly(appContext, am)
    }

    private fun scheduleHourly(context: Context, am: AlarmManager) {
        cancelCode(context, am, HOURLY_CODE)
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

    /**
     * Same-day slots: start/end fire on days in the slot mask.
     * Overnight slots: start on masked days; end fires on the *next* calendar day
     * (tail morning), so Mon 22:00-06:00 gets a Tuesday 06:00 alarm.
     */
    private fun collectBoundaries(slots: List<SlotWithPlace>): List<Boundary> {
        // Merge day-masks per wall-clock minute so BOUNDARY_MAX covers more slots
        val byMinute = linkedMapOf<Int, Int>()
        fun add(minute: Int, mask: Int) {
            byMinute[minute] = (byMinute[minute] ?: 0) or mask
        }
        for (swp in slots) {
            val s = swp.slot
            val mask = ScheduleEvaluator.effectiveDaysMask(s.daysMask)
            if (mask == 0) continue // never-active slot - no boundary alarms
            add(s.startMinutes, mask)
            if (s.startMinutes < s.endMinutes) {
                add(s.endMinutes, mask)
            } else if (s.startMinutes > s.endMinutes) {
                var endMask = 0
                for (bit in 0..6) {
                    if ((mask shr bit) and 1 == 1) {
                        endMask = endMask or (1 shl ((bit + 1) % 7))
                    }
                }
                add(s.endMinutes, endMask)
            }
        }
        return byMinute.map { (minute, mask) -> Boundary(minute, mask) }
    }

    private fun cancelBoundaries(context: Context, am: AlarmManager) {
        for (i in 0 until BOUNDARY_MAX) {
            cancelCode(context, am, BOUNDARY_BASE + i)
        }
    }

    private fun cancelAll(context: Context, am: AlarmManager) {
        cancelBoundaries(context, am)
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
        } catch (se: SecurityException) {
            Log.w(TAG, "exact alarm SecurityException - falling back", se)
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } catch (e: Exception) {
                Log.w(TAG, "setAndAllowWhileIdle failed - using set()", e)
                try {
                    am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } catch (e2: Exception) {
                    Log.e(TAG, "Failed to schedule alarm at $triggerAt", e2)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule alarm at $triggerAt", e)
            try {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } catch (e2: Exception) {
                Log.e(TAG, "Final alarm fallback failed", e2)
            }
        }
    }

    /** Next wall-clock occurrence of [minutesOfDay] on a day allowed by [dayMask]. */
    private fun nextOccurrence(minutesOfDay: Int, dayMask: Int): Calendar {
        val clamped = minutesOfDay.coerceIn(0, 24 * 60 - 1)
        val mask = ScheduleEvaluator.effectiveDaysMask(dayMask)
        if (mask == 0) {
            return Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        }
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
            if ((mask shr bit) and 1 == 1) return target
        }

        // Fallback: next calendar day that matches mask (should rarely hit)
        for (offset in 1..14) {
            val target = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, clamped / 60)
                set(Calendar.MINUTE, clamped % 60)
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
            }
            val bit = ScheduleEvaluator.dayBit(target)
            if ((mask shr bit) and 1 == 1) return target
        }
        return Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
    }
}
