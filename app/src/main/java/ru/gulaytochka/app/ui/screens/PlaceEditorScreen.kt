package ru.gulaytochka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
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
import ru.gulaytochka.app.geo.CoverageBox
import ru.gulaytochka.app.geo.GeoHit
import ru.gulaytochka.app.geo.Region
import ru.gulaytochka.app.ui.components.OsmMap
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface
import ru.gulaytochka.app.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceEditorScreen(
    hits: List<GeoHit>,
    searching: Boolean,
    reverseLabel: String?,
    editorHint: String? = null,
    placeId: Long = 0L,
    initialName: String? = null,
    initialAddress: String? = null,
    initialRegionKey: String? = null,
    initialLat: Double? = null,
    initialLng: Double? = null,
    onSearch: (String, Region) -> Unit,
    onReverse: (Double, Double) -> Unit,
    onSave: (
        name: String,
        address: String,
        lat: Double,
        lng: Double,
        regionKey: String,
        onFinished: (Boolean) -> Unit,
    ) -> Unit,
    onBack: () -> Unit,
    parseCoords: (String) -> Pair<Double, Double>?,
    inCoverage: (Double, Double) -> Boolean,
) {
    val editing = placeId != 0L
    var tab by remember { mutableIntStateOf(1) }
    var region by remember {
        mutableStateOf(
            initialRegionKey?.let { Region.fromKey(it) }
                ?: initialLat?.let { la -> initialLng?.let { ln -> Region.nearest(la, ln) } }
                ?: Region.MOSCOW,
        )
    }
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var coordsRaw by remember { mutableStateOf("") }
    var lat by remember {
        mutableDoubleStateOf(initialLat ?: Region.MOSCOW.centerLat)
    }
    var lng by remember {
        mutableDoubleStateOf(initialLng ?: Region.MOSCOW.centerLng)
    }
    var address by remember { mutableStateOf(initialAddress.orEmpty()) }
    var addressFromGeo by remember { mutableStateOf(!editing && initialAddress.isNullOrBlank()) }
    var didSearch by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(placeId, initialLat, initialLng, initialName, initialAddress, initialRegionKey) {
        if (editing) {
            name = initialName.orEmpty()
            address = initialAddress.orEmpty()
            addressFromGeo = false
            if (initialLat != null && initialLng != null) {
                lat = initialLat
                lng = initialLng
                region = initialRegionKey?.let { Region.fromKey(it) }
                    ?: Region.nearest(initialLat, initialLng)
            }
            tab = 1
        } else if (initialLat != null && initialLng != null) {
            // Fresh geo: / new pin — wipe stale form from a previous editor session
            name = initialName.orEmpty()
            address = initialAddress.orEmpty()
            query = ""
            coordsRaw = ""
            saveError = null
            didSearch = false
            lat = initialLat
            lng = initialLng
            region = Region.nearest(initialLat, initialLng)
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
            CoverageBox.COVERAGE_LABEL,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Region.entries.forEach { r ->
                FilterChip(
                    selected = region == r,
                    onClick = {
                        // Only switch search/map region — keep the pin where the user put it
                        region = r
                    },
                    label = { Text(r.shortTitle) },
                )
            }
        }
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
                    label = { Text("Улица, дом…") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        didSearch = true
                        onSearch(query, region)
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
                        "Ничего не найдено — попробуйте другой запрос",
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
                                    region = Region.nearest(hit.lat, hit.lng)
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
                    centerLat = region.centerLat,
                    centerLng = region.centerLng,
                    pinLat = lat,
                    pinLng = lng,
                    onMapClick = { la, ln ->
                        lat = la
                        lng = ln
                        region = Region.nearest(la, ln)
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
                    label = { Text("55.7558, 37.6173 или 55,7558, 37,6173") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    val p = parseCoords(coordsRaw)
                    if (p != null) {
                        lat = p.first
                        lng = p.second
                        region = Region.nearest(p.first, p.second)
                        addressFromGeo = true
                        onReverse(p.first, p.second)
                        tab = 1
                    }
                }) { Text("Применить координаты") }
                val parsed = parseCoords(coordsRaw)
                if (coordsRaw.isNotBlank() && parsed == null) {
                    Text("Не распознал координаты", color = MaterialTheme.colorScheme.error)
                } else if (parsed != null && !inCoverage(parsed.first, parsed.second)) {
                    Text("Координаты вне зоны покрытия — всё равно можно сохранить")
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
        Button(
            onClick = {
                if (saving) return@Button
                if (name.isBlank() && address.isBlank()) {
                    saveError = "Введите название или адрес"
                } else {
                    saveError = null
                    saving = true
                    onSave(
                        name,
                        address.ifBlank { Formatters.coords(lat, lng) },
                        lat,
                        lng,
                        Region.nearest(lat, lng).key,
                    ) { ok ->
                        saving = false
                        if (!ok) {
                            saveError = "Не удалось сохранить — попробуйте ещё раз"
                        }
                    }
                }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = River),
        ) {
            Text(
                when {
                    saving -> "Сохраняем…"
                    editing -> "Сохранить изменения"
                    else -> "Сохранить адрес"
                },
            )
        }
    }
}
