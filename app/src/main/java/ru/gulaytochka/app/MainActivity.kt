package ru.gulaytochka.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import ru.gulaytochka.app.data.PlaceEntity
import ru.gulaytochka.app.geo.GeoIntentParser
import ru.gulaytochka.app.mock.FakeGpsService
import ru.gulaytochka.app.ui.AppViewModel
import ru.gulaytochka.app.ui.screens.MoreScreen
import ru.gulaytochka.app.ui.screens.MovePinScreen
import ru.gulaytochka.app.ui.screens.PlaceEditorScreen
import ru.gulaytochka.app.ui.screens.PlacesScreen
import ru.gulaytochka.app.ui.screens.ScheduleScreen
import ru.gulaytochka.app.ui.screens.TodayScreen
import ru.gulaytochka.app.ui.theme.GulayTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AppViewModel(application) as T
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val hasLoc = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            FakeGpsService.hasLocationPermission(this)
        val hasNotif = if (Build.VERSION.SDK_INT >= 33) {
            result[Manifest.permission.POST_NOTIFICATIONS] == true ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        locationGranted.value = FakeGpsService.hasLocationPermission(this)
        vm.onPermissionsResult(hasLoc, hasNotif)
    }

    private val locationGranted = mutableStateOf(false)
    private val pendingGeo = mutableStateOf<Pair<Double, Double>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locationGranted.value = FakeGpsService.hasLocationPermission(this)
        pendingGeo.value = GeoIntentParser.parse(intent)

        setContent {
            GulayTheme {
                val today by vm.today.collectAsState()
                val places by vm.places.collectAsState()
                val slots by vm.slots.collectAsState()
                val hits by vm.searchHits.collectAsState()
                val searching by vm.searching.collectAsState()
                val reverse by vm.reverseLabel.collectAsState()
                val editorHint by vm.editorHint.collectAsState()
                val status by vm.statusMessage.collectAsState()
                val hasLoc by locationGranted
                val geo by pendingGeo

                var tab by rememberSaveable { mutableStateOf(0) }
                var editingPlace by rememberSaveable { mutableStateOf(false) }
                var movingPin by rememberSaveable { mutableStateOf(false) }
                var editingEntityId by rememberSaveable { mutableLongStateOf(0L) }
                val editingEntity = remember(editingEntityId, places) {
                    places.find { it.id == editingEntityId }
                }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    if (!FakeGpsService.hasLocationPermission(this@MainActivity)) {
                        requestNeededPermissions()
                    }
                }

                LaunchedEffect(Unit) {
                    vm.toast.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                LaunchedEffect(geo) {
                    if (geo != null) {
                        vm.clearEditorState()
                        editingEntityId = 0L
                        editingPlace = true
                        tab = 1
                    }
                }

                BackHandler(enabled = editingPlace) {
                    vm.clearEditorState()
                    pendingGeo.value = null
                    editingEntityId = 0L
                    editingPlace = false
                }
                BackHandler(enabled = movingPin) {
                    movingPin = false
                }
                LaunchedEffect(today.active, movingPin) {
                    if (movingPin && today.active == null) movingPin = false
                }

                // One Scaffold so snackbars work in place editor too
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!editingPlace && !movingPin) {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = tab == 0,
                                    onClick = { tab = 0 },
                                    icon = { Icon(Icons.Default.Today, contentDescription = "Сегодня") },
                                    label = { Text("Сегодня") },
                                )
                                NavigationBarItem(
                                    selected = tab == 1,
                                    onClick = { tab = 1 },
                                    icon = { Icon(Icons.Default.Place, contentDescription = "Адреса") },
                                    label = { Text("Адреса") },
                                )
                                NavigationBarItem(
                                    selected = tab == 2,
                                    onClick = { tab = 2 },
                                    icon = {
                                        Icon(
                                            Icons.Default.CalendarMonth,
                                            contentDescription = "Расписание",
                                        )
                                    },
                                    label = { Text("Расписание") },
                                )
                                NavigationBarItem(
                                    selected = tab == 3,
                                    onClick = { tab = 3 },
                                    icon = {
                                        Icon(
                                            Icons.Default.MoreHoriz,
                                            contentDescription = "Настройки",
                                        )
                                    },
                                    label = { Text("Настройки") },
                                )
                            }
                        }
                    },
                ) { padding ->
                    Box(Modifier.padding(padding)) {
                        if (movingPin && today.active != null) {
                            val target = today.active!!
                            MovePinScreen(
                                label = target.label,
                                lat = target.lat,
                                lng = target.lng,
                                onNudge = vm::nudgeActivePin,
                                onTapMove = vm::moveActivePin,
                                onBack = { movingPin = false },
                            )
                        } else if (editingPlace) {
                            val entity = editingEntity
                            PlaceEditorScreen(
                                hits = hits,
                                searching = searching,
                                reverseLabel = reverse,
                                editorHint = editorHint,
                                placeId = entity?.id ?: 0L,
                                initialName = entity?.name,
                                initialAddress = entity?.address,
                                initialLat = entity?.lat ?: geo?.first,
                                initialLng = entity?.lng ?: geo?.second,
                                onSearch = vm::searchAddress,
                                onReverse = vm::reverse,
                                onSave = { name, address, lat, lng, regionKey, pinNow, onFinished ->
                                    vm.savePlace(
                                        name,
                                        address,
                                        lat,
                                        lng,
                                        regionKey,
                                        id = entity?.id ?: 0L,
                                        pinNow = pinNow,
                                    ) { ok ->
                                        onFinished(ok)
                                        if (ok) {
                                            pendingGeo.value = null
                                            editingEntityId = 0L
                                            editingPlace = false
                                            if (pinNow) tab = 0
                                        }
                                    }
                                },
                                onBack = {
                                    vm.clearEditorState()
                                    pendingGeo.value = null
                                    editingEntityId = 0L
                                    editingPlace = false
                                },
                                parseCoords = vm::parseCoords,
                            )
                        } else {
                            when (tab) {
                                0 -> TodayScreen(
                                    ui = today,
                                    statusMessage = status,
                                    hasLocationPermission = hasLoc,
                                    onToggleSchedule = vm::setScheduleEnabled,
                                    onClearManual = vm::clearManual,
                                    onRequestPermission = ::requestNeededPermissions,
                                    onRequestExactAlarms = {
                                        ru.gulaytochka.app.util.SetupIntents.openExactAlarmSettings(
                                            this@MainActivity,
                                        )
                                    },
                                    onRequestBatteryOpt = {
                                        ru.gulaytochka.app.util.SetupIntents.requestIgnoreBatteryOptimizations(
                                            this@MainActivity,
                                        )
                                    },
                                    onOpenDeveloperOptions = {
                                        ru.gulaytochka.app.util.SetupIntents.openDeveloperOptions(
                                            this@MainActivity,
                                        )
                                    },
                                    onPinNow = { place ->
                                        movingPin = false
                                        vm.pinPlaceNow(place)
                                    },
                                    onPickOnMap = {
                                        movingPin = false
                                        pendingGeo.value = null
                                        editingEntityId = 0L
                                        editingPlace = true
                                        tab = 1
                                    },
                                    onOpenMovePin = {
                                        if (today.active != null) movingPin = true
                                    },
                                )
                                1 -> PlacesScreen(
                                    places = places,
                                    onAdd = {
                                        pendingGeo.value = null
                                        editingEntityId = 0L
                                        editingPlace = true
                                    },
                                    onEdit = { place ->
                                        pendingGeo.value = null
                                        editingEntityId = place.id
                                        editingPlace = true
                                    },
                                    onDelete = vm::deletePlace,
                                    onPinNow = vm::pinPlaceNow,
                                )
                                2 -> ScheduleScreen(
                                    slots = slots,
                                    places = places,
                                    onSave = vm::saveSlot,
                                    onDelete = vm::deleteSlot,
                                )
                                else -> MoreScreen(
                                    onPermissionsChanged = { result ->
                                        locationGranted.value =
                                            FakeGpsService.hasLocationPermission(this@MainActivity)
                                        val grantedLoc = locationGranted.value
                                        val hasNotif = if (Build.VERSION.SDK_INT >= 33) {
                                            result[Manifest.permission.POST_NOTIFICATIONS] == true ||
                                                ContextCompat.checkSelfPermission(
                                                    this@MainActivity,
                                                    Manifest.permission.POST_NOTIFICATIONS,
                                                ) == PackageManager.PERMISSION_GRANTED
                                        } else {
                                            true
                                        }
                                        vm.onPermissionsResult(grantedLoc, hasNotif)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingGeo.value = GeoIntentParser.parse(intent)
    }

    override fun onResume() {
        super.onResume()
        locationGranted.value = FakeGpsService.hasLocationPermission(this)
        vm.onActivityResumed()
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        if (Build.VERSION.SDK_INT >= 33) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            locationGranted.value = true
        }
    }
}
