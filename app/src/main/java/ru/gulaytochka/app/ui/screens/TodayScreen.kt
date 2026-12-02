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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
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
    onToggleSchedule: (Boolean) -> Unit,
    onClearManual: () -> Unit,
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
            Text(
                text = "Гуляй, точка!",
                style = androidx.compose.material3.MaterialTheme.typography.displayLarge,
            )
            Text(
                text = "где вы для приложений",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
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
                    else -> "Подмена выключена"
                },
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            )
            val until = ui.active?.untilMinutes?.let { "до ${ScheduleEvaluator.formatMinutes(it)}" }
            Text(
                text = until
                    ?: ui.upcoming?.let { "следующий: ${ScheduleEvaluator.formatMinutes(it.untilMinutes ?: 0)} · ${it.label}" }
                    ?: "Добавьте адрес и слот в расписании",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (ui.manualActive) {
                TextButton(onClick = onClearManual) {
                    Text("Сбросить ручную точку")
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onToggleSchedule(!ui.scheduleEnabled) },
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
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    color = androidx.compose.ui.graphics.Color.White,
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
                    text = "Работает для Instagram, Telegram, WhatsApp, MAX, рабочих приложений и карт — они читают GPS телефона.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
