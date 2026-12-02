package ru.gulaytochka.app.mock

import android.content.Context
import android.os.PowerManager

/** Short partial wake lock so Doze does not freeze goAsync receiver work mid-flight. */
internal object ReceiverWake {
    suspend fun withLock(context: Context, tag: String, block: suspend () -> Unit) {
        val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gulaytochka:$tag")
        wl.setReferenceCounted(false)
        try {
            @Suppress("DEPRECATION")
            wl.acquire(30_000L)
            block()
        } finally {
            try {
                if (wl.isHeld) wl.release()
            } catch (_: Exception) {
            }
        }
    }
}
