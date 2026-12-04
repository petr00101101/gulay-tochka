package ru.gulaytochka.app.data

import kotlinx.serialization.Serializable

@Serializable
data class PlaceEntity(
    val id: Long = 0,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val regionKey: String = "world",
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ScheduleSlotEntity(
    val id: Long = 0,
    val placeId: Long,
    /** Bitmask: bit0=Mon … bit6=Sun */
    val daysMask: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val enabled: Boolean = true,
)

data class SlotWithPlace(
    val slot: ScheduleSlotEntity,
    val place: PlaceEntity,
)

@Serializable
data class AppData(
    val places: List<PlaceEntity> = emptyList(),
    val slots: List<ScheduleSlotEntity> = emptyList(),
    val nextPlaceId: Long = 1,
    val nextSlotId: Long = 1,
)
