package com.example.phase5a

import com.example.data.model.Channel
import com.example.data.model.ChannelsData
import com.example.data.repository.ChannelCheckState
import com.example.data.repository.LiveFailureReason
import com.example.data.repository.LiveSource
import com.example.data.repository.LiveStatus
import com.example.data.repository.LiveStatusRepository
import com.example.data.repository.LiveStatusResult
import com.example.data.repository.LiveStatusSource
import com.example.data.repository.ProxyAuthHeaders
import com.example.screens.ChannelAvailability
import com.example.screens.LiveTvUiState
import com.example.screens.LiveTvViewModel
import com.example.screens.YouTubeLinks
import com.example.screens.isEmbedRestrictionError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

private class StubLiveSource(
    override val source: LiveSource,
    private val resultProvider: () -> LiveStatusResult
) : LiveStatusSource {
    override suspend fun fetchAll(): Map<String, LiveStatus>? =
        (resultProvider() as? LiveStatusResult.Success)?.statuses

    override suspend fun fetchAllResult(): LiveStatusResult = resultProvider()

    override suspend fun fetchChannel(channelId: String): LiveStatus? = null
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5ALiveTvAddendumTest {
    private val bhakthi = ChannelsData.allChannels.first { it.id == "bhakthi_tv" }
    private val other = Channel("other_ch", "Other Channel", "ఇతర ఛానల్", "Devotional", "UCS2Y83GD-fc7qqgNW5uj41g")
    private val noId = ChannelsData.allChannels.first { it.youtubeChannelId.isBlank() }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun mockClient(handler: (okhttp3.Request) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()

    private fun jsonResponse(
        request: okhttp3.Request,
        code: Int,
        body: String,
        headers: Map<String, String> = emptyMap()
    ): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code in 200..299) "OK" else "Error")
        .body(body.toResponseBody("application/json".toMediaType()))
        .apply { headers.forEach { (k, v) -> header(k, v) } }
        .build()

    @Test
    fun neverMarksChannelLiveSolelyFromYoutubeChannelId() {
        assertEquals(
            ChannelAvailability.CHECKING,
            LiveTvViewModel.resolveAvailability(bhakthi, LiveTvUiState.Loading)
        )
        assertEquals(
            ChannelAvailability.NOT_CONFIGURED,
            LiveTvViewModel.resolveAvailability(bhakthi, LiveTvUiState.Error(LiveFailureReason.NOT_CONFIGURED))
        )
        assertEquals(
            ChannelAvailability.NETWORK_ERROR,
            LiveTvViewModel.resolveAvailability(bhakthi, LiveTvUiState.Error(LiveFailureReason.NETWORK_ERROR))
        )
        assertEquals(
            ChannelAvailability.STATUS_UNAVAILABLE,
            LiveTvViewModel.resolveAvailability(bhakthi, LiveTvUiState.Error(LiveFailureReason.SERVER_ERROR))
        )
    }

    @Test
    fun channelWithoutValidIdIsAlwaysNotConfigured() {
        val state = LiveTvUiState.Success(
            statuses = emptyMap(),
            liveCheckAvailable = true
        )
        assertEquals(ChannelAvailability.NOT_CONFIGURED, LiveTvViewModel.resolveAvailability(noId, state))
    }

    @Test
    fun omittedChannelAndUnavailableStatusAreNeverMarkedOffline() {
        val now = 1_700_000_000_000L
        val state = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(
                    channelId = bhakthi.youtubeChannelId,
                    isLive = false,
                    videoId = null,
                    title = null,
                    thumbnail = null,
                    state = ChannelCheckState.UNAVAILABLE
                )
            ),
            liveCheckAvailable = true,
            fetchedAtMs = now,
            isStale = false
        )
        assertEquals(ChannelAvailability.STATUS_UNAVAILABLE, LiveTvViewModel.resolveAvailability(bhakthi, state))
        assertEquals(ChannelAvailability.STATUS_UNAVAILABLE, LiveTvViewModel.resolveAvailability(other, state))
    }

    @Test
    fun staleCachePreventsLiveBadgeAndOfflineAssumption() {
        val state = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(
                    channelId = bhakthi.youtubeChannelId,
                    isLive = true,
                    videoId = "abcDEF12345",
                    title = "Morning",
                    thumbnail = null,
                    state = ChannelCheckState.LIVE
                )
            ),
            liveCheckAvailable = true,
            fetchedAtMs = 1000L,
            isStale = true
        )
        assertEquals(ChannelAvailability.STATUS_UNAVAILABLE, LiveTvViewModel.resolveAvailability(bhakthi, state))
    }

    @Test
    fun invalidOrMissingVideoIdCannotProduceLiveState() {
        val parsed = requireNotNull(
            LiveStatusRepository.parseServer(
                """[
                  {"channelId":"${bhakthi.youtubeChannelId}","isLive":true,"videoId":"bad","status":"live"},
                  {"channelId":"${other.youtubeChannelId}","isLive":true,"videoId":null,"status":"live"},
                  {"channelId":"UCunavailable000000000000","isLive":false,"videoId":null,"status":"unavailable"}
                ]"""
            )
        )
        assertFalse(parsed.getValue(bhakthi.youtubeChannelId).isLive)
        assertNull(parsed.getValue(bhakthi.youtubeChannelId).videoId)
        assertFalse(parsed.getValue(other.youtubeChannelId).isLive)
        assertEquals(ChannelCheckState.UNAVAILABLE, parsed.getValue("UCunavailable000000000000").state)
    }

    @Test
    fun http401RetriesOnceWithRefreshedSessionAndSucceeds() = runBlocking {
        val calls = AtomicInteger(0)
        val now = 1_760_000_000_000L
        val client = mockClient { req ->
            val n = calls.incrementAndGet()
            if (n == 1) {
                jsonResponse(req, 401, """{"error":"expired"}""")
            } else {
                assertEquals("Bearer fresh-jwt", req.header("Authorization"))
                jsonResponse(
                    req,
                    200,
                    """[{"channelId":"${bhakthi.youtubeChannelId}","isLive":true,"videoId":"abcDEF12345","status":"live","title":"Live"}]""",
                    headers = mapOf("X-Fetched-At" to Instant.ofEpochMilli(now).toString(), "X-Cache" to "FRESH")
                )
            }
        }
        val repo = LiveStatusRepository(
            serverUrl = "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status",
            apiKey = "",
            client = client,
            authHeadersProvider = { ProxyAuthHeaders("expired-jwt", "anon") },
            authRefreshProvider = { ProxyAuthHeaders("fresh-jwt", "anon") },
            backendAuthConfiguredProvider = { true },
            nowMs = { now },
            isDebugBuild = false
        )

        val result = repo.fetchAllResult() as LiveStatusResult.Success
        assertEquals(2, calls.get())
        assertFalse(result.isStale)
        assertTrue(result.statuses.getValue(bhakthi.youtubeChannelId).isLive)
    }

    @Test
    fun http403And429AndNetworkErrorMapToDistinctReasons() = runBlocking {
        val cases = listOf(
            403 to LiveFailureReason.FORBIDDEN,
            429 to LiveFailureReason.RATE_LIMITED,
            503 to LiveFailureReason.NOT_CONFIGURED,
            500 to LiveFailureReason.SERVER_ERROR
        )
        for ((code, expected) in cases) {
            val repo = LiveStatusRepository(
                serverUrl = "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status",
                apiKey = "",
                client = mockClient { jsonResponse(it, code, """{"error":"fail"}""") },
                authHeadersProvider = { ProxyAuthHeaders("jwt", "anon") },
                authRefreshProvider = { null },
                backendAuthConfiguredProvider = { true },
                isDebugBuild = false
            )
            val result = repo.fetchAllResult() as LiveStatusResult.Failure
            assertEquals(expected, result.reason)
            assertEquals(code, result.httpCode)
        }

        val networkRepo = LiveStatusRepository(
            serverUrl = "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status",
            apiKey = "",
            client = mockClient { throw IOException("offline") },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "anon") },
            authRefreshProvider = { null },
            backendAuthConfiguredProvider = { true },
            isDebugBuild = false
        )
        val networkResult = networkRepo.fetchAllResult() as LiveStatusResult.Failure
        assertEquals(LiveFailureReason.NETWORK_ERROR, networkResult.reason)
    }

    @Test
    fun xCacheStaleHeaderMarksResultStale() = runBlocking {
        val now = 1_760_000_000_000L
        val repo = LiveStatusRepository(
            serverUrl = "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status",
            apiKey = "",
            client = mockClient { req ->
                jsonResponse(
                    req,
                    200,
                    """[{"channelId":"${bhakthi.youtubeChannelId}","isLive":true,"videoId":"abcDEF12345","status":"live"}]""",
                    headers = mapOf("X-Cache" to "STALE", "X-Fetched-At" to Instant.ofEpochMilli(now - 60_000L).toString())
                )
            },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "anon") },
            backendAuthConfiguredProvider = { true },
            nowMs = { now },
            isDebugBuild = false
        )
        val result = repo.fetchAllResult() as LiveStatusResult.Success
        assertTrue(result.isStale)
    }

    @Test
    fun missingBackendAuthReturnsNotConfiguredWithoutNetworkCall() = runBlocking {
        val calls = AtomicInteger(0)
        val repo = LiveStatusRepository(
            serverUrl = "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status",
            apiKey = "",
            client = mockClient {
                calls.incrementAndGet()
                jsonResponse(it, 200, "[]")
            },
            authHeadersProvider = { null },
            backendAuthConfiguredProvider = { false },
            isDebugBuild = false
        )
        val result = repo.fetchAllResult() as LiveStatusResult.Failure
        assertEquals(LiveFailureReason.NOT_CONFIGURED, result.reason)
        assertEquals(0, calls.get())
    }

    @Test
    fun embedRestrictionsMarkAndClearRestrictedWithYouTubeFallback() {
        assertTrue(isEmbedRestrictionError("VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER"))
        assertFalse(isEmbedRestrictionError("REQUEST_MISSING_HTTP_REFERER"))
        assertFalse(isEmbedRestrictionError("HTML_5_PLAYER"))
        assertFalse(isEmbedRestrictionError("RENDERER_GONE"))
        assertFalse(isEmbedRestrictionError("VIDEO_NOT_FOUND"))

        val vm = LiveTvViewModel(
            StubLiveSource(LiveSource.SERVER) {
                LiveStatusResult.Success(
                    statuses = mapOf(
                        bhakthi.youtubeChannelId to LiveStatus(
                            bhakthi.youtubeChannelId,
                            true,
                            "abcDEF12345",
                            "Live",
                            null
                        )
                    ),
                    fetchedAtMs = System.currentTimeMillis(),
                    isStale = false
                )
            }
        )
        vm.onChannelShown(bhakthi)
        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(bhakthi))

        vm.markPlaybackRestricted(bhakthi.id)
        assertEquals(ChannelAvailability.PLAYBACK_RESTRICTED, vm.resolveAvailability(bhakthi))
        assertEquals("https://www.youtube.com/watch?v=abcDEF12345", YouTubeLinks.watch("abcDEF12345"))

        vm.clearPlaybackRestricted(bhakthi.id)
        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(bhakthi))
    }
}
