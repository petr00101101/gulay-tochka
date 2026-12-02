package ru.gulaytochka.app.geo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GeoHit(
    val displayName: String,
    val lat: Double,
    val lng: Double,
)

class NominatimClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    private val gate = Mutex()
    private var lastRequestAt = 0L

    suspend fun search(query: String, region: Region): List<GeoHit> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val q = if (query.contains(region.queryPrefix, ignoreCase = true)) {
            query
        } else {
            "${region.queryPrefix}, $query"
        }
        val bounded = searchRequest(
            q = q,
            viewbox = region.searchViewbox(),
            bounded = true,
        )
        if (bounded.isNotEmpty()) return@withContext bounded
        // Edge of region / adjacent oblast: retry with full coverage, not hard-bounded
        searchRequest(
            q = q,
            viewbox = CoverageBox.viewboxParam(),
            bounded = false,
        ).filter { CoverageBox.contains(it.lat, it.lng) }
    }

    private suspend fun searchRequest(
        q: String,
        viewbox: String,
        bounded: Boolean,
    ): List<GeoHit> {
        val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .addQueryParameter("format", "json")
            .addQueryParameter("addressdetails", "1")
            .addQueryParameter("limit", "8")
            .addQueryParameter("countrycodes", "ru")
            .addQueryParameter("accept-language", "ru")
            .addQueryParameter("viewbox", viewbox)
            .addQueryParameter("bounded", if (bounded) "1" else "0")
            .build()
        val body = executeThrottled(url.toString()) ?: return emptyList()
        return try {
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val lat = o.getString("lat").toDoubleOrNull() ?: continue
                    val lng = o.getString("lon").toDoubleOrNull() ?: continue
                    add(
                        GeoHit(
                            displayName = o.optString("display_name"),
                            lat = lat,
                            lng = lng,
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun reverse(lat: Double, lng: Double): GeoHit? = withContext(Dispatchers.IO) {
        val url = "https://nominatim.openstreetmap.org/reverse".toHttpUrl().newBuilder()
            .addQueryParameter("lat", String.format(Locale.US, "%.7f", lat))
            .addQueryParameter("lon", String.format(Locale.US, "%.7f", lng))
            .addQueryParameter("format", "json")
            .addQueryParameter("accept-language", "ru")
            .build()
        val body = executeThrottled(url.toString()) ?: return@withContext null
        try {
            val o = JSONObject(body)
            val name = o.optString("display_name").ifBlank { return@withContext null }
            GeoHit(name, lat, lng)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun executeThrottled(url: String): String? = gate.withLock {
        val wait = 1100L - (System.currentTimeMillis() - lastRequestAt)
        if (wait > 0) delay(wait)
        val body = execute(url)
        // Throttle from end of request to respect Nominatim 1 req/s policy
        lastRequestAt = System.currentTimeMillis()
        body
    }

    private fun execute(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GulayTochka/1.3.3 (Android; ru.gulaytochka.app; https://github.com/petr00101101/gulay-tochka)")
                .header("Accept", "application/json")
                .header("Accept-Language", "ru")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }
}
