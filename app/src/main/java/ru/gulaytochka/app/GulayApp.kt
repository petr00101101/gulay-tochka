package ru.gulaytochka.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import org.osmdroid.config.Configuration
import ru.gulaytochka.app.data.AppContainer
import ru.gulaytochka.app.mock.TimeChangeReceiver
import java.io.File

class GulayApp : Application() {
    lateinit var container: AppContainer
        private set

    private val timeChangeReceiver = TimeChangeReceiver()

    override fun onCreate() {
        super.onCreate()
        val osm = Configuration.getInstance()
        osm.userAgentValue = packageName
        osm.osmdroidBasePath = File(filesDir, "osmdroid")
        osm.osmdroidTileCache = File(cacheDir, "osmdroid-tiles")
        runCatching {
            osm.load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        }
        container = AppContainer(this)
        createNotificationChannel()
        registerTimeChangeReceiver()
    }

    private fun registerTimeChangeReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(timeChangeReceiver, filter)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "gulay_fake_gps"
    }
}
