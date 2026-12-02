package ru.gulaytochka.app.util

import android.app.AppOpsManager
import android.content.Context
import android.os.Build
import android.os.Process
import ru.gulaytochka.app.mock.FakeGpsService

object MockStatus {
    fun hasLocation(context: Context): Boolean = FakeGpsService.hasLocationPermission(context)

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

    fun readinessMessage(context: Context): String? {
        return when {
            !hasLocation(context) -> "Нужно разрешение геолокации"
            !isMockAppSelected(context) ->
                "Параметры разработчика → приложение для фиктивных местоположений → Гуляй, точка!"
            else -> null
        }
    }
}
