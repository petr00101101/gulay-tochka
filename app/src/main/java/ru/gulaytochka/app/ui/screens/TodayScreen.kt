package ru.gulaytochka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.data.PlaceEntity
import ru.gulaytochka.app.domain.ScheduleEvaluator
import ru.gulaytochka.app.ui.TodayUi
import ru.gulaytochka.app.ui.components.OsmMap
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.Mist
import ru.gulaytochka.app.ui.theme.Park
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Signal
import ru.gulaytochka.app.ui.theme.Surface

@Composable
fun TodayScreen(
    ui: TodayUi,
    statusMessage: String?,
    hasLocationPermission: Boolean,
    onToggleSchedule: (Boolean) -> Unit,
    onClearManual: () -> Unit,
    onRequestPermission: () -> Unit,
    onRequestExactAlarms: () -> Unit = {},
    onRequestBatteryOpt: () -> Unit = {},
    onOpenDeveloperOptions: () -> Unit = {},
    onPinNow: (PlaceEntity) -> Unit = {},
    onPickOnMap: () -> Unit = {},
    onOpenMovePin: () -> Unit = {},
) {
    val active = ui.active != null
    // Hard gates only - mock AppOps is soft (OEM often lies)
    val hardSetup = !hasLocationPermission || ui.needsNotifications
    val showSetupCard = hardSetup || ui.needsMockApp
    var showPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fog)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(text = "Гуляй, точка!", style = MaterialTheme.typography.displayLarge)
        Text(
            text = when {
                active && ui.serviceBlocked -> "Точка задана, сервис не работает"
                active -> "Подмена включена"
                else -> "Где вас видят другие приложения"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Mist,
            modifier = Modifier.padding(top = 4.dp),
        )

        Spacer(Modifier.height(20.dp))

        // Big status card
        Column(
            Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(if (active) 22.dp else 14.dp)
                    .background(if (active) Signal else Mist, CircleShape),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = when {
                    ui.active != null -> ui.active.label
                    ui.scheduleEnabled -> "Ждём слот расписания"
                    else -> "Выключено"
                },
                style = MaterialTheme.typography.headlineMedium,
            )
            val subtitle = when {
                ui.manualActive && ui.active != null && ui.scheduleEnabled ->
                    "Сейчас ручная точка. Расписание на паузе."
                ui.manualActive && ui.active != null ->
                    "Ручная точка"
                ui.active?.untilMinutes != null -> {
                    val t = ScheduleEvaluator.formatMinutes(ui.active.untilMinutes)
                    if (ui.active.untilNextDay) "По расписанию до $t (завтра)" else "По расписанию до $t"
                }
                ui.upcoming != null ->
                    "Дальше: ${ScheduleEvaluator.formatMinutes(ui.upcoming.untilMinutes ?: 0)} · ${ui.upcoming.label}"
                ui.scheduleEnabled ->
                    "Нет активного слота - проверьте «Расписание»"
                    else ->
                    "Точка не активна"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Mist,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (!statusMessage.isNullOrBlank()) {
                val blocking = statusMessage.contains("Нужно", ignoreCase = true) ||
                    statusMessage.contains("Не удалось") ||
                    statusMessage.contains("Без ") ||
                    statusMessage.contains("не запустится") ||
                    statusMessage.contains("не включено") ||
                    statusMessage.contains("параметры разработчика", ignoreCase = true) ||
                    statusMessage.contains("точные будильники", ignoreCase = true) ||
                    statusMessage.contains("оптимизации батареи", ignoreCase = true) ||
                    statusMessage.contains("уведомлений", ignoreCase = true)
                Text(
                    text = statusMessage,
                    color = if (blocking) MaterialTheme.colorScheme.error else Ink,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        // Setup first - one orange button at a time
        if (showSetupCard) {
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Text("Настройка", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                SetupLine(done = hasLocationPermission, text = "Геолокация")
                SetupLine(done = !ui.needsNotifications, text = "Уведомления")
                SetupLine(done = !ui.needsMockApp, text = "Приложение для фиктивных местоположений")
                Spacer(Modifier.height(12.dp))
                when {
                    !hasLocationPermission || ui.needsNotifications -> {
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Ink),
                        ) {
                            Text(
                                if (!hasLocationPermission) "1. Выдать геолокацию" else "1. Выдать уведомления",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    ui.needsMockApp -> {
                        Button(
                            onClick = onOpenDeveloperOptions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Ink),
                        ) {
                            Text("2. Выбрать «Гуляй, точка!»", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Откроется меню разработчика → «Приложение для фиктивных местоположений» → Гуляй, точка!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Mist,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Primary action
        if (active) {
            ui.active?.let { target ->
                OsmMap(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(Surface, RoundedCornerShape(16.dp)),
                    centerLat = target.lat,
                    centerLng = target.lng,
                    pinLat = target.lat,
                    pinLng = target.lng,
                    zoom = 15.0,
                    onMapClick = { _, _ -> onOpenMovePin() },
                )
                Spacer(Modifier.height(10.dp))
            }
            Button(
                onClick = onOpenMovePin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = River),
            ) {
                Text("Двигать по карте", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (ui.places.isEmpty()) onPickOnMap() else showPicker = true
                },
                enabled = !hardSetup,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink),
            ) {
                Text("Сменить адрес", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            if (ui.manualActive) {
                TextButton(onClick = onClearManual, modifier = Modifier.fillMaxWidth()) {
                    Text(if (ui.scheduleEnabled) "Выключить ручную точку" else "Выключить подмену")
                }
            }
        } else {
            Button(
                onClick = {
                    if (ui.places.isEmpty()) onPickOnMap() else showPicker = true
                },
                enabled = !hardSetup,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink),
            ) {
                Text(
                    if (ui.places.isEmpty()) "Включить: выбрать на карте" else "Включить точку",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
        }

        if (ui.needsBatteryOpt && active) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRequestBatteryOpt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Не глушить батареей (Xiaomi)", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (ui.needsExactAlarms) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRequestExactAlarms,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Точные будильники для расписания", style = MaterialTheme.typography.titleMedium)
            }
        }

        Spacer(Modifier.height(20.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
            Text("Расписание", style = MaterialTheme.typography.titleLarge)
            Text(
                "Смена адресов по дням и времени",
                style = MaterialTheme.typography.bodyMedium,
                color = Mist,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            OutlinedButton(
                onClick = { onToggleSchedule(!ui.scheduleEnabled) },
                enabled = hasLocationPermission || ui.scheduleEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = if (ui.scheduleEnabled) "Расписание включено" else "Включить расписание",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (ui.scheduleEnabled) Park else Ink,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Куда включить точку?") },
            text = {
                Column {
                    Text(
                        "Выберите адрес или откройте карту. Подмена включится сразу.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(ui.places, key = { it.id }) { place ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Surface, RoundedCornerShape(12.dp))
                                    .clickable {
                                        showPicker = false
                                        onPinNow(place)
                                    }
                                    .padding(12.dp),
                            ) {
                                Text(place.name, style = MaterialTheme.typography.titleMedium)
                                Text(place.address, style = MaterialTheme.typography.bodyMedium, color = Mist)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPicker = false
                        onPickOnMap()
                    },
                ) { Text("Открыть карту") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun SetupLine(done: Boolean, text: String) {
    Row(
        Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(10.dp)
                .background(if (done) Park else Mist, CircleShape),
        )
        Text(
            text = if (done) "Готово · $text" else text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (done) Park else Ink,
        )
    }
}
