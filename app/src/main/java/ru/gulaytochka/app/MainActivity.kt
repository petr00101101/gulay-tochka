package ru.gulaytochka.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import ru.gulaytochka.app.ui.AppViewModel
import ru.gulaytochka.app.ui.screens.MoreScreen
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

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GulayTheme {
                val today by vm.today.collectAsState()
                val places by vm.places.collectAsState()
                val slots by vm.slots.collectAsState()
                val hidePkgs by vm.hideMockPackages.collectAsState()
                val hits by vm.searchHits.collectAsState()
                val searching by vm.searching.collectAsState()
                val reverse by vm.reverseLabel.collectAsState()

                var tab by remember { mutableStateOf(0) }
                var editingPlace by remember { mutableStateOf(false) }

                if (editingPlace) {
                    PlaceEditorScreen(
                        hits = hits,
                        searching = searching,
                        reverseLabel = reverse,
                        onSearch = vm::searchAddress,
                        onReverse = vm::reverse,
                        onSave = { name, address, lat, lng, regionKey ->
                            vm.savePlace(name, address, lat, lng, regionKey)
                            editingPlace = false
                        },
                        onBack = { editingPlace = false },
                        parseCoords = vm::parseCoords,
                        inCoverage = vm::inCoverage,
                    )
                } else {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = tab == 0,
                                    onClick = { tab = 0 },
                                    icon = { Icon(Icons.Default.Today, null) },
                                    label = { Text("Сегодня") },
                                )
                                NavigationBarItem(
                                    selected = tab == 1,
                                    onClick = { tab = 1 },
                                    icon = { Icon(Icons.Default.Place, null) },
                                    label = { Text("Адреса") },
                                )
                                NavigationBarItem(
                                    selected = tab == 2,
                                    onClick = { tab = 2 },
                                    icon = { Icon(Icons.Default.CalendarMonth, null) },
                                    label = { Text("Расписание") },
                                )
                                NavigationBarItem(
                                    selected = tab == 3,
                                    onClick = { tab = 3 },
                                    icon = { Icon(Icons.Default.MoreHoriz, null) },
                                    label = { Text("Ещё") },
                                )
                            }
                        },
                    ) { padding ->
                        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
                            when (tab) {
                                0 -> TodayScreen(
                                    ui = today,
                                    onToggleSchedule = vm::setScheduleEnabled,
                                    onClearManual = vm::clearManual,
                                )
                                1 -> PlacesScreen(
                                    places = places,
                                    onAdd = { editingPlace = true },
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
                                    selectedPackages = hidePkgs,
                                    onPackagesChange = vm::setHideMock,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
