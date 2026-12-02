package ru.gulaytochka.app.data

import android.content.Context
import ru.gulaytochka.app.geo.NominatimClient

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val store = JsonStore(appContext)
    val prefs = Prefs(appContext)
    val places = PlaceRepository(store)
    val schedules = ScheduleRepository(store)
    val nominatim = NominatimClient()
}

class PlaceRepository(private val store: JsonStore) {
    fun observe() = store.observePlaces()
    suspend fun all() = store.allPlaces()
    suspend fun get(id: Long) = store.getPlace(id)
    /** @return id or -1 on persist failure */
    suspend fun save(place: PlaceEntity): Long = store.savePlace(place)
    suspend fun delete(place: PlaceEntity): Boolean = store.deletePlace(place)
}

class ScheduleRepository(private val store: JsonStore) {
    fun observeSlots() = store.observeSlots()
    suspend fun allSlots() = store.allSlots()
    suspend fun enabledWithPlaces() = store.enabledWithPlaces()
    /** @return id or -1 on persist failure */
    suspend fun save(slot: ScheduleSlotEntity): Long = store.saveSlot(slot)
    suspend fun delete(id: Long): Boolean = store.deleteSlot(id)
}
