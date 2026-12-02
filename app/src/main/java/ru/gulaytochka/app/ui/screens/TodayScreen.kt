package ru.gulaytochka.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.domain.ScheduleEvaluator
import ru.gulaytochka.app.ui.TodayUi
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.Mist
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
) {
    val active = ui.active != null
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "scale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fog)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(text = "Гуляй, точка!", style = MaterialTheme.typography.displayLarge)
            Text(
                text = "Где вас видят приложения",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .scale(scale)
                    .background(if (active) Signal else Mist, CircleShape),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = when {
                    ui.active != null -> "Сейчас: ${ui.active.label}"
                    ui.scheduleEnabled -> "Ждём активный слот"
                    else -> "Подмена выключена"
                },
                style = MaterialTheme.typography.headlineMedium,
            )
            val subtitle = when {
                ui.manualActive && ui.active != null ->
                    "Ручная точка — до сброса"
                ui.active?.untilMinutes != null -> {
                    val t = ScheduleEvaluator.formatMinutes(ui.active.untilMinutes)
                    if (ui.active.untilNextDay) "до $t (завтра)" else "до $t"
                }
                ui.upcoming != null ->
                    "Дальше: ${ScheduleEvaluator.formatMinutes(ui.upcoming.untilMinutes ?: 0)} · ${ui.upcoming.label}"
                ui.scheduleEnabled ->
                    "Нет ближайших слотов — откройте «Расписание»"
                else ->
                    "Адрес → слот → включить расписание"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (!statusMessage.isNullOrBlank()) {
                val blocking = statusMessage.contains("Нужно", ignoreCase = true) ||
                    statusMessage.contains("Не удалось") ||
                    statusMessage.contains("Без ") ||
                    statusMessage.contains("не запустится") ||
                    statusMessage.contains("не включено") ||
                    statusMessage.contains("Developer options") ||
                    statusMessage.contains("mock location", ignoreCase = true) ||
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
            if (ui.manualActive) {
                TextButton(onClick = onClearManual) { Text("Сбросить ручную точку") }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            if (!hasLocationPermission) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Ink),
                ) {
                    Text("Выдать геолокацию", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (ui.needsExactAlarms) {
                Button(
                    onClick = onRequestExactAlarms,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Ink),
                ) {
                    Text("Разрешить точные будильники", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
            }
            if (ui.needsBatteryOpt) {
                Button(
                    onClick = onRequestBatteryOpt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Исключить из оптимизации батареи", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = { onToggleSchedule(!ui.scheduleEnabled) },
                enabled = hasLocationPermission || ui.scheduleEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (ui.scheduleEnabled) River else Ink,
                ),
            ) {
                Text(
                    text = if (ui.scheduleEnabled) "Расписание включено" else "Включить расписание",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = "Мягкий режим: параметры разработчика → " +
                        "приложение для фиктивных местоположений → Гуляй, точка!\n" +
                        "Если приложение режет mock — вкладка «Настройки», раздел «Жёсткая подмена».",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
