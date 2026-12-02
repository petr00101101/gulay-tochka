package ru.gulaytochka.app.geo

enum class Region(
    val key: String,
    val title: String,
    val queryPrefix: String,
    val centerLat: Double,
    val centerLng: Double,
) {
    MOSCOW("msk", "Москва", "Москва", 55.7558, 37.6173),
    MO("mo", "Московская область", "Московская область", 55.75, 37.0),
    VLADIMIR("vladimir", "Владимирская область", "Владимирская область", 56.1290, 40.4066),
    ;

    companion object {
        fun fromKey(key: String): Region = entries.find { it.key == key } ?: MOSCOW
    }
}

object CoverageBox {
    /** west, south, east, north — Москва + МО + Владимирская */
    const val WEST = 35.0
    const val SOUTH = 54.6
    const val EAST = 43.5
    const val NORTH = 57.2

    fun contains(lat: Double, lng: Double): Boolean =
        lat in SOUTH..NORTH && lng in WEST..EAST

    fun viewboxParam(): String = "$WEST,$SOUTH,$EAST,$NORTH"
}
