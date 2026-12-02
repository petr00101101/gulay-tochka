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
        val enabled = slots.filter { it.slot.enabled }
        if (enabled.isEmpty()) return null

        val probe = calendar.clone() as Calendar
        val nowMin = nowMinutes(probe)
        val todayBit = dayBit(probe)

        val todayLater = enabled
            .filter { (it.slot.daysMask shr todayBit) and 1 == 1 && it.slot.startMinutes > nowMin }
            .minByOrNull { it.slot.startMinutes }
        if (todayLater != null) {
            return ActiveTarget(
                label = todayLater.place.name.ifBlank { todayLater.place.address },
                lat = todayLater.place.lat,
                lng = todayLater.place.lng,
                placeId = todayLater.place.id,
                untilMinutes = todayLater.slot.startMinutes,
                source = "upcoming",
            )
        }

        // Look ahead up to a week for the next matching day
        for (offset in 1..7) {
            probe.add(Calendar.DAY_OF_YEAR, 1)
            val bit = dayBit(probe)
            val next = enabled
                .filter { (it.slot.daysMask shr bit) and 1 == 1 }
                .minByOrNull { it.slot.startMinutes }
            if (next != null) {
                return ActiveTarget(
                    label = next.place.name.ifBlank { next.place.address },
                    lat = next.place.lat,
                    lng = next.place.lng,
                    placeId = next.place.id,
                    untilMinutes = next.slot.startMinutes,
                    source = "upcoming",
                )
            }
        }
        return null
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
        val normalized = ((m % (24 * 60)) + 24 * 60) % (24 * 60)
        val h = normalized / 60
        val min = normalized % 60
        return String.format(java.util.Locale.US, "%02d:%02d", h, min)
    }
}
