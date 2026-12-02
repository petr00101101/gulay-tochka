package ru.gulaytochka.app.geo

import android.content.Intent
import android.net.Uri

object GeoIntentParser {
    fun parse(intent: Intent?): Pair<Double, Double>? {
        if (intent == null) return null
        if (intent.action != Intent.ACTION_VIEW) return null
        return parseUri(intent.data)
    }

    fun parseUri(uri: Uri?): Pair<Double, Double>? {
        if (uri == null || uri.scheme != "geo") return null
        val ssp = uri.schemeSpecificPart ?: return null
        val beforeQuery = ssp.substringBefore('?').replace('+', ' ')
        meaningful(CoordParser.parse(beforeQuery))?.let { return it }

        val q = uri.getQueryParameter("q") ?: return null
        val qCoords = q.substringBefore('(').trim()
        return meaningful(CoordParser.parse(qCoords))
    }

    /** Reject null-island (0,0) — usually means "unset" in geo: deep links. */
    private fun meaningful(pair: Pair<Double, Double>?): Pair<Double, Double>? {
        if (pair == null) return null
        if (pair.first == 0.0 && pair.second == 0.0) return null
        return pair
    }
}
