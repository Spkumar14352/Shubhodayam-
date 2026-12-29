package com.example

import com.example.data.model.ChannelsData
import com.example.data.model.City
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.phase4c.CalendarPanchangCache
import com.example.data.repository.ChannelCheckState
import com.example.data.repository.LiveSource
import com.example.data.repository.LiveStatus
import com.example.data.repository.LiveStatusResult
import com.example.data.repository.LiveStatusSource
import com.example.i18n.Translations
import com.example.screens.ChannelAvailability
import com.example.screens.LiveTvUiState
import com.example.screens.LiveTvViewModel
import com.example.screens.YouTubeLinks
import com.example.screens.YouTubePlaybackErrorKind
import com.example.screens.buildCompliantYouTubeOrigin
import com.example.screens.classifyYouTubePlayerError
import com.example.screens.isEmbedRestrictionError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

private class MutableLiveSource(
    override val source: LiveSource = LiveSource.SERVER,
    var nextResult: LiveStatusResult
) : LiveStatusSource {
    override suspend fun fetchAll(): Map<String, LiveStatus>? =
        (nextResult as? LiveStatusResult.Success)?.statuses

    override suspend fun fetchAllResult(): LiveStatusResult = nextResult

    override suspend fun fetchChannel(channelId: String): LiveStatus? = null
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase6A1LiveTvAndTimezoneTest {
    private val bhakthi = ChannelsData.allChannels.first { it.id == "bhakthi_tv" }
    private val tv9 = ChannelsData.allChannels.first { it.id == "tv9_telugu" }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun errorClassificationMatchesYouTubeIFrameAndLibrary13Contract() {
        // Broadcaster embedding restrictions ONLY (101 / 150)
        assertEquals(
            YouTubePlaybackErrorKind.EMBED_RESTRICTED,
            classifyYouTubePlayerError("VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER")
        )
        assertEquals(YouTubePlaybackErrorKind.EMBED_RESTRICTED, classifyYouTubePlayerError("ERROR_101"))
        assertEquals(YouTubePlaybackErrorKind.EMBED_RESTRICTED, classifyYouTubePlayerError("ERROR_150"))
        assertEquals(YouTubePlaybackErrorKind.EMBED_RESTRICTED, classifyYouTubePlayerError("101"))
        assertEquals(YouTubePlaybackErrorKind.EMBED_RESTRICTED, classifyYouTubePlayerError("150"))
        assertTrue(isEmbedRestrictionError("ERROR_101"))
        assertTrue(isEmbedRestrictionError("ERROR_150"))

        // Error 153: missing HTTP Referer / client identification (NOT broadcaster restriction)
        assertEquals(
            YouTubePlaybackErrorKind.CLIENT_IDENTIFICATION_ERROR,
            classifyYouTubePlayerError("REQUEST_MISSING_HTTP_REFERER")
        )
        assertEquals(YouTubePlaybackErrorKind.CLIENT_IDENTIFICATION_ERROR, classifyYouTubePlayerError("ERROR_153"))
        assertEquals(YouTubePlaybackErrorKind.CLIENT_IDENTIFICATION_ERROR, classifyYouTubePlayerError("153"))
        assertFalse(isEmbedRestrictionError("REQUEST_MISSING_HTTP_REFERER"))
        assertFalse(isEmbedRestrictionError("ERROR_153"))

        // Error 5: HTML5 player failure
        assertEquals(YouTubePlaybackErrorKind.HTML5_PLAYER_ERROR, classifyYouTubePlayerError("HTML_5_PLAYER"))
        assertEquals(YouTubePlaybackErrorKind.HTML5_PLAYER_ERROR, classifyYouTubePlayerError("ERROR_5"))
        assertEquals(YouTubePlaybackErrorKind.HTML5_PLAYER_ERROR, classifyYouTubePlayerError("5"))
        assertFalse(isEmbedRestrictionError("HTML_5_PLAYER"))

        // Error 100: video unavailable / removed
        assertEquals(YouTubePlaybackErrorKind.VIDEO_UNAVAILABLE, classifyYouTubePlayerError("VIDEO_NOT_FOUND"))
        assertEquals(YouTubePlaybackErrorKind.VIDEO_UNAVAILABLE, classifyYouTubePlayerError("ERROR_100"))
        assertEquals(YouTubePlaybackErrorKind.VIDEO_UNAVAILABLE, classifyYouTubePlayerError("100"))
        assertFalse(isEmbedRestrictionError("VIDEO_NOT_FOUND"))

        // Error 2: invalid parameter
        assertEquals(
            YouTubePlaybackErrorKind.INVALID_PARAMETER,
            classifyYouTubePlayerError("INVALID_PARAMETER_IN_REQUEST")
        )
        assertEquals(YouTubePlaybackErrorKind.INVALID_PARAMETER, classifyYouTubePlayerError("2"))

        // Renderer crashes and unknown/undocumented errors (incl. ERROR_152) are NOT broadcaster restrictions
        assertEquals(YouTubePlaybackErrorKind.RENDERER_CRASH, classifyYouTubePlayerError("RENDERER_GONE"))
        assertFalse(isEmbedRestrictionError("RENDERER_GONE"))
        assertEquals(YouTubePlaybackErrorKind.UNKNOWN_ERROR, classifyYouTubePlayerError("ERROR_152"))
        assertFalse(isEmbedRestrictionError("ERROR_152"))
        assertEquals(YouTubePlaybackErrorKind.UNKNOWN_ERROR, classifyYouTubePlayerError("UNKNOWN"))
        assertFalse(isEmbedRestrictionError("UNKNOWN"))
        assertEquals(YouTubePlaybackErrorKind.UNKNOWN_ERROR, classifyYouTubePlayerError(""))
    }

    @Test
    fun compliantOriginUsesRealAppPackageNameAndRejectsInvalidValues() {
        assertEquals("https://com.spk.shubhodaya", buildCompliantYouTubeOrigin("com.spk.shubhodaya"))
        assertNull(buildCompliantYouTubeOrigin(""))
        assertNull(buildCompliantYouTubeOrigin("localhost"))
        assertNull(buildCompliantYouTubeOrigin("https://evil.example"))
        assertNull(buildCompliantYouTubeOrigin("com.spk.shubhodaya/evil"))
    }

    @Test
    fun restrictionIsTrackedPerVideoIdAndAutoClearsWhenNewStreamGoesLive() {
        val now = 1_760_000_000_000L
        val videoA = "streamAAA01"
        val videoB = "streamBBB02"
        val tv9Video = "tv9LIVE0001"

        val source = MutableLiveSource(
            nextResult = LiveStatusResult.Success(
                statuses = mapOf(
                    bhakthi.youtubeChannelId to LiveStatus(
                        bhakthi.youtubeChannelId,
                        isLive = true,
                        videoId = videoA,
                        title = "Stream A",
                        thumbnail = null,
                        state = ChannelCheckState.LIVE,
                        embeddable = true
                    ),
                    tv9.youtubeChannelId to LiveStatus(
                        tv9.youtubeChannelId,
                        isLive = true,
                        videoId = tv9Video,
                        title = "TV9 Live",
                        thumbnail = null,
                        state = ChannelCheckState.LIVE,
                        embeddable = true
                    )
                ),
                fetchedAtMs = now,
                isStale = false
            )
        )
        val vm = LiveTvViewModel(source, now = { now })
        vm.onChannelShown(bhakthi)

        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(bhakthi))
        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(tv9))

        // Restrict ONLY Bhakthi TV's active videoA
        vm.markPlaybackRestricted(bhakthi.id, videoA)
        assertEquals(ChannelAvailability.PLAYBACK_RESTRICTED, vm.resolveAvailability(bhakthi))
        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(tv9))
        assertEquals("https://www.youtube.com/watch?v=$videoA", YouTubeLinks.watch(videoA))

        // New live videoB goes live on Bhakthi TV -> restriction MUST auto-clear!
        source.nextResult = LiveStatusResult.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(
                    bhakthi.youtubeChannelId,
                    isLive = true,
                    videoId = videoB,
                    title = "Stream B",
                    thumbnail = null,
                    state = ChannelCheckState.LIVE,
                    embeddable = true
                ),
                tv9.youtubeChannelId to LiveStatus(
                    tv9.youtubeChannelId,
                    isLive = true,
                    videoId = tv9Video,
                    title = "TV9 Live",
                    thumbnail = null,
                    state = ChannelCheckState.LIVE,
                    embeddable = true
                )
            ),
            fetchedAtMs = now + 1_000L,
            isStale = false
        )
        vm.onChannelShown(bhakthi, force = true)

        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(bhakthi))
        assertFalse(videoA in vm.restrictedVideoIds.value)
    }

    @Test
    fun retryClearsActiveVideoRestrictionWithoutAffectingOtherChannels() {
        val now = 1_760_000_000_000L
        val videoA = "streamAAA01"
        val source = MutableLiveSource(
            nextResult = LiveStatusResult.Success(
                statuses = mapOf(
                    bhakthi.youtubeChannelId to LiveStatus(
                        bhakthi.youtubeChannelId,
                        isLive = true,
                        videoId = videoA,
                        title = "Stream A",
                        thumbnail = null,
                        state = ChannelCheckState.LIVE,
                        embeddable = true
                    )
                ),
                fetchedAtMs = now,
                isStale = false
            )
        )
        val vm = LiveTvViewModel(source, now = { now })
        vm.onChannelShown(bhakthi)
        vm.markPlaybackRestricted(bhakthi.id, videoA)
        assertEquals(ChannelAvailability.PLAYBACK_RESTRICTED, vm.resolveAvailability(bhakthi))

        vm.clearPlaybackRestricted(bhakthi.id, videoA)
        assertEquals(ChannelAvailability.LIVE, vm.resolveAvailability(bhakthi))
    }

    @Test
    fun restrictedVideoIdNeverBlocksOfflineOrInvalidVideoStates() {
        val videoA = "streamAAA01"
        val offlineState = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(
                    bhakthi.youtubeChannelId,
                    isLive = false,
                    videoId = null,
                    title = null,
                    thumbnail = null,
                    state = ChannelCheckState.OFFLINE
                )
            ),
            liveCheckAvailable = true,
            fetchedAtMs = 1_760_000_000_000L,
            isStale = false
        )
        assertEquals(
            ChannelAvailability.OFFLINE,
            LiveTvViewModel.resolveAvailability(
                channel = bhakthi,
                uiState = offlineState,
                restrictedVideoIds = setOf(videoA)
            )
        )

        val invalidVideoState = LiveTvUiState.Success(
            statuses = mapOf(
                bhakthi.youtubeChannelId to LiveStatus(
                    bhakthi.youtubeChannelId,
                    isLive = true,
                    videoId = "bad",
                    title = "Invalid",
                    thumbnail = null,
                    state = ChannelCheckState.LIVE
                )
            ),
            liveCheckAvailable = true,
            fetchedAtMs = 1_760_000_000_000L,
            isStale = false
        )
        assertEquals(
            ChannelAvailability.STATUS_UNAVAILABLE,
            LiveTvViewModel.resolveAvailability(
                channel = bhakthi,
                uiState = invalidVideoState,
                restrictedVideoIds = setOf(videoA)
            )
        )
    }

    @Test
    fun bilingualErrorTranslationsExistForAllPlaybackErrorKinds() {
        val keys = listOf(
            "live_error_153_title",
            "live_error_153_desc",
            "live_error_html5_title",
            "live_error_html5_desc",
            "live_error_unavailable_title",
            "live_error_unavailable_desc",
            "live_error_invalid_param_title",
            "live_error_invalid_param_desc",
            "live_error_renderer_title",
            "live_error_renderer_desc",
            "live_error_unknown_desc"
        )
        for (k in keys) {
            val en = Translations.tr(k, Language.ENGLISH)
            val te = Translations.tr(k, Language.TELUGU)
            assertTrue("Missing EN translation for $k", en.isNotBlank() && en != k)
            assertTrue("Missing TE translation for $k", te.isNotBlank() && te != k)
        }
        assertTrue(Translations.tr("live_error_153_desc", Language.ENGLISH).contains("Referer", ignoreCase = true))
    }

    @Test
    fun hyderabadAlwaysUsesAsiaKolkataEvenWhenDeviceTimezoneIsLosAngeles() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val hyderabad = CityData.getById("hyd")
            assertNotNull(hyderabad)
            hyderabad!!

            assertEquals("Asia/Kolkata", hyderabad.timeZoneId)
            assertEquals(ZoneId.of("Asia/Kolkata"), hyderabad.zoneId())

            val cache = CalendarPanchangCache()
            val sampleDate = LocalDate.of(2026, 4, 14)
            val key = cache.keyFor(sampleDate, hyderabad)
            assertTrue("Cache key must use Asia/Kolkata, got: $key", key.contains("|Asia/Kolkata|"))

            val computed = cache.getOrCompute(sampleDate, hyderabad)
            assertNotNull(computed)
            assertEquals(sampleDate, computed.date)
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun invalidCityTimeZoneFallsBackSafelyToAsiaKolkataAndValidCustomZoneIsRespected() {
        val badCity = City(
            id = "bad",
            nameEn = "Test",
            nameTe = "టెస్ట్",
            stateEn = "TS",
            stateTe = "టీఎస్",
            latitude = 17.385,
            longitude = 78.4867,
            timeZoneId = "Invalid/Zone_Name"
        )
        assertEquals(ZoneId.of("Asia/Kolkata"), badCity.zoneId())

        val nyc = City(
            id = "nyc",
            nameEn = "New York",
            nameTe = "న్యూయార్క్",
            stateEn = "NY",
            stateTe = "ఎన్వై",
            latitude = 40.7128,
            longitude = -74.0060,
            timeZoneId = "America/New_York"
        )
        assertEquals(ZoneId.of("America/New_York"), nyc.zoneId())
    }
}
