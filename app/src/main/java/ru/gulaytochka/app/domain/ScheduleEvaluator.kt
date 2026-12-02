package ru.gulaytochka.app.domain

import ru.gulaytochka.app.data.SlotWithPlace
import java.util.Calendar

data class ActiveTarget(
    val label: String,
    val lat: Double,
    val lng: Double,
    val placeId: Long?,
    val untilMinutes: Int?,
    val source: String,
)

object ScheduleEvaluator {
    fun dayBit(calendar: Calendar = Calendar.getInstance()): Int {
        // Calendar: Sun=1 … Sat=7 → our mask Mon=0 … Sun=6
        return when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun nowMinutes(calendar: Calendar = Calendar.getInstance()): Int =
        calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    fun pickActive(slots: List<SlotWithPlace>, calendar: Calendar = Calendar.getInstance()): ActiveTarget? {
        val bit = dayBit(calendar)
        val now = nowMinutes(calendar)
        val matching = slots.filter { swp ->
            val s = swp.slot
            if (!s.enabled) return@filter false
            if ((s.daysMask shr bit) and 1 == 0) return@filter false
            inRange(now, s.startMinutes, s.endMinutes)
        }
        // Later start wins on overlap
        val best = matching.maxByOrNull { it.slot.startMinutes } ?: return null
        return ActiveTarget(
            label = best.place.name.ifBlank { best.place.address },
            lat = best.place.lat,
            lng = best.place.lng,
            placeId = best.place.id,
            untilMinutes = best.slot.endMinutes,
            source = "schedule",
        )
    }

    fun nextUpcoming(slots: List<SlotWithPlace>, calendar: Calendar = Calendar.getInstance()): ActiveTarget? {
        val bit = dayBit(calendar)
        val now = nowMinutes(calendar)
        val today = slots
            .filter { (it.slot.daysMask shr bit) and 1 == 1 && it.slot.enabled && it.slot.startMinutes > now }
            .minByOrNull { it.slot.startMinutes }
            ?: return null
        return ActiveTarget(
            label = today.place.name.ifBlank { today.place.address },
            lat = today.place.lat,
            lng = today.place.lng,
            placeId = today.place.id,
            untilMinutes = today.slot.startMinutes,
            source = "upcoming",
        )
    }

    private fun inRange(now: Int, start: Int, end: Int): Boolean {
        if (start == end) return false
        // Inclusive end so 00:00–23:59 covers the whole day including 23:59
        return if (start < end) {
            now in start..end
        } else {
            // overnight, e.g. 22:00–06:00
            now >= start || now <= end
        }
    }

    fun formatMinutes(m: Int): String {
        val h = ((m % (24 * 60)) + 24 * 60) % (24 * 60) / 60
        val min = ((m % (24 * 60)) + 24 * 60) % (24 * 60) % 60
        return "%02d:%02d".format(h, min)
    }
}
