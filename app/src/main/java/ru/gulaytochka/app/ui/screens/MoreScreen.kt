package ru.gulaytochka.app.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.Park
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface
import ru.gulaytochka.app.util.HideCategory
import ru.gulaytochka.app.util.HideMockCatalog
import ru.gulaytochka.app.util.SetupIntents

@Composable
fun MoreScreen(
    selectedPackages: Set<String>,
    onPackagesChange: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    val hasSu = remember { SetupIntents.hasSu() }
    val magisk = remember { SetupIntents.isPackageInstalled(context, "com.topjohnwu.magisk") }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val loc = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val notifOk = if (Build.VERSION.SDK_INT >= 33) {
            result[Manifest.permission.POST_NOTIFICATIONS] == true
        } else {
            true
        }
        val msg = when {
            loc && notifOk -> "Разрешения выданы"
            loc -> "Геолокация есть — выдайте уведомления"
            else -> "Без геолокации подмена не запустится"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    var openMessengers by remember { mutableStateOf(false) }
    var openMaps by remember { mutableStateOf(false) }
    var openWork by remember { mutableStateOf(false) }
    var openSocial by remember { mutableStateOf(false) }
    var openRoot by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fog)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Text("Настройки", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Подмена геопозиции работает на уровне системы. " +
                "Сначала настройте мягкий режим — его хватает большинству приложений.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Section("Быстрый старт") {
            StepRow("1", "Выдайте геолокацию и уведомления")
            StepRow("2", "Параметры разработчика → приложение для фиктивных местоположений → Гуляй, точка!")
            StepRow("3", "Добавьте адрес и слот, включите расписание на вкладке «Сегодня»")
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val perms = mutableListOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                    if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
                    permissionLauncher.launch(perms.toTypedArray())
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = River),
            ) { Text("Выдать разрешения") }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { SetupIntents.openDeveloperOptions(context) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Открыть параметры разработчика") }
            TextButton(onClick = { SetupIntents.openAppSettings(context) }) {
                Text("Настройки приложения")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                if (!am.canScheduleExactAlarms()) {
                    Button(
                        onClick = { SetupIntents.openExactAlarmSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Разрешить точные будильники") }
                }
            }
            if (!SetupIntents.isIgnoringBatteryOptimizations(context)) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { SetupIntents.requestIgnoreBatteryOptimizations(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Исключить из оптимизации батареи") }
            }
            Spacer(Modifier.height(6.dp))
            ChecklistRow("Root / Magisk", if (hasSu || magisk) "обнаружен" else "не нужен для мягкого режима")
        }

        Section("Мягкая подмена") {
            Text(
                "Без root. Система отдаёт приложениям координаты из «Гуляй, точка!». " +
                    "Подходит для карт, навигации и большинства сервисов.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Если точка не меняется — проверьте, что в параметрах разработчика выбрано именно это приложение.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Section("Жёсткая подмена") {
            Text(
                "Нужна, если приложение видит флаг mock и отказывается работать. " +
                    "Потребуются root, Magisk, LSPosed и модуль Hide Mock.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    SetupIntents.openUrl(
                        context,
                        "https://github.com/auag0/HideMockLocation/releases",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Park),
            ) { Text("Скачать Hide Mock") }
            Spacer(Modifier.height(6.dp))
            Text(
                "Отметьте приложения ниже — это список для scope модуля Hide Mock. " +
                    "Сама подмена по-прежнему идёт из «Гуляй, точка!».",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))

            CategorySubmenu(
                category = HideCategory.MESSENGERS,
                expanded = openMessengers,
                onToggle = { openMessengers = !openMessengers },
                selectedPackages = selectedPackages,
                onPackagesChange = onPackagesChange,
            )
            CategorySubmenu(
                category = HideCategory.MAPS,
                expanded = openMaps,
                onToggle = { openMaps = !openMaps },
                selectedPackages = selectedPackages,
                onPackagesChange = onPackagesChange,
            )
            CategorySubmenu(
                category = HideCategory.WORK,
                expanded = openWork,
                onToggle = { openWork = !openWork },
                selectedPackages = selectedPackages,
                onPackagesChange = onPackagesChange,
            )
            CategorySubmenu(
                category = HideCategory.SOCIAL,
                expanded = openSocial,
                onToggle = { openSocial = !openSocial },
                selectedPackages = selectedPackages,
                onPackagesChange = onPackagesChange,
            )
            if (selectedPackages.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val text = selectedPackages.sorted().joinToString("\n")
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("hide_mock_packages", text))
                        Toast.makeText(
                            context,
                            "Скопировано ${selectedPackages.size} package names",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Скопировать package names") }
                Text(
                    "Вставьте список в scope Hide Mock / LSPosed. Само приложение mock не скрывает.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        ExpandableCard(
            title = "Root, Magisk, LSPosed",
            subtitle = if (hasSu || magisk) "окружение найдено" else "только если нужен жёсткий режим",
            expanded = openRoot,
            onToggle = { openRoot = !openRoot },
        ) {
            Text(
                "Кнопки только открывают гайды и приложения — root не включается автоматически.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    SetupIntents.openUrl(context, "https://github.com/topjohnwu/Magisk#readme")
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Гайд Magisk / root") }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    SetupIntents.openPackageOrStore(
                        context,
                        "com.topjohnwu.magisk",
                        "https://github.com/topjohnwu/Magisk/releases",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (magisk) "Открыть Magisk" else "Установить Magisk") }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    SetupIntents.openUrl(context, "https://github.com/LSPosed/LSPosed/releases")
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Скачать LSPosed") }
            TextButton(
                onClick = {
                    SetupIntents.openUrl(context, "https://github.com/noobexon1/XposedFakeLocation")
                },
            ) { Text("Альтернатива: XposedFakeLocation") }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Гуляй, точка! · системная подмена по расписанию",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink.copy(alpha = 0.45f),
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun CategorySubmenu(
    category: HideCategory,
    expanded: Boolean,
    onToggle: () -> Unit,
    selectedPackages: Set<String>,
    onPackagesChange: (Set<String>) -> Unit,
) {
    val count = HideMockCatalog.selectedCount(category, selectedPackages)
    val total = HideMockCatalog.byCategory(category).size
    ExpandableCard(
        title = category.title,
        subtitle = if (count > 0) "выбрано $count из $total" else category.subtitle,
        expanded = expanded,
        onToggle = onToggle,
    ) {
        val presets = HideMockCatalog.byCategory(category)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(
                onClick = {
                    val next = selectedPackages.toMutableSet()
                    presets.forEach { next += it.packages }
                    onPackagesChange(next)
                },
            ) { Text("Выбрать все") }
            TextButton(
                onClick = {
                    val next = selectedPackages.toMutableSet()
                    presets.forEach { next.removeAll(it.packages.toSet()) }
                    onPackagesChange(next)
                },
            ) { Text("Снять все") }
        }
        presets.forEach { preset ->
            val checked = preset.packages.any { it in selectedPackages }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val next = selectedPackages.toMutableSet()
                        if (checked) next.removeAll(preset.packages.toSet())
                        else next += preset.packages
                        onPackagesChange(next)
                    }
                    .padding(vertical = 2.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { on ->
                        val next = selectedPackages.toMutableSet()
                        if (on) next += preset.packages else next.removeAll(preset.packages.toSet())
                        onPackagesChange(next)
                    },
                )
                Text(preset.title, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ExpandableCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Spacer(Modifier.height(10.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Развернуть",
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.padding(bottom = 8.dp, start = 4.dp, end = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

@Composable
private fun StepRow(num: String, text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(num, style = MaterialTheme.typography.titleMedium, color = River)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ChecklistRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
