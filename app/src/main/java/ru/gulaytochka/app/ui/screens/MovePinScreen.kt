package ru.gulaytochka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.ui.components.OsmMap
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.Mist
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface
import ru.gulaytochka.app.util.Formatters

@Composable
fun MovePinScreen(
    label: String,
    lat: Double,
    lng: Double,
    onNudge: (metersNorth: Double, metersEast: Double) -> Unit,
    onTapMove: (lat: Double, lng: Double) -> Unit,
    onBack: () -> Unit,
) {
    var stepMeters by remember { mutableDoubleStateOf(20.0) }
    var hint by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fog)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            Column(Modifier.weight(1f)) {
                Text("Двигать точку", style = MaterialTheme.typography.headlineMedium)
                Text(
                    label.ifBlank { "Активная точка" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mist,
                )
            }
        }
        Text(
            "Тап по карте - поставить сюда. Стрелки - сдвинуть на выбранный шаг.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        OsmMap(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Surface, RoundedCornerShape(16.dp)),
            centerLat = lat,
            centerLng = lng,
            pinLat = lat,
            pinLng = lng,
            zoom = 16.0,
            onMapClick = { la, ln ->
                onTapMove(la, ln)
                hint = "Поставили на тап"
            },
        )
        Spacer(Modifier.height(8.dp))
        Text(Formatters.coords(lat, lng), style = MaterialTheme.typography.bodyMedium, color = Mist)
        hint?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = River)
        }
        Spacer(Modifier.height(8.dp))
        Text("Шаг сдвига", style = MaterialTheme.typography.titleMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        ) {
            listOf(5.0 to "5 м", 20.0 to "20 м", 100.0 to "100 м").forEach { (m, title) ->
                FilterChip(
                    selected = stepMeters == m,
                    onClick = { stepMeters = m },
                    label = { Text(title) },
                )
            }
        }
        // D-pad
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(18.dp))
                .padding(12.dp),
        ) {
            NudgeButton(Icons.Default.KeyboardArrowUp, "Север") {
                onNudge(stepMeters, 0.0)
                hint = "Сдвиг на север · ${stepMeters.toInt()} м"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                NudgeButton(Icons.Default.KeyboardArrowLeft, "Запад") {
                    onNudge(0.0, -stepMeters)
                    hint = "Сдвиг на запад · ${stepMeters.toInt()} м"
                }
                Spacer(Modifier.width(48.dp))
                Box(
                    Modifier
                        .size(12.dp)
                        .background(SignalDot, CircleShape),
                )
                Spacer(Modifier.width(48.dp))
                NudgeButton(Icons.Default.KeyboardArrowRight, "Восток") {
                    onNudge(0.0, stepMeters)
                    hint = "Сдвиг на восток · ${stepMeters.toInt()} м"
                }
            }
            NudgeButton(Icons.Default.KeyboardArrowDown, "Юг") {
                onNudge(-stepMeters, 0.0)
                hint = "Сдвиг на юг · ${stepMeters.toInt()} м"
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
        ) {
            Text("Готово", color = Color.White)
        }
    }
}

private val SignalDot = Color(0xFFE8A317)

@Composable
private fun NudgeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(56.dp)
            .background(Ink.copy(alpha = 0.08f), CircleShape),
    ) {
        Icon(icon, contentDescription = label, tint = Ink)
    }
}
