package com.carbon.events

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

object Geocoding {
    suspend fun find(place: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + URLEncoder.encode(place.trim(), "UTF-8"))
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("User-Agent", "CarbonEvents/1.0 (CMPUT 301 course project)")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val first = JSONArray(body).optJSONObject(0) ?: return@runCatching null
            first.getString("lat").toDouble() to first.getString("lon").toDouble()
        }.getOrNull()
    }
}
