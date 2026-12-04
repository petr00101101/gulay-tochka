package ru.gulaytochka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.geo.GeoHit
import ru.gulaytochka.app.geo.MapDefaults
import ru.gulaytochka.app.ui.components.OsmMap
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.Mist
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface
import ru.gulaytochka.app.util.Formatters

@Composable
fun PlaceEditorScreen(
    hits: List<GeoHit>,
    searching: Boolean,
    reverseLabel: String?,
    editorHint: String? = null,
    placeId: Long = 0L,
    initialName: String? = null,
    initialAddress: String? = null,
    initialLat: Double? = null,
    initialLng: Double? = null,
    onSearch: (String) -> Unit,
    onReverse: (Double, Double) -> Unit,
    onSave: (
        name: String,
        address: String,
        lat: Double,
        lng: Double,
        regionKey: String,
        pinNow: Boolean,
        onFinished: (Boolean) -> Unit,
    ) -> Unit,
    onBack: () -> Unit,
    parseCoords: (String) -> Pair<Double, Double>?,
) {
    val editing = placeId != 0L
    var tab by remember { mutableIntStateOf(1) }
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var coordsRaw by remember { mutableStateOf("") }
    var lat by remember {
        mutableDoubleStateOf(initialLat ?: MapDefaults.CENTER_LAT)
    }
    var lng by remember {
        mutableDoubleStateOf(initialLng ?: MapDefaults.CENTER_LNG)
    }
    var mapCenterLat by remember {
        mutableDoubleStateOf(initialLat ?: MapDefaults.CENTER_LAT)
    }
    var mapCenterLng by remember {
        mutableDoubleStateOf(initialLng ?: MapDefaults.CENTER_LNG)
    }
    var address by remember { mutableStateOf(initialAddress.orEmpty()) }
    var addressFromGeo by remember { mutableStateOf(!editing && initialAddress.isNullOrBlank()) }
    var didSearch by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(placeId, initialLat, initialLng, initialName, initialAddress) {
        if (editing) {
            name = initialName.orEmpty()
            address = initialAddress.orEmpty()
            addressFromGeo = false
            if (initialLat != null && initialLng != null) {
                lat = initialLat
                lng = initialLng
                mapCenterLat = initialLat
                mapCenterLng = initialLng
            }
            tab = 1
        } else if (initialLat != null && initialLng != null) {
            name = initialName.orEmpty()
            address = initialAddress.orEmpty()
            query = ""
            coordsRaw = ""
            saveError = null
            didSearch = false
            lat = initialLat
            lng = initialLng
            mapCenterLat = initialLat
            mapCenterLng = initialLng
            tab = 1
            addressFromGeo = true
            onReverse(initialLat, initialLng)
        }
    }

    LaunchedEffect(reverseLabel) {
        if (!reverseLabel.isNullOrBlank() && addressFromGeo) {
            address = reverseLabel
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fog)
            .imePadding()
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                )
            }
            Text(
                if (editing) "Изменить адрес" else "Новый адрес",
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        Text(
            "Поиск и карта по всему миру",
            style = MaterialTheme.typography.bodyMedium,
            color = Mist,
        )
        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = tab, containerColor = Surface) {
            listOf("Поиск", "Карта", "Координаты").forEachIndexed { i, title ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
            }
        }
        Spacer(Modifier.height(12.dp))
        when (tab) {
            0 -> Column(Modifier.weight(1f)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Город, улица, место…") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        didSearch = true
                        onSearch(query)
                    },
                    enabled = !searching && query.isNotBlank(),
                ) {
                    Text(if (searching) "Ищем…" else "Найти")
                }
                if (!editorHint.isNullOrBlank()) {
                    Text(
                        editorHint,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else if (didSearch && !searching && hits.isEmpty()) {
                    Text(
                        "Ничего не найдено - попробуйте другой запрос",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                    items(hits, key = { "${it.lat},${it.lng},${it.displayName}" }) { hit ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .background(Surface, RoundedCornerShape(12.dp))
                                .clickable {
                                    lat = hit.lat
                                    lng = hit.lng
                                    mapCenterLat = hit.lat
                                    mapCenterLng = hit.lng
                                    address = hit.displayName
                                    addressFromGeo = true
                                    tab = 1
                                }
                                .padding(12.dp),
                        ) {
                            Text(hit.displayName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            1 -> Column(Modifier.weight(1f)) {
                OsmMap(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Surface, RoundedCornerShape(16.dp)),
                    centerLat = mapCenterLat,
                    centerLng = mapCenterLng,
                    pinLat = lat,
                    pinLng = lng,
                    zoom = 12.0,
                    onMapClick = { la, ln ->
                        lat = la
                        lng = ln
                        mapCenterLat = la
                        mapCenterLng = ln
                        addressFromGeo = true
                        onReverse(la, ln)
                    },
                )
                Text(
                    address.ifBlank { Formatters.coords(lat, lng) },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            else -> Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = coordsRaw,
                    onValueChange = { coordsRaw = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("55.7558, 37.6173 или 40.7128, -74.0060") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    val p = parseCoords(coordsRaw)
                    if (p != null) {
                        lat = p.first
                        lng = p.second
                        mapCenterLat = p.first
                        mapCenterLng = p.second
                        addressFromGeo = true
                        onReverse(p.first, p.second)
                        tab = 1
                    }
                }) { Text("Применить координаты") }
                val parsed = parseCoords(coordsRaw)
                if (coordsRaw.isNotBlank() && parsed == null) {
                    Text("Не распознал координаты", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Название (Адрес 1, Офис…)") },
            singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = address,
            onValueChange = {
                address = it
                addressFromGeo = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Адрес") },
        )
        Spacer(Modifier.height(12.dp))
        saveError?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }
        fun submit(pinNow: Boolean) {
            if (saving) return
            if (name.isBlank() && address.isBlank()) {
                saveError = "Введите название или адрес"
                return
            }
            saveError = null
            saving = true
            onSave(
                name,
                address.ifBlank { Formatters.coords(lat, lng) },
                lat,
                lng,
                MapDefaults.REGION_KEY,
                pinNow,
            ) { ok ->
                saving = false
                if (!ok) {
                    saveError = "Не удалось сохранить - попробуйте ещё раз"
                }
            }
        }
        Button(
            onClick = { submit(pinNow = true) },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
        ) {
            Text(if (saving) "Сохраняем…" else "Сохранить и включить сейчас")
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { submit(pinNow = false) },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = River),
        ) {
            Text(
                when {
                    saving -> "Сохраняем…"
                    editing -> "Только сохранить"
                    else -> "Только сохранить адрес"
                },
            )
        }
        Text(
            "«Сохранить и включить сейчас» сразу запускает подмену на этой точке.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
