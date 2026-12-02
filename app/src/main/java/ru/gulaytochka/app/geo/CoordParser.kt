package ru.gulaytochka.app.geo

object CoordParser {
    private val pair = Regex(
        """^\s*(-?\d{1,2}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)\s*$""",
    )

    fun parse(input: String): Pair<Double, Double>? {
        val m = pair.matchEntire(input.trim()) ?: return null
        val a = m.groupValues[1].toDoubleOrNull() ?: return null
        val b = m.groupValues[2].toDoubleOrNull() ?: return null
        // Prefer lat,lng for Russia (lat ~55, lng ~37)
        return if (kotlin.math.abs(a) <= 90 && kotlin.math.abs(b) <= 180) a to b else null
    }
}
