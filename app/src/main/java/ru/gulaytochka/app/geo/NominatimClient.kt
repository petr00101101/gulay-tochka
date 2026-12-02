package ru.gulaytochka.app.geo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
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
    suspend fun search(query: String, region: Region): List<GeoHit> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val q = if (query.contains(region.queryPrefix, ignoreCase = true)) {
            query
        } else {
            "${region.queryPrefix}, $query"
        }
        val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .addQueryParameter("format", "json")
            .addQueryParameter("addressdetails", "1")
            .addQueryParameter("limit", "8")
            .addQueryParameter("countrycodes", "ru")
            .addQueryParameter("accept-language", "ru")
            .addQueryParameter("viewbox", CoverageBox.viewboxParam())
            .addQueryParameter("bounded", "1")
            .build()
        val body = execute(url.toString()) ?: return@withContext emptyList()
        return@withContext try {
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        GeoHit(
                            displayName = o.optString("display_name"),
                            lat = o.getString("lat").toDouble(),
                            lng = o.getString("lon").toDouble(),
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
            .addQueryParameter("lat", lat.toString())
            .addQueryParameter("lon", lng.toString())
            .addQueryParameter("format", "json")
            .addQueryParameter("accept-language", "ru")
            .build()
        val body = execute(url.toString()) ?: return@withContext null
        try {
            val o = JSONObject(body)
            val name = o.optString("display_name").ifBlank { return@withContext null }
            GeoHit(name, lat, lng)
        } catch (_: Exception) {
            null
        }
    }

    private fun execute(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GulayTochka/1.0 (Android; ru.gulaytochka.app)")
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
