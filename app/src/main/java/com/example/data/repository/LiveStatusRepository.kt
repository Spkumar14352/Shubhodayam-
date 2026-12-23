package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

enum class ChannelCheckState {
    LIVE,
    OFFLINE,
    UNAVAILABLE
}

data class LiveStatus(
    val channelId: String,
    val isLive: Boolean,
    val videoId: String?,
    val title: String?,
    val thumbnail: String?,
    val state: ChannelCheckState = if (isLive) ChannelCheckState.LIVE else ChannelCheckState.OFFLINE,
    val checkedAtMs: Long? = null
)

enum class LiveFailureReason {
    NOT_CONFIGURED,
    AUTH_EXPIRED,
    FORBIDDEN,
    RATE_LIMITED,
    NETWORK_ERROR,
    SERVER_ERROR,
    INVALID_RESPONSE
}

sealed interface LiveStatusResult {
    data class Success(
        val statuses: Map<String, LiveStatus>,
        val fetchedAtMs: Long,
        val isStale: Boolean = false
    ) : LiveStatusResult

    data class Failure(
        val reason: LiveFailureReason,
        val httpCode: Int? = null
    ) : LiveStatusResult
}

/** Where live status comes from. */
enum class LiveSource {
    /** Our Supabase "live-status" function, which keeps the YouTube key off the device. */
    SERVER,

    /** The YouTube Data API, called directly with debug-only YOUTUBE_API_KEY. */
    YOUTUBE_API,

    /** Nothing configured: channels are listed with a "Watch on YouTube" button. */
    NONE
}

interface LiveStatusSource {
    val source: LiveSource

    /** Every channel at once (SERVER only). Null when the check failed. */
    suspend fun fetchAll(): Map<String, LiveStatus>?

    /** Detailed SERVER fetch preserving freshness, HTTP status codes, and auth/network failure reasons. */
    suspend fun fetchAllResult(): LiveStatusResult {
        if (source == LiveSource.NONE) return LiveStatusResult.Failure(LiveFailureReason.NOT_CONFIGURED)
        val map = fetchAll() ?: return LiveStatusResult.Failure(LiveFailureReason.SERVER_ERROR)
        return LiveStatusResult.Success(map, fetchedAtMs = System.currentTimeMillis(), isStale = false)
    }

    /** One channel (YOUTUBE_API only). Null when the check failed. */
    suspend fun fetchChannel(channelId: String): LiveStatus?

    /** Detailed YOUTUBE_API fetch preserving HTTP status codes and auth/network failure reasons. */
    suspend fun fetchChannelResult(channelId: String): LiveStatusResult {
        if (source == LiveSource.NONE) return LiveStatusResult.Failure(LiveFailureReason.NOT_CONFIGURED)
        val status = fetchChannel(channelId) ?: return LiveStatusResult.Failure(LiveFailureReason.SERVER_ERROR)
        return LiveStatusResult.Success(mapOf(channelId to status), fetchedAtMs = System.currentTimeMillis(), isStale = false)
    }
}

private sealed interface HttpFetchResult {
    data class Ok(val body: String, val fetchedAtMs: Long?, val cacheHeader: String?) : HttpFetchResult
    data class Err(val reason: LiveFailureReason, val httpCode: Int? = null) : HttpFetchResult
}

/** Network calls run on Dispatchers.IO and never throw: any failure is logged (sanitized) and returned typed. */
class LiveStatusRepository(
    serverUrl: String = BuildConfig.LIVE_STATUS_URL,
    apiKey: String = BuildConfig.YOUTUBE_API_KEY,
    private val client: OkHttpClient = defaultClient,
    private val authHeadersProvider: suspend () -> ProxyAuthHeaders? = {
        SupabaseSessionProvider.defaultAuthHeaders()
    },
    private val authRefreshProvider: suspend () -> ProxyAuthHeaders? = {
        SupabaseSessionProvider.defaultAuthHeaders(forceRefresh = true)
    },
    private val backendAuthConfiguredProvider: () -> Boolean = {
        SupabaseSessionProvider.isDefaultConfigured()
    },
    private val nowMs: () -> Long = System::currentTimeMillis,
    isDebugBuild: Boolean = BuildConfig.DEBUG
) : LiveStatusSource {
    private val serverHttpUrl: HttpUrl? = BackendConfigValidator.validateFunctionUrl(
        serverUrl,
        BackendConfigValidator.PATH_LIVE_STATUS
    ).also {
        val cleaned = BackendConfigValidator.clean(serverUrl)
        if (cleaned.isNotEmpty() && !BackendConfigValidator.isPlaceholder(cleaned) && it == null) {
            runCatching { Log.w(TAG, "LIVE_STATUS_URL rejected: must be approved HTTPS Supabase endpoint") }
        }
    }
    private val key: String = if (isDebugBuild) {
        apiKey.trim().takeIf { it.isNotEmpty() && it != PLACEHOLDER_KEY }.orEmpty()
    } else {
        ""
    }

    override val source: LiveSource = when {
        serverHttpUrl != null -> LiveSource.SERVER
        key.isNotEmpty() -> LiveSource.YOUTUBE_API
        else -> LiveSource.NONE
    }

    override suspend fun fetchAll(): Map<String, LiveStatus>? =
        (fetchAllResult() as? LiveStatusResult.Success)?.statuses

    override suspend fun fetchAllResult(): LiveStatusResult {
        val url = serverHttpUrl ?: return LiveStatusResult.Failure(LiveFailureReason.NOT_CONFIGURED)
        if (!backendAuthConfiguredProvider()) {
            // URL alone without SUPABASE_URL + SUPABASE_ANON_KEY cannot authenticate to the proxy.
            val injected = authHeadersProvider()
            if (injected == null) {
                runCatching { Log.w(TAG, "Supabase auth configuration missing for live-status proxy") }
                return LiveStatusResult.Failure(LiveFailureReason.NOT_CONFIGURED)
            }
            return executeServerRequest(url, injected, allowRetryAfter401 = false)
        }
        val authHeaders = authHeadersProvider() ?: run {
            runCatching { Log.w(TAG, "Unable to obtain Supabase auth session for live-status proxy") }
            return LiveStatusResult.Failure(LiveFailureReason.AUTH_EXPIRED, httpCode = 401)
        }
        return executeServerRequest(url, authHeaders, allowRetryAfter401 = true)
    }

    private suspend fun executeServerRequest(
        url: HttpUrl,
        authHeaders: ProxyAuthHeaders,
        allowRetryAfter401: Boolean
    ): LiveStatusResult = withContext(Dispatchers.IO) {
        when (val first = executeGet(url, "live-status server", authHeaders)) {
            is HttpFetchResult.Ok -> parseServerResult(first)
            is HttpFetchResult.Err -> {
                if (first.httpCode == 401 && allowRetryAfter401) {
                    val refreshed = authRefreshProvider()
                    if (refreshed != null) {
                        return@withContext when (val retry = executeGet(url, "live-status server (retry)", refreshed)) {
                            is HttpFetchResult.Ok -> parseServerResult(retry)
                            is HttpFetchResult.Err -> LiveStatusResult.Failure(retry.reason, retry.httpCode)
                        }
                    }
                }
                LiveStatusResult.Failure(first.reason, first.httpCode)
            }
        }
    }

    private fun parseServerResult(ok: HttpFetchResult.Ok): LiveStatusResult {
        val parsed = parseServer(ok.body) ?: return LiveStatusResult.Failure(LiveFailureReason.INVALID_RESPONSE)
        val fetchedAt = ok.fetchedAtMs ?: parsed.values.mapNotNull { it.checkedAtMs }.maxOrNull() ?: nowMs()
        val cacheAgeMs = (nowMs() - fetchedAt).coerceAtLeast(0L)
        val isStale = ok.cacheHeader.equals("STALE", ignoreCase = true) || cacheAgeMs > MAX_FRESH_CACHE_MS
        return LiveStatusResult.Success(
            statuses = parsed,
            fetchedAtMs = fetchedAt,
            isStale = isStale
        )
    }

    override suspend fun fetchChannel(channelId: String): LiveStatus? =
        (fetchChannelResult(channelId) as? LiveStatusResult.Success)?.statuses?.get(channelId)

    override suspend fun fetchChannelResult(channelId: String): LiveStatusResult {
        if (key.isEmpty()) return LiveStatusResult.Failure(LiveFailureReason.NOT_CONFIGURED)
        if (!CHANNEL_ID.matches(channelId)) return LiveStatusResult.Failure(LiveFailureReason.NOT_CONFIGURED)
        return withContext(Dispatchers.IO) {
            when (val res = executeGet(youTubeSearchUrl(channelId, key), "YouTube API")) {
                is HttpFetchResult.Ok -> {
                    val parsed = parseYouTubeSearch(res.body, channelId)
                        ?: return@withContext LiveStatusResult.Failure(LiveFailureReason.INVALID_RESPONSE)
                    LiveStatusResult.Success(
                        statuses = mapOf(channelId to parsed),
                        fetchedAtMs = nowMs(),
                        isStale = false
                    )
                }
                is HttpFetchResult.Err -> LiveStatusResult.Failure(res.reason, res.httpCode)
            }
        }
    }

    private fun executeGet(url: HttpUrl, what: String, authHeaders: ProxyAuthHeaders? = null): HttpFetchResult {
        return try {
            val request = Request.Builder()
                .url(url)
                .apply {
                    if (authHeaders != null) {
                        header("Authorization", "Bearer ${authHeaders.bearerJwt}")
                        authHeaders.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) }
                    }
                }
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val fetchedHeader = response.header("X-Fetched-At")
                    val fetchedAtMs = fetchedHeader?.let { parseIsoMillis(it) }
                    HttpFetchResult.Ok(
                        body = body,
                        fetchedAtMs = fetchedAtMs,
                        cacheHeader = response.header("X-Cache")
                    )
                } else {
                    // Never log URLs or tokens (YouTube URLs contain the debug API key).
                    runCatching { Log.w(TAG, "$what returned HTTP ${response.code}") }
                    val reason = when (response.code) {
                        401 -> LiveFailureReason.AUTH_EXPIRED
                        403 -> LiveFailureReason.FORBIDDEN
                        429 -> LiveFailureReason.RATE_LIMITED
                        503 -> LiveFailureReason.NOT_CONFIGURED
                        else -> LiveFailureReason.SERVER_ERROR
                    }
                    HttpFetchResult.Err(reason, httpCode = response.code)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            runCatching { Log.w(TAG, "$what network error: ${e.javaClass.simpleName}") }
            HttpFetchResult.Err(LiveFailureReason.NETWORK_ERROR)
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "$what request failed: ${e.javaClass.simpleName}") }
            HttpFetchResult.Err(LiveFailureReason.SERVER_ERROR)
        }
    }

    companion object {
        private const val TAG = "LiveStatusRepository"
        private const val PLACEHOLDER_KEY = "MY_YOUTUBE_API_KEY"
        const val MAX_FRESH_CACHE_MS = 15 * 60 * 1000L
        val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{22}")

        private val defaultClient: OkHttpClient by lazy {
            BackendConfigValidator.createNoRedirectClient(connectTimeoutSec = 10L, readTimeoutSec = 20L)
        }

        internal fun parseIsoMillis(raw: String): Long? =
            runCatching { Instant.parse(raw.trim()).toEpochMilli() }.getOrNull()

        /** search.list costs 100 quota units, so direct debug checks query one channel at a time. */
        internal fun youTubeSearchUrl(channelId: String, key: String): HttpUrl = HttpUrl.Builder()
            .scheme("https")
            .host("www.googleapis.com")
            .addPathSegments("youtube/v3/search")
            .addQueryParameter("part", "snippet")
            .addQueryParameter("channelId", channelId)
            .addQueryParameter("eventType", "live")
            .addQueryParameter("type", "video")
            .addQueryParameter("maxResults", "1")
            .addQueryParameter("key", key)
            .build()

        /**
         * Our server's JSON array. Returns null for anything that isn't the expected shape (an error object,
         * HTML, junk). Bad items are skipped; invalid video IDs cannot produce isLive=true; status="unavailable"
         * is preserved rather than coerced to confirmed offline.
         */
        internal fun parseServer(body: String): Map<String, LiveStatus>? = try {
            val array = JSONArray(body)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val channelId = item.optString("channelId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val videoId = item.stringOrNull("videoId")?.takeIf(VIDEO_ID::matches)
                val statusRaw = item.stringOrNull("status")?.lowercase()
                val checkedAtMs = item.stringOrNull("checkedAt")?.let(::parseIsoMillis)
                val isLive = item.optBoolean("isLive") && videoId != null && statusRaw != "unavailable"
                val checkState = when {
                    statusRaw == "unavailable" -> ChannelCheckState.UNAVAILABLE
                    isLive -> ChannelCheckState.LIVE
                    else -> ChannelCheckState.OFFLINE
                }
                channelId to LiveStatus(
                    channelId = channelId,
                    isLive = isLive,
                    videoId = if (isLive) videoId else null,
                    title = item.stringOrNull("title"),
                    thumbnail = item.stringOrNull("thumbnail"),
                    state = checkState,
                    checkedAtMs = checkedAtMs
                )
            }.toMap()
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Unexpected live-status response (${e.javaClass.simpleName})") }
            null
        }

        /** A YouTube search.list response. Null for an API error or unexpected JSON; empty items means not live. */
        internal fun parseYouTubeSearch(body: String, channelId: String): LiveStatus? = try {
            val root = JSONObject(body)
            val error = root.optJSONObject("error")
            when {
                error != null -> {
                    runCatching { Log.w(TAG, "YouTube API error ${error.optInt("code")}") }
                    null
                }
                !root.has("items") -> {
                    runCatching { Log.w(TAG, "YouTube API response has no items") }
                    null
                }
                else -> {
                    val item = root.optJSONArray("items")?.optJSONObject(0)
                    val videoId = item?.optJSONObject("id")?.stringOrNull("videoId")?.takeIf(VIDEO_ID::matches)
                    val snippet = item?.optJSONObject("snippet")
                    LiveStatus(
                        channelId = channelId,
                        isLive = videoId != null,
                        videoId = videoId,
                        title = snippet?.stringOrNull("title"),
                        thumbnail = snippet?.optJSONObject("thumbnails")?.optJSONObject("high")?.stringOrNull("url"),
                        state = if (videoId != null) ChannelCheckState.LIVE else ChannelCheckState.OFFLINE
                    )
                }
            }
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Unexpected YouTube API response (${e.javaClass.simpleName})") }
            null
        }

        private fun JSONObject.stringOrNull(name: String): String? =
            if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }
    }
}
