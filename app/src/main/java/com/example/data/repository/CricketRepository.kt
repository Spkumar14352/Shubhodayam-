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
    private val endpointBaseUrl: String = DEFAULT_ENDPOINT,
    private val proxyUrlProvider: () -> String = {
        runCatching { BuildConfig.CRICKET_PROXY_URL }.getOrDefault("")
    },
    private val authHeadersProvider: suspend () -> ProxyAuthHeaders? = {
        SupabaseSessionProvider.defaultAuthHeaders()
    },
    private val isDebugBuild: Boolean = BuildConfig.DEBUG
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("shubhodaya_cricket_cache", Context.MODE_PRIVATE)
    private val requestMutex = Mutex()
    private val cacheDurationMs = 5 * 60 * 1000L // 5 minutes cache to stay within free daily quota

    suspend fun getCurrentMatches(forceRefresh: Boolean = false): CricketResult = withContext(Dispatchers.IO) {
        requestMutex.withLock {
            val rawProxyUrl = proxyUrlProvider()
            val proxyHttpUrl = BackendConfigValidator.validateFunctionUrl(
                rawProxyUrl,
                BackendConfigValidator.PATH_CRICKET_PROXY
            )
            val cleanedProxy = BackendConfigValidator.clean(rawProxyUrl)
            if (cleanedProxy.isNotEmpty() && !BackendConfigValidator.isPlaceholder(cleanedProxy) && proxyHttpUrl == null) {
                runCatching { Log.w(TAG, "CRICKET_PROXY_URL rejected: must be approved HTTPS Supabase endpoint") }
            }

            val rawKey = apiKeyProvider().trim()
            val debugDirectApiKey = if (isDebugBuild && rawKey != PLACEHOLDER_KEY && rawKey.isNotEmpty()) rawKey else ""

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

            // 2. Obtain per-user auth headers if proxy is configured; fallback gracefully offline when absent
            val authHeaders = if (proxyHttpUrl != null) authHeadersProvider() else null
            if (proxyHttpUrl != null && authHeaders == null && debugDirectApiKey.isBlank()) {
                return@withLock missingConfigOrCache(cachedJson, elapsedMinutes)
            }
            if (proxyHttpUrl == null && debugDirectApiKey.isBlank()) {
                return@withLock missingConfigOrCache(cachedJson, elapsedMinutes)
            }

            // 3. Build request: prefer HTTPS backend proxy with bearer JWT; debug-only direct fallback otherwise
            val requestBuilder = if (proxyHttpUrl != null && authHeaders != null) {
                Request.Builder()
                    .url(proxyHttpUrl)
                    .header("User-Agent", "ShubhodayaAndroid/1.0")
                    .header("Authorization", "Bearer ${authHeaders.bearerJwt}")
                    .apply {
                        authHeaders.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) }
                    }
            } else {
                val baseHttpUrl = endpointBaseUrl.toHttpUrlOrNull()
                    ?: return@withLock handleApiError("Invalid cricket endpoint configuration", cachedJson, elapsedMinutes)
                val url = baseHttpUrl.newBuilder()
                    .addQueryParameter("apikey", debugDirectApiKey)
                    .addQueryParameter("offset", "0")
                    .build()
                Request.Builder()
                    .url(url)
                    .header("User-Agent", "ShubhodayaAndroid/1.0")
            }

            try {
                client.newCall(requestBuilder.build()).execute().use { response ->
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

    private fun missingConfigOrCache(
        cachedJson: String?,
        elapsedMinutes: Long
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
        return CricketResult.MissingApiKey(
            message = "Live cricket scores require backend proxy configuration. Showing sample match scores."
        )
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

    fun getLastFetchTimeMillis(): Long = prefs.getLong("last_fetch_time", 0L)

    /**
     * Returns verified cached matches alongside the epoch ms when they were fetched,
     * or null when no real feed data has been cached. Never returns sample/demo matches.
     */
    fun getCachedMatchesSnapshot(): Pair<List<LiveCricketMatch>, Long>? {
        val cachedJson = prefs.getString("matches_json", null) ?: return null
        val fetchTime = prefs.getLong("last_fetch_time", 0L)
        if (fetchTime <= 0L) return null
        val parsed = parseMatchesJson(cachedJson)
        if (parsed.isEmpty()) return null
        return orderMatches(parsed) to fetchTime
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
            BackendConfigValidator.createNoRedirectClient(connectTimeoutSec = 10L, readTimeoutSec = 12L)
        }
    }
}
