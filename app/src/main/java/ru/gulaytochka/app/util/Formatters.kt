package ru.gulaytochka.app.util

import java.util.Locale

object Formatters {
    /** Always use US locale so coordinates stay pasteable (dot decimal). */
    fun coords(lat: Double, lng: Double): String =
        String.format(Locale.US, "%.5f, %.5f", lat, lng)
}
