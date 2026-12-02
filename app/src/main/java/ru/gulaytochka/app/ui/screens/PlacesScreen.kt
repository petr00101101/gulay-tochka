package ru.gulaytochka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Mist
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface

@Composable
fun PlacesScreen(
    places: List<PlaceEntity>,
    onAdd: () -> Unit,
    onEdit: (PlaceEntity) -> Unit,
    onDelete: (PlaceEntity) -> Unit,
    onPinNow: (PlaceEntity) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<PlaceEntity?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fog)
            .padding(top = 20.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Адреса", style = MaterialTheme.typography.headlineMedium)
            if (places.isNotEmpty()) {
                FloatingActionButton(onClick = onAdd, containerColor = River) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить", tint = Color.White)
                }
            }
        }

        if (places.isEmpty()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Пока нет адресов",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Добавьте точку через поиск, карту или координаты — потом привяжите слот в расписании.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mist,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onAdd,
                    colors = ButtonDefaults.buttonColors(containerColor = River),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Добавить адрес")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(places, key = { it.id }) { place ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Surface, RoundedCornerShape(18.dp))
                            .clickable { onEdit(place) }
                            .padding(16.dp),
                    ) {
                        Text(place.name, style = MaterialTheme.typography.titleMedium)
                        Text(place.address, style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onPinNow(place) }) {
                                Icon(Icons.Default.MyLocation, contentDescription = "Поставить точку сейчас")
                                Text("  Сейчас здесь", modifier = Modifier.padding(start = 4.dp))
                            }
                            IconButton(onClick = { onEdit(place) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Изменить")
                            }
                            IconButton(onClick = { pendingDelete = place }) {
                                Icon(Icons.Default.Delete, contentDescription = "Удалить")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { place ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить адрес?") },
            text = {
                Text("«${place.name}» и связанные слоты расписания будут удалены.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(place)
                        pendingDelete = null
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            },
        )
    }
}
