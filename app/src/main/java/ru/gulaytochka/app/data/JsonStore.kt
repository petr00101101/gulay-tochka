package ru.gulaytochka.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class JsonStore(context: Context) {
    private val file = File(context.filesDir, "gulay_data.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private fun load(): AppData {
        if (!file.exists()) {
            val seed = defaultSeed()
            runCatching { atomicWrite(seed) }
            return seed
        }
        return runCatching {
            json.decodeFromString<AppData>(file.readText())
        }.getOrElse { err ->
            Log.e(TAG, "Corrupt gulay_data.json — backing up", err)
            runCatching {
                val bak = File(file.parentFile, "gulay_data.corrupt.bak")
                file.copyTo(bak, overwrite = true)
            }
            val empty = AppData()
            runCatching { atomicWrite(empty) }
            empty
        }
    }

    private fun defaultSeed(): AppData = AppData(
        places = listOf(
            PlaceEntity(
                id = 1,
                name = "Красная площадь",
                address = "Москва, Красная площадь",
                lat = 55.7539,
                lng = 37.6208,
                regionKey = "msk",
            ),
        ),
        slots = listOf(
            ScheduleSlotEntity(
                id = 1,
                placeId = 1,
                daysMask = 0b1111111,
                startMinutes = 0,
                endMinutes = 23 * 60 + 59,
                enabled = true,
            ),
        ),
        nextPlaceId = 2,
        nextSlotId = 2,
    )

    private fun atomicWrite(data: AppData) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(data))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    private suspend fun mutate(transform: (AppData) -> AppData): AppData = mutex.withLock {
        val next = transform(_data.value)
        val written = runCatching { atomicWrite(next) }
        if (written.isFailure) {
            Log.e(TAG, "Failed to persist gulay_data.json", written.exceptionOrNull())
            return@withLock _data.value
        }
        _data.value = next
        next
    }

    fun observePlaces() = _data.map { it.places.sortedBy { p -> p.name.lowercase() } }

    fun observeSlots() = _data.map { it.slots.sortedBy { s -> s.startMinutes } }

    suspend fun allPlaces(): List<PlaceEntity> = _data.value.places.sortedBy { it.name.lowercase() }

    suspend fun getPlace(id: Long): PlaceEntity? = _data.value.places.find { it.id == id }

    suspend fun savePlace(place: PlaceEntity): Long {
        var newId = place.id
        mutate { data ->
            if (place.id == 0L) {
                newId = data.nextPlaceId
                data.copy(
                    places = data.places + place.copy(id = newId),
                    nextPlaceId = newId + 1,
                )
            } else {
                data.copy(places = data.places.map { if (it.id == place.id) place else it })
            }
        }
        return newId
    }

    suspend fun deletePlace(place: PlaceEntity) {
        mutate { data ->
            data.copy(
                places = data.places.filterNot { it.id == place.id },
                slots = data.slots.filterNot { it.placeId == place.id },
            )
        }
    }

    suspend fun allSlots(): List<ScheduleSlotEntity> = _data.value.slots.sortedBy { it.startMinutes }

    suspend fun enabledWithPlaces(): List<SlotWithPlace> {
        val places = _data.value.places.associateBy { it.id }
        return _data.value.slots.filter { it.enabled }.mapNotNull { slot ->
            places[slot.placeId]?.let { SlotWithPlace(slot, it) }
        }
    }

    suspend fun saveSlot(slot: ScheduleSlotEntity): Long {
        var newId = slot.id
        mutate { data ->
            if (slot.id == 0L) {
                newId = data.nextSlotId
                data.copy(
                    slots = data.slots + slot.copy(id = newId),
                    nextSlotId = newId + 1,
                )
            } else {
                data.copy(slots = data.slots.map { if (it.id == slot.id) slot else it })
            }
        }
        return newId
    }

    suspend fun deleteSlot(id: Long) {
        mutate { data -> data.copy(slots = data.slots.filterNot { it.id == id }) }
    }

    companion object {
        private const val TAG = "JsonStore"
    }
}
