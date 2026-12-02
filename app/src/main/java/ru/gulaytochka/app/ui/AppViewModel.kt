package ru.gulaytochka.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.gulaytochka.app.GulayApp
import ru.gulaytochka.app.data.PlaceEntity
import ru.gulaytochka.app.data.ScheduleSlotEntity
import ru.gulaytochka.app.domain.ActiveTarget
import ru.gulaytochka.app.domain.ScheduleEvaluator
import ru.gulaytochka.app.geo.CoordParser
import ru.gulaytochka.app.geo.CoverageBox
import ru.gulaytochka.app.geo.GeoHit
import ru.gulaytochka.app.geo.Region
import ru.gulaytochka.app.mock.FakeGpsService
import ru.gulaytochka.app.mock.ScheduleAlarms
import ru.gulaytochka.app.util.MockStatus

data class TodayUi(
    val scheduleEnabled: Boolean = false,
    val manualActive: Boolean = false,
    val active: ActiveTarget? = null,
    val upcoming: ActiveTarget? = null,
    val places: List<PlaceEntity> = emptyList(),
    val slots: List<ScheduleSlotEntity> = emptyList(),
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as GulayApp).container

    private val _today = MutableStateFlow(TodayUi())
    val today: StateFlow<TodayUi> = _today

    val places = container.places.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val slots = container.schedules.observeSlots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hideMockPackages = container.prefs.hideMockPackagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val searchHits = MutableStateFlow<List<GeoHit>>(emptyList())
    val searching = MutableStateFlow(false)
    val reverseLabel = MutableStateFlow<String?>(null)
    val statusMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            combine(
                container.prefs.scheduleEnabledFlow,
                container.prefs.manualActiveFlow,
                container.places.observe(),
                container.schedules.observeSlots(),
            ) { _, _, _, _ -> }
                .collect { rebuildToday() }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                rebuildToday()
            }
        }
    }

    private suspend fun rebuildToday() {
        val prefs = container.prefs.snapshot()
        val placeList = container.places.all()
        val fullSlots = container.schedules.allSlots()
        val withPlaces = container.schedules.enabledWithPlaces()
        val active = when {
            prefs.manualActive && prefs.manualLat != null && prefs.manualLng != null -> ActiveTarget(
                label = prefs.manualLabel ?: "Ручная точка",
                lat = prefs.manualLat,
                lng = prefs.manualLng,
                placeId = prefs.manualPlaceId,
                untilMinutes = null,
                source = "manual",
            )
            prefs.scheduleEnabled -> ScheduleEvaluator.pickActive(withPlaces)
            else -> null
        }
        _today.value = TodayUi(
            scheduleEnabled = prefs.scheduleEnabled,
            manualActive = prefs.manualActive,
            active = active,
            upcoming = ScheduleEvaluator.nextUpcoming(withPlaces),
            places = placeList,
            slots = fullSlots,
        )
    }

    fun refreshSetupHints() {
        // Only surface blockers; do not wipe operational success messages
        MockStatus.readinessMessage(getApplication())?.let { statusMessage.value = it }
    }

    fun setScheduleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            if (enabled) {
                MockStatus.readinessMessage(app)?.let {
                    statusMessage.value = it
                    return@launch
                }
            }
            container.prefs.setScheduleEnabled(enabled)
            if (enabled) {
                container.prefs.clearManualPin()
                ScheduleAlarms.reschedule(app)
                val started = FakeGpsService.start(app)
                val active = ScheduleEvaluator.pickActive(container.schedules.enabledWithPlaces())
                statusMessage.value = when {
                    !started -> "Не удалось запустить сервис"
                    active == null -> "Расписание вкл, но сейчас нет активного слота — добавьте слот на сегодня"
                    else -> "Активно: ${active.label}"
                }
            } else {
                val snap = container.prefs.snapshot()
                if (!snap.manualActive) FakeGpsService.stop(app)
                statusMessage.value = null
            }
            rebuildToday()
        }
    }

    fun pinPlaceNow(place: PlaceEntity) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            MockStatus.readinessMessage(app)?.let {
                statusMessage.value = it
                return@launch
            }
            container.prefs.setScheduleEnabled(false)
            container.prefs.setManualPin(
                active = true,
                placeId = place.id,
                lat = place.lat,
                lng = place.lng,
                label = place.name.ifBlank { place.address },
            )
            val started = FakeGpsService.start(app)
            statusMessage.value = if (started) {
                "Ручная точка: ${place.name}"
            } else {
                "Не удалось запустить подмену"
            }
            rebuildToday()
        }
    }

    fun clearManual() {
        viewModelScope.launch {
            container.prefs.clearManualPin()
            val snap = container.prefs.snapshot()
            if (!snap.scheduleEnabled) FakeGpsService.stop(getApplication())
            else FakeGpsService.refresh(getApplication())
            rebuildToday()
        }
    }

    fun savePlace(name: String, address: String, lat: Double, lng: Double, regionKey: String, id: Long = 0) {
        viewModelScope.launch {
            container.places.save(
                PlaceEntity(
                    id = id,
                    name = name.ifBlank { address.take(40) },
                    address = address,
                    lat = lat,
                    lng = lng,
                    regionKey = regionKey,
                ),
            )
            rebuildToday()
        }
    }

    fun deletePlace(place: PlaceEntity) {
        viewModelScope.launch {
            container.places.delete(place)
            rebuildToday()
        }
    }

    fun saveSlot(slot: ScheduleSlotEntity) {
        viewModelScope.launch {
            container.schedules.save(slot)
            ScheduleAlarms.reschedule(getApplication())
            FakeGpsService.refresh(getApplication())
            rebuildToday()
        }
    }

    fun deleteSlot(id: Long) {
        viewModelScope.launch {
            container.schedules.delete(id)
            ScheduleAlarms.reschedule(getApplication())
            FakeGpsService.refresh(getApplication())
            rebuildToday()
        }
    }

    fun searchAddress(query: String, region: Region) {
        viewModelScope.launch {
            searching.value = true
            try {
                searchHits.value = container.nominatim.search(query, region)
            } finally {
                searching.value = false
            }
        }
    }

    fun reverse(lat: Double, lng: Double) {
        viewModelScope.launch {
            reverseLabel.value = container.nominatim.reverse(lat, lng)?.displayName
                ?: "%.5f, %.5f".format(lat, lng)
        }
    }

    fun parseCoords(raw: String): Pair<Double, Double>? = CoordParser.parse(raw)

    fun inCoverage(lat: Double, lng: Double) = CoverageBox.contains(lat, lng)

    fun setHideMock(packages: Set<String>) {
        viewModelScope.launch { container.prefs.setHideMockPackages(packages) }
    }
}
