package ru.gulaytochka.app.geo

object CoordParser {
    // Dot decimals: 55.7558, 37.6173 | 55.7558;37.6173 | 55.7558 37.6173
    private val dotPair = Regex(
        """^\s*(-?\d{1,2}\.\d+)\s*[,;\s]\s*(-?\d{1,3}\.\d+)\s*$""",
    )

    // Comma decimals need ; or whitespace as separator: 55,7558; 37,6173
    private val commaPair = Regex(
        """^\s*(-?\d{1,2},\d+)\s*[;\s]+\s*(-?\d{1,3},\d+)\s*$""",
    )

    // Integers / mixed without decimals
    private val plainPair = Regex(
        """^\s*(-?\d{1,2}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)\s*$""",
    )

    fun parse(input: String): Pair<Double, Double>? {
        val raw = input.trim()
        if (raw.isEmpty()) return null
        match(dotPair, raw)?.let { return it }
        match(commaPair, raw)?.let { return it }
        return match(plainPair, raw)
    }

    private fun match(regex: Regex, raw: String): Pair<Double, Double>? {
        val m = regex.matchEntire(raw) ?: return null
        val a = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val b = m.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
        return if (kotlin.math.abs(a) <= 90 && kotlin.math.abs(b) <= 180) a to b else null
    }
}
