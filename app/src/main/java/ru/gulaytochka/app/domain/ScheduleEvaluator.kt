package ru.gulaytochka.app.domain

import ru.gulaytochka.app.data.SlotWithPlace
import java.util.Calendar
import java.util.Locale

data class ActiveTarget(
    val label: String,
    val lat: Double,
    val lng: Double,
    val placeId: Long?,
    val untilMinutes: Int?,
    /** True when overnight evening leg ends after midnight (show «завтра»). */
    val untilNextDay: Boolean = false,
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

    /** Previous weekday bit in Mon=0…Sun=6 space. */
    fun previousDayBit(bit: Int): Int = (bit + 6) % 7

    fun nowMinutes(calendar: Calendar = Calendar.getInstance()): Int =
        calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    /** Empty mask = never active (alarms must not treat 0 as «all days»). */
    fun effectiveDaysMask(daysMask: Int): Int = daysMask

    fun isSlotActive(
        daysMask: Int,
        startMinutes: Int,
        endMinutes: Int,
        enabled: Boolean = true,
        calendar: Calendar = Calendar.getInstance(),
    ): Boolean {
        if (!enabled) return false
        if (startMinutes == endMinutes) return false
        val mask = effectiveDaysMask(daysMask)
        if (mask == 0) return false
        val bit = dayBit(calendar)
        val now = nowMinutes(calendar)
        return if (startMinutes < endMinutes) {
            // Same-day window
            ((mask shr bit) and 1 == 1) && now in startMinutes..endMinutes
        } else {
            // Overnight: evening belongs to start day; morning tail belongs to previous day
            when {
                now >= startMinutes -> ((mask shr bit) and 1 == 1)
                now <= endMinutes -> ((mask shr previousDayBit(bit)) and 1 == 1)
                else -> false
            }
        }
    }

    fun pickActive(slots: List<SlotWithPlace>, calendar: Calendar = Calendar.getInstance()): ActiveTarget? {
        val matching = slots.filter { swp ->
            val s = swp.slot
            isSlotActive(s.daysMask, s.startMinutes, s.endMinutes, s.enabled, calendar)
        }
        // Later start wins on overlap
        val best = matching.maxByOrNull { it.slot.startMinutes } ?: return null
        val overnight = best.slot.startMinutes > best.slot.endMinutes
        val now = nowMinutes(calendar)
        return ActiveTarget(
            label = best.place.name.ifBlank { best.place.address },
            lat = best.place.lat,
            lng = best.place.lng,
            placeId = best.place.id,
            untilMinutes = best.slot.endMinutes,
            untilNextDay = overnight && now >= best.slot.startMinutes,
            source = "schedule",
        )
    }

    fun nextUpcoming(slots: List<SlotWithPlace>, calendar: Calendar = Calendar.getInstance()): ActiveTarget? {
        val enabled = slots.filter { it.slot.enabled && effectiveDaysMask(it.slot.daysMask) != 0 }
        if (enabled.isEmpty()) return null

        val probe = calendar.clone() as Calendar
        val nowMin = nowMinutes(probe)
        val todayBit = dayBit(probe)

        val todayLater = enabled
            .filter { swp ->
                val s = swp.slot
                val mask = effectiveDaysMask(s.daysMask)
                if ((mask shr todayBit) and 1 == 0) return@filter false
                val activeNow = isSlotActive(s.daysMask, s.startMinutes, s.endMinutes, s.enabled, probe)
                if (activeNow) {
                    // Overnight morning tail: tonight's start is still a valid «upcoming»
                    val overnight = s.startMinutes > s.endMinutes
                    val inMorningTail = nowMin <= s.endMinutes
                    return@filter overnight && inMorningTail && s.startMinutes > nowMin
                }
                s.startMinutes > nowMin
            }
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

        for (offset in 1..7) {
            probe.add(Calendar.DAY_OF_YEAR, 1)
            val bit = dayBit(probe)
            val next = enabled
                .filter { (effectiveDaysMask(it.slot.daysMask) shr bit) and 1 == 1 }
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

    fun formatMinutes(m: Int): String {
        val normalized = ((m % (24 * 60)) + 24 * 60) % (24 * 60)
        val h = normalized / 60
        val min = normalized % 60
        return String.format(Locale.US, "%02d:%02d", h, min)
    }
}
