package ru.gulaytochka.app.geo

/**
 * Москва + все области, граничащие с Московской областью.
 */
enum class Region(
    val key: String,
    val title: String,
    val shortTitle: String,
    val queryPrefix: String,
    val centerLat: Double,
    val centerLng: Double,
) {
    MOSCOW("msk", "Москва", "Москва", "Москва", 55.7558, 37.6173),
    MO("mo", "Московская область", "МО", "Московская область", 55.75, 37.0),
    TVER("tver", "Тверская область", "Тверь", "Тверская область", 56.8587, 35.9176),
    YAROSLAVL("yaroslavl", "Ярославская область", "Ярославль", "Ярославская область", 57.6261, 39.8845),
    VLADIMIR("vladimir", "Владимирская область", "Владимир", "Владимирская область", 56.1290, 40.4066),
    RYAZAN("ryazan", "Рязанская область", "Рязань", "Рязанская область", 54.6292, 39.7363),
    TULA("tula", "Тульская область", "Тула", "Тульская область", 54.1931, 37.6173),
    KALUGA("kaluga", "Калужская область", "Калуга", "Калужская область", 54.5293, 36.2754),
    SMOLENSK("smolensk", "Смоленская область", "Смоленск", "Смоленская область", 54.7826, 32.0453),
    ;

    /** Local Nominatim viewbox around region center, clamped to coverage. */
    fun searchViewbox(padDeg: Double = 1.9): String {
        val w = (centerLng - padDeg).coerceAtLeast(CoverageBox.WEST)
        val e = (centerLng + padDeg).coerceAtMost(CoverageBox.EAST)
        val s = (centerLat - padDeg).coerceAtLeast(CoverageBox.SOUTH)
        val n = (centerLat + padDeg).coerceAtMost(CoverageBox.NORTH)
        return "$w,$s,$e,$n"
    }

    companion object {
        fun fromKey(key: String): Region = entries.find { it.key == key } ?: MOSCOW

        /** Pick closest region center for a pin (rough, for UI chip sync). */
        fun nearest(lat: Double, lng: Double): Region =
            entries.minBy { r ->
                val dLat = r.centerLat - lat
                val dLng = r.centerLng - lng
                dLat * dLat + dLng * dLng
            }
    }
}

object CoverageBox {
    /**
     * Bounding box: Москва + МО + Тверь / Ярославль / Владимир /
     * Рязань / Тула / Калуга / Смоленск.
     * Nominatim viewbox order: west,south,east,north
     */
    const val WEST = 31.0
    const val SOUTH = 53.2
    const val EAST = 43.5
    const val NORTH = 58.7

    fun contains(lat: Double, lng: Double): Boolean =
        lat in SOUTH..NORTH && lng in WEST..EAST

    fun viewboxParam(): String = "$WEST,$SOUTH,$EAST,$NORTH"

    const val COVERAGE_LABEL =
        "Москва, МО и соседние области (Тверь, Ярославль, Владимир, Рязань, Тула, Калуга, Смоленск)"
}
