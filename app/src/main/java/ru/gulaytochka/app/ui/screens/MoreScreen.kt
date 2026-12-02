package ru.gulaytochka.app.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Park
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface
import ru.gulaytochka.app.util.SetupIntents
import ru.gulaytochka.app.util.SocialPresets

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
    ) { }

    Column(
        Modifier
            .fillMaxSize()
            .background(Fog)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Text("Ещё", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Подмена идёт на весь телефон. Соцсети и рабочие приложения читают GPS системы. " +
                "Если приложение режет mock — нужен Hide Mock (root).",
            style = MaterialTheme.typography.bodyMedium,
        )

        Section("Чеклист") {
            ChecklistRow("Root / Magisk", if (hasSu || magisk) "обнаружен" else "нет (не обязателен)")
            ChecklistRow("Параметры разработчика", "откройте и выберите mock app")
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
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = River),
            ) { Text("Запросить права геолокации / уведомлений") }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { SetupIntents.openDeveloperOptions(context) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Открыть параметры разработчика") }
            Text(
                "Дальше: «Выбрать приложение для фиктивных местоположений» → Гуляй, точка!",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
            TextButton(onClick = { SetupIntents.openAppSettings(context) }) {
                Text("Открыть настройки приложения")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = remember {
                    context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                }
                val canExact = remember { am.canScheduleExactAlarms() }
                if (!canExact) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    },
                                )
                            } catch (_: Exception) {
                                SetupIntents.openAppSettings(context)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Разрешить точные будильники (расписание)") }
                }
            }
        }

        Section("Root и Magisk (кнопки-навигаторы)") {
            Text(
                "Кнопка не включает root сама — ведёт туда, где вы или друг сможете его настроить.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    SetupIntents.openUrl(
                        context,
                        "https://github.com/topjohnwu/Magisk#readme",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Как получить root (Magisk) — гайд") }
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
            ) { Text(if (magisk) "Открыть Magisk" else "Установить / открыть Magisk") }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    SetupIntents.openUrl(context, "https://github.com/LSPosed/LSPosed/releases")
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Открыть / скачать LSPosed") }
        }

        Section("Hide Mock для соцсетей") {
            Text(
                "Если Instagram / Telegram / WhatsApp / MAX / рабочее приложение видит флаг mock — " +
                    "установите HideMockLocation и отметьте пакеты ниже в scope модуля.",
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
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Park),
            ) { Text("Установить Hide Mock (GitHub)") }
            Spacer(Modifier.height(10.dp))
            Text("Пресеты соцсетей", style = MaterialTheme.typography.titleMedium)
            SocialPresets.all.forEach { preset ->
                val checked = preset.packages.any { it in selectedPackages }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { on ->
                            val next = selectedPackages.toMutableSet()
                            if (on) next += preset.packages else next.removeAll(preset.packages.toSet())
                            onPackagesChange(next)
                        },
                    )
                    Text(preset.title)
                }
            }
            Text(
                "Запасные мощные решения: XposedFakeLocation, Geoshift, AnyDoor — если Hide Mock мало.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(
                onClick = {
                    SetupIntents.openUrl(context, "https://github.com/noobexon1/XposedFakeLocation")
                },
            ) { Text("XposedFakeLocation на GitHub") }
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
