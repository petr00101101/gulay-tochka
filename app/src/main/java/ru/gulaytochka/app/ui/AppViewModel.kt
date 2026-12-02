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
import ru.gulaytochka.app.util.Formatters
import ru.gulaytochka.app.util.MockStatus
import ru.gulaytochka.app.util.isOnline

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
    val editorHint = MutableStateFlow<String?>(null)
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
                delay(15_000)
                rebuildToday()
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch { rebuildToday() }
    }

    /** Resume: refresh UI and re-arm mock only if schedule/manual is active. */
    fun onAppResumed() {
        viewModelScope.launch {
            rebuildToday()
            val snap = container.prefs.snapshot()
            if (snap.scheduleEnabled || snap.manualActive) {
                FakeGpsService.refresh(getApplication())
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
            upcoming = if (prefs.scheduleEnabled) {
                ScheduleEvaluator.nextUpcoming(withPlaces)
            } else {
                null
            },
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
            if (enabled) {
                container.prefs.clearManualPin()
                container.prefs.setScheduleEnabled(true)
                ScheduleAlarms.reschedule(app)
                val started = FakeGpsService.start(app)
                if (!started) {
                    container.prefs.setScheduleEnabled(false)
                    ScheduleAlarms.cancel(app)
                    statusMessage.value = "Не удалось запустить сервис подмены — расписание не включено"
                    rebuildToday()
                    return@launch
                }
                val active = ScheduleEvaluator.pickActive(container.schedules.enabledWithPlaces())
                val exactHint = MockStatus.exactAlarmHint(app)
                statusMessage.value = when {
                    active == null && exactHint != null ->
                        "Расписание включено — сейчас нет активного слота. $exactHint"
                    active == null -> "Расписание включено — сейчас нет активного слота"
                    exactHint != null -> "Активно: ${active.label}. $exactHint"
                    else -> "Активно: ${active.label}"
                }
            } else {
                container.prefs.setScheduleEnabled(false)
                ScheduleAlarms.cancel(app)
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
            // Manual pin overrides schedule in resolveTarget — keep scheduleEnabled + alarms
            val scheduleOn = container.prefs.snapshot().scheduleEnabled
            container.prefs.setManualPin(
                active = true,
                placeId = place.id,
                lat = place.lat,
                lng = place.lng,
                label = place.name.ifBlank { place.address },
            )
            val started = FakeGpsService.start(app)
            if (!started) {
                container.prefs.clearManualPin()
                statusMessage.value = "Не удалось запустить подмену"
                rebuildToday()
                return@launch
            }
            statusMessage.value = if (scheduleOn) {
                "Ручная точка: ${place.name} (расписание на паузе до сброса)"
            } else {
                "Ручная точка: ${place.name}"
            }
            rebuildToday()
        }
    }

    fun clearManual() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            container.prefs.clearManualPin()
            val snap = container.prefs.snapshot()
            if (!snap.scheduleEnabled) {
                FakeGpsService.stop(app)
                statusMessage.value = null
            } else {
                FakeGpsService.refresh(app)
                statusMessage.value = "Ручная точка сброшена — снова по расписанию"
            }
            rebuildToday()
        }
    }

    fun clearEditorState() {
        searchHits.value = emptyList()
        reverseLabel.value = null
        searching.value = false
        editorHint.value = null
    }

    fun savePlace(
        name: String,
        address: String,
        lat: Double,
        lng: Double,
        regionKey: String,
        id: Long = 0,
        onDone: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val placeId = container.places.save(
                PlaceEntity(
                    id = id,
                    name = name.ifBlank { address.take(40) },
                    address = address,
                    lat = lat,
                    lng = lng,
                    regionKey = regionKey,
                ),
            )
            if (placeId < 0L) {
                statusMessage.value = "Не удалось сохранить адрес на диск"
                onDone(false)
                return@launch
            }
            // Keep manual pin coords in sync if this place is currently pinned
            val snap = container.prefs.snapshot()
            if (snap.manualActive && snap.manualPlaceId == placeId) {
                container.prefs.setManualPin(
                    active = true,
                    placeId = placeId,
                    lat = lat,
                    lng = lng,
                    label = name.ifBlank { address.take(40) },
                )
                FakeGpsService.refresh(getApplication())
            }
            clearEditorState()
            statusMessage.value = "Адрес сохранён"
            rebuildToday()
            onDone(true)
        }
    }

    fun deletePlace(place: PlaceEntity) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val snap = container.prefs.snapshot()
            if (snap.manualPlaceId == place.id ||
                (snap.manualActive && snap.manualLat == place.lat && snap.manualLng == place.lng)
            ) {
                container.prefs.clearManualPin()
            }
            val ok = container.places.delete(place)
            if (!ok) {
                statusMessage.value = "Не удалось удалить адрес"
                return@launch
            }
            ScheduleAlarms.reschedule(app)
            val after = container.prefs.snapshot()
            if (after.scheduleEnabled || after.manualActive) {
                FakeGpsService.refresh(app)
            } else {
                FakeGpsService.stop(app)
            }
            rebuildToday()
        }
    }

    fun saveSlot(slot: ScheduleSlotEntity) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val id = container.schedules.save(slot)
            if (id < 0L) {
                statusMessage.value = "Не удалось сохранить слот"
                return@launch
            }
            ScheduleAlarms.reschedule(app)
            maybeRefreshService(app)
            statusMessage.value = "Слот сохранён"
            rebuildToday()
        }
    }

    fun deleteSlot(id: Long) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val ok = container.schedules.delete(id)
            if (!ok) {
                statusMessage.value = "Не удалось удалить слот"
                return@launch
            }
            ScheduleAlarms.reschedule(app)
            maybeRefreshService(app)
            rebuildToday()
        }
    }

    private suspend fun maybeRefreshService(app: Application) {
        val snap = container.prefs.snapshot()
        if (snap.scheduleEnabled || snap.manualActive) {
            FakeGpsService.refresh(app)
        }
    }

    fun searchAddress(query: String, region: Region) {
        viewModelScope.launch {
            searching.value = true
            try {
                if (query.isBlank()) {
                    searchHits.value = emptyList()
                    return@launch
                }
                if (!getApplication<Application>().isOnline()) {
                    searchHits.value = emptyList()
                    editorHint.value = "Нет сети — поиск адреса недоступен"
                    return@launch
                }
                editorHint.value = null
                searchHits.value = container.nominatim.search(query, region)
            } finally {
                searching.value = false
            }
        }
    }

    fun reverse(lat: Double, lng: Double) {
        viewModelScope.launch {
            val fallback = Formatters.coords(lat, lng)
            if (!getApplication<Application>().isOnline()) {
                reverseLabel.value = fallback
                return@launch
            }
            reverseLabel.value = container.nominatim.reverse(lat, lng)?.displayName ?: fallback
        }
    }

    fun parseCoords(raw: String): Pair<Double, Double>? = CoordParser.parse(raw)

    fun inCoverage(lat: Double, lng: Double) = CoverageBox.contains(lat, lng)

    fun setHideMock(packages: Set<String>) {
        viewModelScope.launch { container.prefs.setHideMockPackages(packages) }
    }
}
