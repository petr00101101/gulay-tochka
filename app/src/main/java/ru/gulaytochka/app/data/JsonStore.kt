package ru.gulaytochka.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class JsonStore(context: Context) {
    private val dir = context.filesDir
    private val file = File(dir, "gulay_data.json")
    private val bakFile = File(dir, "gulay_data.bak")
    private val corruptBak = File(dir, "gulay_data.corrupt.bak")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private fun load(): AppData {
        if (!file.exists()) {
            // Prefer recovering from last good backup before seeding defaults
            decodeFile(bakFile)?.let { recovered ->
                Log.w(TAG, "Primary missing - restored from gulay_data.bak")
                runCatching { atomicWrite(recovered) }
                return recovered
            }
            val seed = defaultSeed()
            runCatching { atomicWrite(seed) }
            return seed
        }
        decodeFile(file)?.let { return it }

        Log.e(TAG, "Corrupt gulay_data.json - trying backup")
        runCatching { file.copyTo(corruptBak, overwrite = true) }
        decodeFile(bakFile)?.let { recovered ->
            Log.w(TAG, "Restored gulay_data from .bak")
            runCatching { atomicWrite(recovered) }
            return recovered
        }
        Log.e(TAG, "No usable backup - starting empty store")
        val empty = AppData()
        runCatching { atomicWrite(empty) }
        return empty
    }

    private fun decodeFile(f: File): AppData? {
        if (!f.exists() || f.length() == 0L) return null
        return runCatching {
            json.decodeFromString<AppData>(f.readText())
        }.getOrNull()
    }

    private fun defaultSeed(): AppData = AppData(
        places = listOf(
            PlaceEntity(
                id = 1,
                name = "Красная площадь",
                address = "Москва, Красная площадь",
                lat = 55.7539,
                lng = 37.6208,
                regionKey = "world",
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

    /**
     * Write via temp + atomic move. Keeps [bakFile] as last-known-good copy.
     * On Windows/API, REPLACE_EXISTING avoids fragile File.renameTo onto existing target.
     */
    private fun atomicWrite(data: AppData) {
        val payload = json.encodeToString(data)
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(payload)
        if (file.exists() && file.length() > 0L) {
            runCatching {
                Files.copy(file.toPath(), bakFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
        try {
            Files.move(
                tmp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            // ATOMIC_MOVE may be unsupported across volumes - plain replace
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        runCatching { if (tmp.exists()) tmp.delete() }
    }

    /** @return false if disk write failed - memory left unchanged */
    private suspend fun mutate(transform: (AppData) -> AppData): Boolean = mutex.withLock {
        val next = transform(_data.value)
        val written = withContext(Dispatchers.IO) {
            runCatching { atomicWrite(next) }
        }
        if (written.isFailure) {
            Log.e(TAG, "Failed to persist gulay_data.json", written.exceptionOrNull())
            return@withLock false
        }
        _data.value = next
        true
    }

    fun observePlaces() = _data.map { it.places.sortedBy { p -> p.name.lowercase() } }

    fun observeSlots() = _data.map { it.slots.sortedBy { s -> s.startMinutes } }

    suspend fun allPlaces(): List<PlaceEntity> = _data.value.places.sortedBy { it.name.lowercase() }

    suspend fun getPlace(id: Long): PlaceEntity? = _data.value.places.find { it.id == id }

    /** @return saved id, or -1 if persist failed / id missing */
    suspend fun savePlace(place: PlaceEntity): Long {
        if (place.id != 0L && _data.value.places.none { it.id == place.id }) return -1L
        var newId = place.id
        val ok = mutate { data ->
            if (place.id == 0L) {
                newId = data.nextPlaceId
                data.copy(
                    places = data.places + place.copy(id = newId),
                    nextPlaceId = newId + 1,
                )
            } else {
                newId = place.id
                data.copy(places = data.places.map { if (it.id == place.id) place else it })
            }
        }
        return if (ok) newId else -1L
    }

    suspend fun deletePlace(place: PlaceEntity): Boolean {
        return mutate { data ->
            data.copy(
                places = data.places.filterNot { it.id == place.id },
                slots = data.slots.filterNot { it.placeId == place.id },
            )
        }
    }

    suspend fun allSlots(): List<ScheduleSlotEntity> = _data.value.slots.sortedBy { it.startMinutes }

    suspend fun enabledWithPlaces(): List<SlotWithPlace> {
        val places = _data.value.places.associateBy { it.id }
        return _data.value.slots
            .filter { it.enabled && it.daysMask != 0 }
            .mapNotNull { slot ->
                places[slot.placeId]?.let { SlotWithPlace(slot, it) }
            }
    }

    /** @return saved id, or -1 if persist failed / id missing */
    suspend fun saveSlot(slot: ScheduleSlotEntity): Long {
        if (slot.id != 0L && _data.value.slots.none { it.id == slot.id }) return -1L
        var newId = slot.id
        val ok = mutate { data ->
            if (slot.id == 0L) {
                newId = data.nextSlotId
                data.copy(
                    slots = data.slots + slot.copy(id = newId),
                    nextSlotId = newId + 1,
                )
            } else {
                newId = slot.id
                data.copy(slots = data.slots.map { if (it.id == slot.id) slot else it })
            }
        }
        return if (ok) newId else -1L
    }

    suspend fun deleteSlot(id: Long): Boolean {
        return mutate { data -> data.copy(slots = data.slots.filterNot { it.id == id }) }
    }

    companion object {
        private const val TAG = "JsonStore"
    }
}
