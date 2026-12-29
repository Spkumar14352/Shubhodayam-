package com.example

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
import com.example.screens.LiveTvTab
import com.example.screens.LiveTvUiState
import com.example.screens.LiveTvViewModel
import com.example.screens.YouTubeLinks
import com.example.screens.isAllowedYouTubeEmbedHost
import com.example.screens.isEmbedRestrictionError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
import java.net.SocketTimeoutException

private const val TEST_LIVE_URL = "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status"

private fun mockClient(
    statusCode: Int = 200,
    body: String = "[]",
    headers: Map<String, String> = emptyMap(),
    throwException: Exception? = null
): OkHttpClient = OkHttpClient.Builder()
    .addInterceptor { chain ->
        if (throwException != null) throw throwException
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(statusCode)
            .message("test")
            .apply { headers.forEach { (k, v) -> addHeader(k, v) } }
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }
    .build()

private class StubLiveSource(
    override val source: LiveSource,
    private val result: LiveStatusResult
) : LiveStatusSource {
    override suspend fun fetchAll(): Map<String, LiveStatus>? = (result as? LiveStatusResult.Success)?.statuses
    override suspend fun fetchAllResult(): LiveStatusResult = result
    override suspend fun fetchChannel(channelId: String): LiveStatus? = (result as? LiveStatusResult.Success)?.statuses?.get(channelId)
    override suspend fun fetchChannelResult(channelId: String): LiveStatusResult = result
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5A3ALiveTvRecoveryTest {
    private val bhakthi = ChannelsData.enabledChannels.first { it.id == "bhakthi_tv" }
    private val svbc = ChannelsData.enabledChannels.first { it.id == "svbc_ttd" }
    private val tv9 = ChannelsData.enabledChannels.first { it.id == "tv9_telugu" }
    private val disabledChannel = ChannelsData.allChannels.first { !it.enabled }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun enabledChannelsExcludeUnconfiguredEntries() {
        assertEquals(15, ChannelsData.allChannels.size)
        assertEquals(11, ChannelsData.enabledChannels.size)
        assertTrue(ChannelsData.enabledChannels.all { it.enabled && it.isVerified && LiveStatusRepository.CHANNEL_ID.matches(it.youtubeChannelId) })
        assertFalse(ChannelsData.enabledChannels.any { it.id == "dd_yadagiri" })
        assertFalse(ChannelsData.enabledChannels.any { it.id == "hindu_dharmam" })
        assertFalse(ChannelsData.enabledChannels.any { it.id == "gemini_comedy" })
        assertFalse(ChannelsData.enabledChannels.any { it.id == "maa_gold" })
    }

    @Test
    fun parseServerRejectsEndedScheduledPrivateAndNonLiveItems() {
        val parsed = requireNotNull(
            LiveStatusRepository.parseServer(
                """[
                  {"channelId":"${bhakthi.youtubeChannelId}","isLive":true,"status":"live","videoId":"liveVID1234","embeddable":true,"privacyStatus":"public","liveBroadcastContent":"live","actualStartTime":"2026-12-23T06:00:00Z","actualEndTime":null},
                  {"channelId":"${svbc.youtubeChannelId}","isLive":true,"status":"live","videoId":"endedVID123","embeddable":true,"privacyStatus":"public","liveBroadcastContent":"live","actualStartTime":"2026-12-23T01:00:00Z","actualEndTime":"2026-12-23T04:00:00Z"},
                  {"channelId":"${tv9.youtubeChannelId}","isLive":true,"status":"live","videoId":"schedVID123","embeddable":true,"privacyStatus":"public","liveBroadcastContent":"upcoming"},
                  {"channelId":"UC_2irx_BQR7RsBKmUV9fePQ","isLive":true,"status":"live","videoId":"privVID1234","embeddable":true,"privacyStatus":"private","liveBroadcastContent":"live"},
                  {"channelId":"UCDCMjD1XIAsCZsYHNMGVcog","isLive":true,"status":"live","videoId":"noEmbVID123","embeddable":false,"privacyStatus":"public","liveBroadcastContent":"live","errorReason":"not_embeddable"}
                ]"""
            )
        )

        assertTrue(parsed.getValue(bhakthi.youtubeChannelId).isLive)
        assertFalse(parsed.getValue(svbc.youtubeChannelId).isLive)
        assertNull(parsed.getValue(svbc.youtubeChannelId).videoId)
        assertFalse(parsed.getValue(tv9.youtubeChannelId).isLive)
        assertFalse(parsed.getValue("UC_2irx_BQR7RsBKmUV9fePQ").isLive)
        assertTrue(parsed.getValue("UCDCMjD1XIAsCZsYHNMGVcog").isLive)
        assertFalse(parsed.getValue("UCDCMjD1XIAsCZsYHNMGVcog").embeddable)
    }

    @Test
    fun repositoryMapsHttp400_403_429TimeoutAndEmptyResponse() = runBlocking {
        val auth = ProxyAuthHeaders(bearerJwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig", anonKey = "anon")
        val makeRepo = { client: OkHttpClient ->
            LiveStatusRepository(
                serverUrl = TEST_LIVE_URL,
                apiKey = "",
                client = client,
                authHeadersProvider = { auth },
                backendAuthConfiguredProvider = { true },
                nowMs = { 1_700_000_000_000L },
                isDebugBuild = false
            )
        }

        val r400 = makeRepo(mockClient(400, """{"reason":"API_KEY_INVALID"}""")).fetchAllResult() as LiveStatusResult.Failure
        assertEquals(LiveFailureReason.BAD_REQUEST, r400.reason)
        assertEquals(400, r400.httpCode)
        assertEquals("API_KEY_INVALID", r400.errorReason)

        val r403 = makeRepo(mockClient(403, """{"error":{"errors":[{"reason":"quotaExceeded"}]}}""")).fetchAllResult() as LiveStatusResult.Failure
        assertEquals(LiveFailureReason.FORBIDDEN, r403.reason)
        assertEquals(403, r403.httpCode)
        assertEquals("quotaExceeded", r403.errorReason)

        val r429 = makeRepo(mockClient(429, """{"reason":"rateLimitExceeded"}""")).fetchAllResult() as LiveStatusResult.Failure
        assertEquals(LiveFailureReason.RATE_LIMITED, r429.reason)
        assertEquals(429, r429.httpCode)

        val rTimeout = makeRepo(mockClient(throwException = SocketTimeoutException("read timeout"))).fetchAllResult() as LiveStatusResult.Failure
        assertEquals(LiveFailureReason.TIMEOUT, rTimeout.reason)

        val rEmpty = makeRepo(mockClient(200, "[]")).fetchAllResult() as LiveStatusResult.Success
        assertTrue(rEmpty.statuses.isEmpty())
    }

    @Test
    fun embeddableFalseResolvesToPlaybackRestricted() {
        val state = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(
                    channelId = bhakthi.youtubeChannelId,
                    isLive = true,
                    videoId = "liveVID1234",
                    title = "Bhakthi Live",
                    thumbnail = null,
                    state = ChannelCheckState.LIVE,
                    embeddable = false
                )
            ),
            liveCheckAvailable = true,
            fetchedAtMs = System.currentTimeMillis(),
            isStale = false
        )
        assertEquals(ChannelAvailability.PLAYBACK_RESTRICTED, LiveTvViewModel.resolveAvailability(bhakthi, state))
    }

    @Test
    fun liveNowTabFiltersStrictlyVerifiedActiveBroadcastsAndExcludesStaleOfflineAndDisabled() {
        val now = 1_700_000_000_000L
        val freshState = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(bhakthi.youtubeChannelId, true, "liveVID1234", "Live", null, ChannelCheckState.LIVE, now),
                svbc.youtubeChannelId to LiveStatus(svbc.youtubeChannelId, false, null, null, null, ChannelCheckState.OFFLINE, now),
                tv9.youtubeChannelId to LiveStatus(tv9.youtubeChannelId, false, null, null, null, ChannelCheckState.UNAVAILABLE, now)
            ),
            liveCheckAvailable = true,
            fetchedAtMs = now,
            isStale = false
        )

        val liveNow = LiveTvViewModel.filterChannels(
            channels = ChannelsData.allChannels,
            tab = LiveTvTab.LIVE_NOW,
            category = "ALL",
            query = "",
            favoriteChannelIds = emptySet(),
            uiState = freshState
        )
        assertEquals(listOf(bhakthi.id), liveNow.map { it.id })
        assertEquals(1, LiveTvViewModel.liveCount(ChannelsData.allChannels, freshState))

        // Stale cache MUST return 0 live channels and empty Live Now tab.
        val staleState = freshState.copy(isStale = true)
        assertTrue(
            LiveTvViewModel.filterChannels(
                channels = ChannelsData.allChannels,
                tab = LiveTvTab.LIVE_NOW,
                category = "ALL",
                query = "",
                favoriteChannelIds = emptySet(),
                uiState = staleState
            ).isEmpty()
        )
        assertEquals(0, LiveTvViewModel.liveCount(ChannelsData.allChannels, staleState))
        assertEquals(ChannelAvailability.NOT_CONFIGURED, LiveTvViewModel.resolveAvailability(disabledChannel, freshState))
    }

    @Test
    fun allChannelsFavoritesSearchAndCategoryFilteringWork() {
        val state = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(bhakthi.youtubeChannelId, false, null, null, null, ChannelCheckState.OFFLINE),
                svbc.youtubeChannelId to LiveStatus(svbc.youtubeChannelId, true, "svbcLIVE123", "Live", null, ChannelCheckState.LIVE)
            ),
            liveCheckAvailable = true,
            fetchedAtMs = System.currentTimeMillis(),
            isStale = false
        )

        val all = LiveTvViewModel.filterChannels(ChannelsData.allChannels, LiveTvTab.ALL_CHANNELS, "ALL", "", emptySet(), state)
        assertEquals(11, all.size)
        assertEquals(svbc.id, all.first().id)

        val favs = LiveTvViewModel.filterChannels(ChannelsData.allChannels, LiveTvTab.FAVORITES, "ALL", "", setOf(bhakthi.id, disabledChannel.id), state)
        assertEquals(listOf(bhakthi.id), favs.map { it.id })

        val teluguSearch = LiveTvViewModel.filterChannels(ChannelsData.allChannels, LiveTvTab.ALL_CHANNELS, "ALL", "భక్తి", emptySet(), state)
        assertEquals(listOf(bhakthi.id), teluguSearch.map { it.id })

        val newsOnly = LiveTvViewModel.filterChannels(ChannelsData.allChannels, LiveTvTab.ALL_CHANNELS, "Telugu News", "", emptySet(), state)
        assertTrue(newsOnly.isNotEmpty() && newsOnly.all { it.category == "Telugu News" })
    }

    @Test
    fun embedHostsRestrictionsAndExternalFallbackLinksAreSafe() {
        assertTrue(isAllowedYouTubeEmbedHost("www.youtube.com"))
        assertTrue(isAllowedYouTubeEmbedHost("www.youtube-nocookie.com"))
        assertTrue(isAllowedYouTubeEmbedHost("r1.sn-example.googlevideo.com"))
        assertFalse(isAllowedYouTubeEmbedHost("evil.example.com"))
        assertFalse(isAllowedYouTubeEmbedHost("youtube.com.evil.example"))

        assertTrue(isEmbedRestrictionError("ERROR_101"))
        assertTrue(isEmbedRestrictionError("ERROR_150"))
        assertFalse(isEmbedRestrictionError("ERROR_152"))
        assertFalse(isEmbedRestrictionError("ERROR_153"))

        assertEquals("https://www.youtube.com/watch?v=liveVID1234", YouTubeLinks.fallbackFor(bhakthi, "liveVID1234"))
        assertEquals("https://www.youtube.com/channel/${bhakthi.youtubeChannelId}/live", YouTubeLinks.fallbackFor(bhakthi, null))
        assertTrue(YouTubeLinks.fallbackFor(disabledChannel, "invalid").contains("results?search_query="))
    }

    @Test
    fun refreshClearsRefreshingFlagAndUpdatesErrorState() {
        val vm = LiveTvViewModel(StubLiveSource(LiveSource.SERVER, LiveStatusResult.Failure(LiveFailureReason.TIMEOUT)))
        vm.refresh(bhakthi)
        assertFalse(vm.isRefreshing.value)
        assertEquals(LiveFailureReason.TIMEOUT, (vm.state.value as LiveTvUiState.Error).reason)
        assertEquals(ChannelAvailability.NETWORK_ERROR, vm.resolveAvailability(bhakthi))
    }
}
