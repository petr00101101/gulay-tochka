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
        val direct = CoordParser.parse(beforeQuery)
        if (direct != null && (direct.first != 0.0 || direct.second != 0.0)) {
            return direct
        }
        val q = uri.getQueryParameter("q") ?: return direct
        val qCoords = q.substringBefore('(').trim()
        return CoordParser.parse(qCoords) ?: direct
    }
}
