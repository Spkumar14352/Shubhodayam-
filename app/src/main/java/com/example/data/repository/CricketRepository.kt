package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.CricketSampleData
import com.example.data.model.CricScore
import com.example.data.model.CricTeamInfo
import com.example.data.model.LiveCricketMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class CricketResult {
    data class Success(
        val matches: List<LiveCricketMatch>,
        val lastUpdatedMinutesAgo: Long,
        val isCached: Boolean
    ) : CricketResult()

    data class MissingApiKey(
        val message: String
    ) : CricketResult()

    data class Error(
        val message: String,
        val fallbackMatches: List<LiveCricketMatch>,
        val isRateLimited: Boolean = false,
        val isSampleDemo: Boolean = true
    ) : CricketResult()
}

class CricketRepository(
    context: Context,
    private val client: OkHttpClient = defaultClient,
    private val apiKeyProvider: () -> String = {
        runCatching { BuildConfig.CRICKET_API_KEY }.getOrDefault("")
    },
    private val endpointBaseUrl: String = DEFAULT_ENDPOINT
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("shubhodaya_cricket_cache", Context.MODE_PRIVATE)
    private val requestMutex = Mutex()
    private val cacheDurationMs = 5 * 60 * 1000L // 5 minutes cache to stay within free daily quota

    suspend fun getCurrentMatches(forceRefresh: Boolean = false): CricketResult = withContext(Dispatchers.IO) {
        requestMutex.withLock {
            val rawKey = apiKeyProvider().trim()
            val apiKey = if (rawKey == PLACEHOLDER_KEY || rawKey.isEmpty()) "" else rawKey

            val cachedJson = prefs.getString("matches_json", null)
            val lastFetchTime = prefs.getLong("last_fetch_time", 0L)
            val now = System.currentTimeMillis()
            val elapsed = now - lastFetchTime
            val elapsedMinutes = (elapsed / 60000).coerceAtLeast(0)

            // 1. If cached response is still fresh (< 5 mins) and not forceRefresh, return cache
            if (!forceRefresh && cachedJson != null && elapsed < cacheDurationMs) {
                val cachedList = parseMatchesJson(cachedJson)
                if (cachedList.isNotEmpty()) {
                    val ordered = orderMatches(cachedList)
                    return@withLock CricketResult.Success(
                        matches = ordered,
                        lastUpdatedMinutesAgo = elapsedMinutes,
                        isCached = true
                    )
                }
            }

            // 2. If API Key is missing or empty
            if (apiKey.isBlank()) {
                if (cachedJson != null) {
                    val cachedList = parseMatchesJson(cachedJson)
                    if (cachedList.isNotEmpty()) {
                        return@withLock CricketResult.Success(
                            matches = orderMatches(cachedList),
                            lastUpdatedMinutesAgo = elapsedMinutes,
                            isCached = true
                        )
                    }
                }
                return@withLock CricketResult.MissingApiKey(
                    message = "Live cricket scores require CRICKET_API_KEY. Showing sample match scores."
                )
            }

            // 3. Call CricketData.org endpoint cleanly without leaking the key in logs
            val baseHttpUrl = endpointBaseUrl.toHttpUrlOrNull()
                ?: return@withLock handleApiError("Invalid cricket endpoint configuration", cachedJson, elapsedMinutes)
            val url = baseHttpUrl.newBuilder()
                .addQueryParameter("apikey", apiKey)
                .addQueryParameter("offset", "0")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ShubhodayaAndroid/1.0")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.code == 429) {
                        return@withLock handleApiError(
                            errorMsg = "Cricket score quota temporarily reached. Showing sample scores.",
                            cachedJson = cachedJson,
                            elapsedMinutes = elapsedMinutes,
                            rateLimited = true
                        )
                    }
                    if (!response.isSuccessful) {
                        return@withLock handleApiError(
                            errorMsg = "Cricket service returned HTTP ${response.code}. Showing sample scores.",
                            cachedJson = cachedJson,
                            elapsedMinutes = elapsedMinutes
                        )
                    }
                    val bodyString = response.body?.string()
                        ?: return@withLock handleApiError("Empty response from cricket service", cachedJson, elapsedMinutes)
                    val json = JSONObject(bodyString)

                    if (json.optString("status") != "success") {
                        return@withLock handleApiError(
                            errorMsg = "Cricket provider could not serve live matches right now.",
                            cachedJson = cachedJson,
                            elapsedMinutes = elapsedMinutes
                        )
                    }

                    val dataArray = json.optJSONArray("data")
                    if (dataArray == null || dataArray.length() == 0) {
                        return@withLock handleApiError(
                            errorMsg = "No live matches returned by provider.",
                            cachedJson = cachedJson,
                            elapsedMinutes = elapsedMinutes
                        )
                    }

                    val matches = mutableListOf<LiveCricketMatch>()
                    for (i in 0 until dataArray.length()) {
                        val mObj = dataArray.getJSONObject(i)
                        matches.add(parseSingleMatch(mObj))
                    }

                    prefs.edit()
                        .putString("matches_json", dataArray.toString())
                        .putLong("last_fetch_time", now)
                        .apply()

                    val ordered = orderMatches(matches)
                    return@withLock CricketResult.Success(
                        matches = ordered,
                        lastUpdatedMinutesAgo = 0,
                        isCached = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cricket request failed (${e.javaClass.simpleName})")
                return@withLock handleApiError(
                    errorMsg = "Unable to reach live scores offline. Showing sample scores.",
                    cachedJson = cachedJson,
                    elapsedMinutes = elapsedMinutes
                )
            }
        }
    }

    private fun handleApiError(
        errorMsg: String,
        cachedJson: String?,
        elapsedMinutes: Long,
        rateLimited: Boolean = false
    ): CricketResult {
        if (cachedJson != null) {
            val cachedList = parseMatchesJson(cachedJson)
            if (cachedList.isNotEmpty()) {
                return CricketResult.Success(
                    matches = orderMatches(cachedList),
                    lastUpdatedMinutesAgo = elapsedMinutes,
                    isCached = true
                )
            }
        }
        return CricketResult.Error(
            message = errorMsg,
            fallbackMatches = CricketSampleData.sampleMatches,
            isRateLimited = rateLimited,
            isSampleDemo = true
        )
    }

    /**
     * Requirement: Show live matches first (team names, score, status), then upcoming and recent.
     */
    fun orderMatches(matches: List<LiveCricketMatch>): List<LiveCricketMatch> {
        val live = matches.filter { it.isLive }
        val upcoming = matches.filter { it.isUpcoming }
        val recent = matches.filter { it.isRecent }
        val others = matches.filter { !it.isLive && !it.isUpcoming && !it.isRecent }
        return live + upcoming + recent + others
    }

    private fun parseMatchesJson(jsonString: String): List<LiveCricketMatch> {
        val list = mutableListOf<LiveCricketMatch>()
        try {
            val array = JSONArray(jsonString)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(parseSingleMatch(obj))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing cached cricket matches (${e.javaClass.simpleName})")
        }
        return list
    }

    private fun parseSingleMatch(obj: JSONObject): LiveCricketMatch {
        val id = obj.optString("id")
        val name = obj.optString("name")
        val matchType = obj.optString("matchType")
        val status = obj.optString("status")
        val venue = obj.optString("venue")
        val date = obj.optString("date")
        val dateTimeGMT = obj.optString("dateTimeGMT")
        val matchStarted = obj.optBoolean("matchStarted", false)
        val matchEnded = obj.optBoolean("matchEnded", false)

        val teamsList = mutableListOf<String>()
        val teamsArr = obj.optJSONArray("teams")
        if (teamsArr != null) {
            for (t in 0 until teamsArr.length()) {
                teamsList.add(teamsArr.getString(t))
            }
        }

        val teamInfoList = mutableListOf<CricTeamInfo>()
        val teamInfoArr = obj.optJSONArray("teamInfo")
        if (teamInfoArr != null) {
            for (ti in 0 until teamInfoArr.length()) {
                val tObj = teamInfoArr.getJSONObject(ti)
                teamInfoList.add(
                    CricTeamInfo(
                        name = tObj.optString("name"),
                        shortname = tObj.optString("shortname"),
                        img = tObj.optString("img")
                    )
                )
            }
        }

        val scoresList = mutableListOf<CricScore>()
        val scoreArr = obj.optJSONArray("score")
        if (scoreArr != null) {
            for (s in 0 until scoreArr.length()) {
                val sObj = scoreArr.getJSONObject(s)
                scoresList.add(
                    CricScore(
                        r = sObj.optInt("r", 0),
                        w = sObj.optInt("w", 0),
                        o = sObj.optDouble("o", 0.0),
                        inning = sObj.optString("inning")
                    )
                )
            }
        }

        return LiveCricketMatch(
            id = id,
            name = name,
            matchType = matchType,
            status = status,
            venue = venue,
            date = date,
            dateTimeGMT = dateTimeGMT,
            teams = teamsList,
            teamInfo = teamInfoList,
            score = scoresList,
            matchStarted = matchStarted,
            matchEnded = matchEnded,
            tournament = matchType.uppercase()
        )
    }

    companion object {
        private const val TAG = "CricketRepository"
        private const val PLACEHOLDER_KEY = "MY_CRICKET_API_KEY"
        private const val DEFAULT_ENDPOINT = "https://api.cricapi.com/v1/currentMatches"

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }
}
