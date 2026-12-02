package ru.gulaytochka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale
import ru.gulaytochka.app.data.PlaceEntity
import ru.gulaytochka.app.data.ScheduleSlotEntity
import ru.gulaytochka.app.domain.ScheduleEvaluator
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.Mist
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface

private val dayLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private const val DAY_MASK_ALL = 0b1111111

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    slots: List<ScheduleSlotEntity>,
    places: List<PlaceEntity>,
    onSave: (ScheduleSlotEntity) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var editingId by remember { mutableLongStateOf(0L) }
    var placeId by remember { mutableLongStateOf(0L) }
    var daysMask by remember { mutableIntStateOf(DAY_MASK_ALL) }
    var startH by remember { mutableIntStateOf(0) }
    var startM by remember { mutableIntStateOf(0) }
    var endH by remember { mutableIntStateOf(23) }
    var endM by remember { mutableIntStateOf(59) }
    var enabled by remember { mutableStateOf(true) }
    var placeMenu by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    fun resetForm(defaultPlaceId: Long) {
        editingId = 0L
        placeId = defaultPlaceId
        daysMask = DAY_MASK_ALL
        startH = 0
        startM = 0
        endH = 23
        endM = 59
        enabled = true
        formError = null
    }

    fun loadSlot(slot: ScheduleSlotEntity) {
        editingId = slot.id
        placeId = slot.placeId
        daysMask = slot.daysMask
        startH = slot.startMinutes / 60
        startM = slot.startMinutes % 60
        endH = slot.endMinutes / 60
        endM = slot.endMinutes % 60
        enabled = slot.enabled
        formError = null
    }

    LaunchedEffect(slots) {
        if (editingId != 0L && slots.none { it.id == editingId }) {
            resetForm(places.firstOrNull()?.id ?: 0L)
            formError = "Слот удалён - форма сброшена"
        }
    }

    LaunchedEffect(places) {
        if (places.isEmpty()) {
            placeId = 0L
            if (editingId != 0L) {
                resetForm(0L)
                formError = "Адрес удалён - форма сброшена"
            }
            return@LaunchedEffect
        }
        if (placeId != 0L && places.none { it.id == placeId }) {
            placeId = 0L
            formError = "Выберите адрес - предыдущий удалён"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fog)
            .imePadding()
            .padding(top = 20.dp),
    ) {
        Text(
            "Расписание",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            "Нажмите слот, чтобы изменить. При пересечении действует тот, что начинается позже.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )

        // Form stays pinned above the list
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(Surface, RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
            if (places.isEmpty()) {
                Text("Сначала добавьте адрес на вкладке «Адреса»", color = Mist)
            } else {
                Text(
                    if (editingId == 0L) "Новый слот" else "Редактирование слота",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Box {
                    val selected = places.find { it.id == placeId }
                    Text(
                        "Адрес: ${selected?.name ?: "-"}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Fog, RoundedCornerShape(12.dp))
                            .clickable { placeMenu = true }
                            .padding(14.dp),
                    )
                    DropdownMenu(
                        expanded = placeMenu,
                        onDismissRequest = { placeMenu = false },
                    ) {
                        places.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                onClick = {
                                    placeId = p.id
                                    placeMenu = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLabels.forEachIndexed { index, label ->
                        val on = (daysMask shr index) and 1 == 1
                        FilterChip(
                            selected = on,
                            onClick = {
                                daysMask = if (on) {
                                    (daysMask and (1 shl index).inv()) and DAY_MASK_ALL
                                } else {
                                    (daysMask or (1 shl index)) and DAY_MASK_ALL
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeField("С", startH, startM, { startH = it }, { startM = it }, Modifier.weight(1f))
                    TimeField("До", endH, endM, { endH = it }, { endM = it }, Modifier.weight(1f))
                }
                formError?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val start = startH * 60 + startM
                        val end = endH * 60 + endM
                        when {
                            placeId == 0L -> formError = "Выберите адрес"
                            daysMask == 0 -> formError = "Выберите хотя бы один день"
                            start == end -> formError = "Время «с» и «до» не должны совпадать"
                            else -> {
                                formError = null
                                onSave(
                                    ScheduleSlotEntity(
                                        id = editingId,
                                        placeId = placeId,
                                        daysMask = daysMask,
                                        startMinutes = start,
                                        endMinutes = end,
                                        enabled = enabled,
                                    ),
                                )
                                resetForm(placeId)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = River),
                ) {
                    Text(if (editingId == 0L) "Добавить слот" else "Сохранить слот")
                }
                if (editingId != 0L) {
                    TextButton(
                        onClick = { resetForm(places.firstOrNull()?.id ?: 0L) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Отмена редактирования") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (slots.isEmpty()) {
            Text(
                "Слотов пока нет - заполните форму выше.",
                style = MaterialTheme.typography.bodyMedium,
                color = Mist,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(slots, key = { it.id }) { slot ->
                val place = places.find { it.id == slot.placeId }
                val selected = slot.id == editingId
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            if (selected) River.copy(alpha = 0.12f) else Surface,
                            RoundedCornerShape(16.dp),
                        )
                        .clickable { loadSlot(slot) }
                        .padding(14.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${ScheduleEvaluator.formatMinutes(slot.startMinutes)} - ${ScheduleEvaluator.formatMinutes(slot.endMinutes)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (slot.enabled) Ink else Ink.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = slot.enabled,
                            onCheckedChange = { on ->
                                if (on && slot.daysMask == 0) {
                                    loadSlot(slot)
                                    formError = "Выберите дни - без них слот не включить"
                                } else {
                                    if (slot.id == editingId) enabled = on
                                    onSave(slot.copy(enabled = on))
                                }
                            },
                        )
                    }
                    Text(
                        place?.name ?: "Адрес #${slot.placeId}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (place == null) {
                        Text(
                            "Адрес не найден - слот не участвует в подмене, удалите или исправьте",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(
                        dayLabels.filterIndexed { i, _ -> (slot.daysMask shr i) and 1 == 1 }
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!slot.enabled) {
                        Text(
                            "Выключен - не участвует в подмене",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Mist,
                        )
                    }
                    TextButton(onClick = { pendingDeleteId = slot.id }) { Text("Удалить") }
                }
            }
        }
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Удалить слот?") },
            text = { Text("Слот исчезнет из расписания. Адреса не удалятся.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editingId == id) {
                            resetForm(places.firstOrNull()?.id ?: 0L)
                        }
                        onDelete(id)
                        pendingDeleteId = null
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun TimeField(
    label: String,
    hour: Int,
    minute: Int,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hourText by remember(hour) { mutableStateOf(String.format(Locale.US, "%02d", hour)) }
    var minuteText by remember(minute) { mutableStateOf(String.format(Locale.US, "%02d", minute)) }

    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = hourText,
                onValueChange = { v ->
                    val digits = v.filter { it.isDigit() }.take(2)
                    hourText = digits
                    onHour(digits.toIntOrNull()?.coerceIn(0, 23) ?: 0)
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("ч") },
            )
            OutlinedTextField(
                value = minuteText,
                onValueChange = { v ->
                    val digits = v.filter { it.isDigit() }.take(2)
                    minuteText = digits
                    onMinute(digits.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("м") },
            )
        }
    }
}
