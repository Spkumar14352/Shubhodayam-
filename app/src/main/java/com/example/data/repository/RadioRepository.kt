package com.example.data.repository

import android.util.Log
import com.example.data.model.FallbackRadioStations
import com.example.data.model.RadioBrowserStation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class RadioRepository(
    private val client: OkHttpClient = defaultClient,
    private val apiBaseUrl: String = DEFAULT_API_BASE
) {
    private val cache = ConcurrentHashMap<String, List<RadioBrowserStation>>()
    private val categoryMutexes = ConcurrentHashMap<String, Mutex>()

    suspend fun getStations(categoryKey: String): List<RadioBrowserStation> = withContext(Dispatchers.IO) {
        val normalizedKey = categoryKey.uppercase()
        val mutex = categoryMutexes.computeIfAbsent(normalizedKey) { Mutex() }

        mutex.withLock {
            cache[normalizedKey]?.let { cached ->
                if (cached.isNotEmpty()) return@withLock cached
            }

            val baseCurated = when (normalizedKey) {
                "ALL" -> FallbackRadioStations.popularTeluguStations + FallbackRadioStations.nationalStations
                "DEVOTIONAL" -> FallbackRadioStations.popularTeluguStations.filter { it.category == "DEVOTIONAL" }
                "MELODIES" -> FallbackRadioStations.popularTeluguStations.filter { it.category == "MELODIES" }
                "NEWS" -> FallbackRadioStations.popularTeluguStations.filter { it.category == "NEWS" }
                "NATIONAL" -> FallbackRadioStations.nationalStations
                else -> FallbackRadioStations.popularTeluguStations
            }

            val searchTag = when (normalizedKey) {
                "DEVOTIONAL" -> "countrycode=IN&tag=devotional"
                "NATIONAL" -> "countrycode=IN&language=hindi"
                "NEWS" -> "countrycode=IN&tag=news"
                else -> "countrycode=IN&language=telugu"
            }

            val url = "$apiBaseUrl/json/stations/search?$searchTag&limit=30&hidebroken=true&order=clickcount&reverse=true"

            val combined = baseCurated.toMutableList()
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "ShubhodayaApp/1.0 (Android; Devotional & Radio)")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyString = response.body?.string() ?: ""
                        val jsonArray = JSONArray(bodyString)
                        val existingUuids = combined.map { it.stationuuid }.toSet()

                        for (i in 0 until jsonArray.length()) {
                            val obj = jsonArray.getJSONObject(i)
                            val name = obj.optString("name", "").trim()
                            val rawResolved = obj.optString("url_resolved", "").trim()
                            val rawUrl = obj.optString("url", "").trim()
                            val streamUrl = rawResolved.ifBlank { rawUrl }
                            val uuid = obj.optString("stationuuid", "rb_$i")

                            // Network security policy disallows cleartext HTTP streams.
                            if (name.isNotBlank() && isSecureHttpsStream(streamUrl) && !existingUuids.contains(uuid)) {
                                combined.add(
                                    RadioBrowserStation(
                                        stationuuid = uuid,
                                        name = name,
                                        url = if (isSecureHttpsStream(rawUrl)) rawUrl else streamUrl,
                                        urlResolved = streamUrl,
                                        favicon = obj.optString("favicon", ""),
                                        tags = obj.optString("tags", ""),
                                        language = obj.optString("language", "telugu"),
                                        bitrate = obj.optInt("bitrate", 128),
                                        teluguName = "",
                                        category = normalizedKey,
                                        frequencyOrCity = obj.optString("state", "India")
                                    )
                                )
                            }
                        }
                    } else {
                        runCatching { Log.w(TAG, "Radio directory returned HTTP ${response.code}") }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "Radio discovery unavailable (${e.javaClass.simpleName}); using curated stations") }
            }

            cache[normalizedKey] = combined
            combined
        }
    }

    companion object {
        private const val TAG = "RadioRepository"
        private const val DEFAULT_API_BASE = "https://de1.api.radio-browser.info"

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
        }

        internal fun isSecureHttpsStream(url: String?): Boolean {
            val trimmed = url?.trim().orEmpty()
            return trimmed.startsWith("https://", ignoreCase = true)
        }
    }
}
