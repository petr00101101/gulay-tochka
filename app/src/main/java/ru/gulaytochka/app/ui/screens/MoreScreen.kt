package ru.gulaytochka.app.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.os.Build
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.gulaytochka.app.ui.theme.Fog
import ru.gulaytochka.app.ui.theme.Ink
import ru.gulaytochka.app.ui.theme.River
import ru.gulaytochka.app.ui.theme.Surface
import ru.gulaytochka.app.util.SetupIntents

private const val PRIVACY_POLICY_URL =
    "https://github.com/petr00101101/gulay-tochka/blob/master/PRIVACY.md"

@Composable
fun MoreScreen(
    onPermissionsChanged: (Map<String, Boolean>) -> Unit = {},
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        onPermissionsChanged(result)
    }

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
            "Разрешения и режимы работы подмены геопозиции.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Section("Как пользоваться") {
            StepRow("1", "Выдайте геолокацию и уведомления")
            StepRow(
                "2",
                "Параметры разработчика → приложение для фиктивных местоположений → Гуляй, точка!",
            )
            StepRow(
                "3",
                "На «Сегодня» нажмите «Включить точку» или выберите адрес на карте",
            )
            StepRow(
                "4",
                "Для автосмены адресов: слоты во вкладке «Расписание», затем включите расписание",
            )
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
        }

        Section("Режимы") {
            Text(
                "Сейчас: «Включить точку» на «Сегодня» или «Сохранить и включить сейчас» на карте.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "По расписанию: адреса → слоты → «Включить расписание». Ручная точка перекрывает слот до сброса.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Если координаты не меняются - проверьте шаг 2: приложение для фиктивных местоположений.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Xiaomi / HyperOS: режим батареи «без ограничений» и автозапуск, иначе система останавливает сервис.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Android помечает mock-локацию. Часть приложений это видит - это ограничение платформы, не сбой «Гуляй, точка!».",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Section("О приложении") {
            Text(
                "Адреса и слоты хранятся только на устройстве. Поиск адресов идёт в Nominatim (OSM) по HTTPS.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { SetupIntents.openUrl(context, PRIVACY_POLICY_URL) }) {
                Text("Политика конфиденциальности")
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Гуляй, точка! · сразу или по расписанию",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink.copy(alpha = 0.45f),
            modifier = Modifier.padding(bottom = 8.dp),
        )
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
