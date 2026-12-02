package ru.gulaytochka.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
import java.util.Calendar

data class TodayUi(
    val scheduleEnabled: Boolean = false,
    val manualActive: Boolean = false,
    val active: ActiveTarget? = null,
    val upcoming: ActiveTarget? = null,
    val places: List<PlaceEntity> = emptyList(),
    val slots: List<ScheduleSlotEntity> = emptyList(),
    val needsExactAlarms: Boolean = false,
    val needsBatteryOpt: Boolean = false,
    val needsNotifications: Boolean = false,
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

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    private var searchJob: Job? = null
    private var reverseJob: Job? = null
    private var searchSeq = 0
    private var reverseSeq = 0

    private fun toast(message: String) {
        _toast.tryEmit(message)
    }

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
        // Align to wall-clock minute so slot boundaries refresh the «Сегодня» UI quickly
        viewModelScope.launch {
            while (isActive) {
                val cal = Calendar.getInstance()
                val msToNextMinute =
                    ((60 - cal.get(Calendar.SECOND)) * 1000L - cal.get(Calendar.MILLISECOND))
                        .coerceIn(500L, 60_000L)
                delay(msToNextMinute)
                rebuildToday()
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch { rebuildToday() }
    }

    /**
     * Single entry from Activity.onResume: hints + alarms + FGS + one UI rebuild.
     * Prefer this over calling refreshSetupHints + onAppResumed separately.
     */
    fun onActivityResumed() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val snap = container.prefs.snapshot()
            when {
                snap.scheduleEnabled -> ScheduleAlarms.rescheduleNow(app)
                snap.manualActive -> ScheduleAlarms.ensureManualWatchdogNow(app)
                else -> ScheduleAlarms.cancelNow(app)
            }
            if (!FakeGpsService.hasLocationPermission(app)) {
                if (snap.scheduleEnabled || snap.manualActive) {
                    FakeGpsService.stop(app)
                }
            } else if (snap.scheduleEnabled || snap.manualActive) {
                FakeGpsService.refresh(app)
            }
            rebuildToday()
            applySetupHints(snap.scheduleEnabled)
        }
    }

    /** @deprecated use [onActivityResumed] */
    fun onAppResumed() = onActivityResumed()

    private suspend fun rebuildToday() {
        val app = getApplication<Application>()
        var prefs = container.prefs.snapshot()
        // Heal orphan pin flag without coords (corrupt / partial DataStore)
        if (prefs.manualActive && (prefs.manualLat == null || prefs.manualLng == null)) {
            container.prefs.clearManualPin()
            syncAlarmsAndService(app)
            prefs = container.prefs.snapshot()
        }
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
            // Hide "upcoming" while a manual pin is actively overriding the schedule
            upcoming = if (prefs.scheduleEnabled && !prefs.manualActive) {
                ScheduleEvaluator.nextUpcoming(withPlaces)
            } else {
                null
            },
            places = placeList,
            slots = fullSlots,
            needsExactAlarms = prefs.scheduleEnabled && !MockStatus.canExactAlarms(app),
            needsBatteryOpt = (prefs.scheduleEnabled || prefs.manualActive) &&
                MockStatus.needsBatteryOpt(app),
            needsNotifications = (prefs.scheduleEnabled || prefs.manualActive) &&
                !MockStatus.hasNotifications(app),
        )
    }

    fun refreshSetupHints() {
        viewModelScope.launch {
            val snap = container.prefs.snapshot()
            applySetupHints(snap.scheduleEnabled)
            rebuildToday()
        }
    }

    fun onPermissionsResult(hasLocation: Boolean, hasNotifications: Boolean) {
        locationGrantedHint(hasLocation, hasNotifications)
        // Same sync as resume — cold start often grants perms after first onResume skipped FGS
        if (hasLocation) {
            onActivityResumed()
        } else {
            refreshSetupHints()
        }
    }

    private fun locationGrantedHint(hasLocation: Boolean, hasNotifications: Boolean) {
        statusMessage.value = when {
            hasLocation && hasNotifications ->
                "Геолокация выдана. В параметрах разработчика выберите «Гуляй, точка!» для фиктивных местоположений."
            hasLocation ->
                "Геолокация есть — выдайте уведомления, иначе сервис подмены может не удержаться"
            else ->
                "Без геолокации подмена не запустится"
        }
    }

    private fun applySetupHints(scheduleEnabled: Boolean) {
        val app = getApplication<Application>()
        val blocker = MockStatus.readinessMessage(app)
        if (blocker != null) {
            statusMessage.value = blocker
            return
        }
        val soft = MockStatus.softSetupHints(app, scheduleEnabled)
        if (soft != null) {
            statusMessage.value = soft
            return
        }
        // Clear stale Dev Options / permission / exact / battery blockers after setup is fixed
        val current = statusMessage.value.orEmpty()
        val wasBlocking = current.contains("Нужно", ignoreCase = true) ||
            current.contains("параметры разработчика", ignoreCase = true) ||
            current.contains("mock location", ignoreCase = true) ||
            current.contains("не запустится", ignoreCase = true) ||
            current.contains("Без ") ||
            current.contains("точные будильники", ignoreCase = true) ||
            current.contains("оптимизации батареи", ignoreCase = true) ||
            current.contains("уведомлений", ignoreCase = true)
        if (wasBlocking) statusMessage.value = null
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
                // Keep manual pin if set — it overrides schedule in resolveTarget until cleared
                container.prefs.setScheduleEnabled(true)
                ScheduleAlarms.rescheduleNow(app)
                val started = FakeGpsService.start(app)
                if (!started) {
                    container.prefs.setScheduleEnabled(false)
                    val afterFail = container.prefs.snapshot()
                    if (afterFail.manualActive) {
                        ScheduleAlarms.ensureManualWatchdogNow(app)
                    } else {
                        ScheduleAlarms.cancelNow(app)
                    }
                    statusMessage.value = "Не удалось запустить сервис подмены — расписание не включено"
                    rebuildToday()
                    return@launch
                }
                val snap = container.prefs.snapshot()
                val withPlaces = container.schedules.enabledWithPlaces()
                val scheduleActive = ScheduleEvaluator.pickActive(withPlaces)
                val soft = MockStatus.softSetupHints(app, scheduleEnabled = true)
                statusMessage.value = when {
                    snap.manualActive ->
                        "Расписание включено — сейчас ручная точка (сбросьте, чтобы идти по слотам)"
                    withPlaces.isEmpty() ->
                        "Расписание включено, но нет активных слотов — добавьте на вкладке «Расписание»"
                    scheduleActive == null && soft != null ->
                        "Расписание включено — сейчас нет активного слота. $soft"
                    scheduleActive == null -> "Расписание включено — сейчас нет активного слота"
                    soft != null -> "Активно: ${scheduleActive.label}. $soft"
                    else -> "Активно: ${scheduleActive.label}"
                }
            } else {
                container.prefs.setScheduleEnabled(false)
                val snap = container.prefs.snapshot()
                if (snap.manualActive) {
                    ScheduleAlarms.ensureManualWatchdogNow(app)
                } else {
                    ScheduleAlarms.cancelNow(app)
                    FakeGpsService.stop(app)
                }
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
            if (!scheduleOn) {
                ScheduleAlarms.ensureManualWatchdogNow(app)
            }
            val soft = MockStatus.mockAppHint(app)
            statusMessage.value = buildString {
                if (scheduleOn) {
                    append("Ручная точка: ${place.name} (расписание на паузе до сброса)")
                } else {
                    append("Ручная точка: ${place.name}")
                }
                if (soft != null) append(" · ").append(soft)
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
                ScheduleAlarms.cancelNow(app)
                FakeGpsService.stop(app)
                statusMessage.value = null
            } else {
                ScheduleAlarms.rescheduleNow(app)
                FakeGpsService.refresh(app)
                statusMessage.value = "Ручная точка сброшена — снова по расписанию"
            }
            rebuildToday()
        }
    }

    fun clearEditorState() {
        searchJob?.cancel()
        reverseJob?.cancel()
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
                toast("Не удалось сохранить адрес на диск")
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
            toast("Адрес сохранён")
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
                toast("Не удалось удалить адрес")
                return@launch
            }
            toast("Адрес удалён")
            syncAlarmsAndService(app)
            rebuildToday()
        }
    }

    fun saveSlot(slot: ScheduleSlotEntity) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            if (container.places.get(slot.placeId) == null) {
                toast("Адрес для слота не найден — выберите другой")
                return@launch
            }
            if (slot.daysMask == 0) {
                toast("Выберите хотя бы один день")
                return@launch
            }
            val id = container.schedules.save(slot)
            if (id < 0L) {
                toast("Не удалось сохранить слот")
                return@launch
            }
            syncAlarmsAndService(app)
            toast(if (slot.id == 0L) "Слот добавлен" else "Слот сохранён")
            rebuildToday()
        }
    }

    fun deleteSlot(id: Long) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val ok = container.schedules.delete(id)
            if (!ok) {
                toast("Не удалось удалить слот")
                return@launch
            }
            toast("Слот удалён")
            syncAlarmsAndService(app)
            rebuildToday()
        }
    }

    private suspend fun syncAlarmsAndService(app: Application) {
        val snap = container.prefs.snapshot()
        when {
            snap.scheduleEnabled -> ScheduleAlarms.rescheduleNow(app)
            snap.manualActive -> ScheduleAlarms.ensureManualWatchdogNow(app)
            else -> ScheduleAlarms.cancelNow(app)
        }
        if (snap.scheduleEnabled || snap.manualActive) {
            FakeGpsService.refresh(app)
        } else {
            FakeGpsService.stop(app)
        }
    }

    fun searchAddress(query: String, region: Region) {
        searchJob?.cancel()
        val seq = ++searchSeq
        searchJob = viewModelScope.launch {
            searching.value = true
            try {
                if (query.isBlank()) {
                    if (seq == searchSeq) searchHits.value = emptyList()
                    return@launch
                }
                if (!getApplication<Application>().isOnline()) {
                    if (seq == searchSeq) {
                        searchHits.value = emptyList()
                        editorHint.value = "Нет сети — поиск адреса недоступен"
                    }
                    return@launch
                }
                if (seq == searchSeq) editorHint.value = null
                val hits = container.nominatim.search(query, region)
                if (seq == searchSeq) searchHits.value = hits
            } finally {
                if (seq == searchSeq) searching.value = false
            }
        }
    }

    fun reverse(lat: Double, lng: Double) {
        reverseJob?.cancel()
        val seq = ++reverseSeq
        reverseJob = viewModelScope.launch {
            val fallback = Formatters.coords(lat, lng)
            if (!getApplication<Application>().isOnline()) {
                if (seq == reverseSeq) reverseLabel.value = fallback
                return@launch
            }
            val label = container.nominatim.reverse(lat, lng)?.displayName ?: fallback
            if (seq == reverseSeq) reverseLabel.value = label
        }
    }

    fun parseCoords(raw: String): Pair<Double, Double>? = CoordParser.parse(raw)

    fun inCoverage(lat: Double, lng: Double) = CoverageBox.contains(lat, lng)

    fun setHideMock(packages: Set<String>) {
        viewModelScope.launch { container.prefs.setHideMockPackages(packages) }
    }
}
