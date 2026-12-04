package ru.gulaytochka.app.util

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat
import ru.gulaytochka.app.mock.FakeGpsService

object MockStatus {
    fun hasLocation(context: Context): Boolean = FakeGpsService.hasLocationPermission(context)

    fun hasNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isMockAppSelected(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    "android:mock_location",
                    Process.myUid(),
                    context.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    "android:mock_location",
                    Process.myUid(),
                    context.packageName,
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun canExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } catch (_: Exception) {
            false
        }
    }

    fun needsBatteryOpt(context: Context): Boolean =
        !SetupIntents.isIgnoringBatteryOptimizations(context)

    /** Non-blocking hint when schedule may drift without exact alarms. */
    fun exactAlarmHint(context: Context): String? =
        if (canExactAlarms(context)) {
            null
        } else {
            "Разрешите точные будильники в Настройках"
        }

    fun batteryHint(context: Context): String? =
        if (needsBatteryOpt(context)) {
            "Исключите приложение из оптимизации батареи - иначе OEM может убить подмену"
        } else {
            null
        }

    /** Soft warning: mock AppOps often false on emulators even when mock app is selected. */
    fun mockAppHint(context: Context): String? =
        if (isMockAppSelected(context)) {
            null
        } else {
            "Параметры разработчика → приложение для фиктивных местоположений → Гуляй, точка!"
        }

    /**
     * Hard blockers only (location + notifications on API 33+).
     * Mock AppOps is soft - see [mockAppHint].
     */
    fun readinessMessage(context: Context): String? {
        return when {
            !hasLocation(context) -> "Нужно разрешение геолокации"
            !hasNotifications(context) ->
                "Нужно разрешение уведомлений - иначе сервис подмены не удержится"
            else -> null
        }
    }

    /** Combined soft hints for resume / active mock status line. */
    fun softSetupHints(
        context: Context,
        scheduleEnabled: Boolean,
        manualActive: Boolean = false,
    ): String? {
        val parts = buildList {
            mockAppHint(context)?.let { add(it) }
            if (scheduleEnabled) {
                exactAlarmHint(context)?.let { add(it) }
            }
            if (scheduleEnabled || manualActive) {
                batteryHint(context)?.let { add(it) }
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }
}
