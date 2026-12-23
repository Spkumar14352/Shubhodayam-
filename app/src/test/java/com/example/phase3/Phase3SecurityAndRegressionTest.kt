package com.example.phase3

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.ChannelsData
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.model.LiveCricketMatch
import com.example.data.model.PanchangProvider
import com.example.data.repository.CricketRepository
import com.example.data.repository.NewsRepository
import com.example.data.repository.NewsSourceType
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SecureSessionStorage
import com.example.data.repository.SessionCipher
import com.example.data.repository.StoredSessionTokens
import com.example.data.repository.SupabaseSessionProvider
import com.example.i18n.Translations
import com.example.services.AiReportFeature
import com.example.services.AiReportReason
import com.example.services.AiReportResult
import com.example.services.AiReportService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3SecurityAndRegressionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SecureSessionStorage.ENCRYPTED_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(SecureSessionStorage.LEGACY_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(AiReportService.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("shubhodaya_news_cache", Context.MODE_PRIVATE).edit().clear().commit()
        SupabaseSessionProvider.resetForTest()
    }

    /** Deterministic reversible cipher for JVM/Robolectric testing of storage semantics. */
    private class FakeTestCipher(var failDecrypt: Boolean = false, var failEncrypt: Boolean = false) : SessionCipher {
        override fun encrypt(plaintext: String): String? {
            if (failEncrypt) return null
            val encoded = Base64.encodeToString(plaintext.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            return "testenc:$encoded"
        }

        override fun decrypt(ciphertext: String): String? {
            if (failDecrypt || !ciphertext.startsWith("testenc:")) return null
            return runCatching {
                val raw = Base64.decode(ciphertext.removePrefix("testenc:"), Base64.NO_WRAP)
                String(raw, StandardCharsets.UTF_8)
            }.getOrNull()
        }
    }

    @Test
    fun secureSessionStorageEncryptsMigratesAndRecoversFromCorruption() {
        val encPrefs = context.getSharedPreferences(SecureSessionStorage.ENCRYPTED_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences(SecureSessionStorage.LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val cipher = FakeTestCipher()

        // Seed legacy plaintext session
        legacyPrefs.edit()
            .putString("access_token", "legacy.jwt.access")
            .putString("refresh_token", "legacy-refresh-token")
            .putLong("expires_at_ms", 9_999_999L)
            .commit()

        val storage = SecureSessionStorage(encPrefs, legacyPrefs, cipher)
        val migrated = storage.load()

        assertNotNull(migrated)
        assertEquals("legacy.jwt.access", migrated?.accessToken)
        assertEquals("legacy-refresh-token", migrated?.refreshToken)
        assertEquals(9_999_999L, migrated?.expiresAtMs)

        // Plaintext legacy file must be wiped after migration
        assertNull(legacyPrefs.getString("access_token", null))
        assertNull(legacyPrefs.getString("refresh_token", null))

        // Stored ciphertext must not contain raw access token plaintext
        val storedCipher = encPrefs.getString("enc_access_token", null)
        assertNotNull(storedCipher)
        assertNotEquals("legacy.jwt.access", storedCipher)
        assertFalse(storedCipher!!.contains("legacy.jwt.access"))

        // Save new tokens and verify round-trip
        assertTrue(storage.save(StoredSessionTokens("new.jwt.token", "new-refresh", 12_345_678L)))
        val reloaded = storage.load()
        assertEquals("new.jwt.token", reloaded?.accessToken)
        assertEquals("new-refresh", reloaded?.refreshToken)

        // Simulate corrupted/invalidated Keystore decryption -> wipes safely and returns null
        cipher.failDecrypt = true
        assertNull(storage.load())
        assertNull(encPrefs.getString("enc_access_token", null))
    }

    @Test
    fun secureSessionStorageWipesPlaintextWhenEncryptionFailsDuringMigration() {
        val encPrefs = context.getSharedPreferences(SecureSessionStorage.ENCRYPTED_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences(SecureSessionStorage.LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        legacyPrefs.edit().putString("access_token", "plaintext.secret.jwt").commit()

        val storage = SecureSessionStorage(encPrefs, legacyPrefs, FakeTestCipher(failEncrypt = true))
        assertNull(storage.load())
        assertNull(legacyPrefs.getString("access_token", null))
    }

    @Test
    fun aiReportServiceValidatesSubmitsOnlineQueuesOfflineAndBoundsQueue() = runTest {
        val prefs = context.getSharedPreferences(AiReportService.PREFS_NAME, Context.MODE_PRIVATE)

        // Empty excerpt rejected
        val offlineService = AiReportService(
            prefs = prefs,
            proxyUrlProvider = { "" },
            authHeadersProvider = { null },
            cipher = FakeTestCipher()
        )
        assertTrue(
            offlineService.submitReport(
                AiReportFeature.PANDIT,
                AiReportReason.INACCURATE,
                "   ",
                "note",
                Language.ENGLISH,
                isOfflineFallback = true
            ) is AiReportResult.Invalid
        )

        // Offline fallback queues locally and caps at MAX_QUEUE_SIZE
        repeat(AiReportService.MAX_QUEUE_SIZE + 5) { idx ->
            val res = offlineService.submitReport(
                AiReportFeature.PANDIT,
                AiReportReason.OTHER,
                "Excerpt #$idx",
                "Note #$idx",
                Language.TELUGU,
                isOfflineFallback = true
            )
            assertTrue(res is AiReportResult.QueuedLocally)
        }
        val queued = offlineService.getQueuedReports()
        assertEquals(AiReportService.MAX_QUEUE_SIZE, queued.size)
        assertEquals("Excerpt #${AiReportService.MAX_QUEUE_SIZE + 4}", queued.last().excerpt)

        // Online authenticated submission sends validated payload without static tokens
        var capturedAuth: String? = null
        var capturedStaticHeader: String? = null
        var capturedBody = ""
        val onlineClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAuth = req.header("Authorization")
                capturedStaticHeader = req.header("x-app-client-token")
                val buf = Buffer()
                req.body?.writeTo(buf)
                capturedBody = buf.readUtf8()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(201)
                    .message("Created")
                    .body("""{"ok":true,"reportId":"rep-123"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val onlineService = AiReportService(
            prefs = prefs,
            client = onlineClient,
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { ProxyAuthHeaders("user.jwt.token", "public-anon") },
            cipher = FakeTestCipher()
        )
        val submitRes = onlineService.submitReport(
            AiReportFeature.INVITATION,
            AiReportReason.MISLEADING,
            "Sample invitation line",
            "Wrong date format",
            Language.ENGLISH,
            isOfflineFallback = false
        )
        assertTrue(submitRes is AiReportResult.Submitted)
        assertEquals("rep-123", (submitRes as AiReportResult.Submitted).reportId)
        assertEquals("Bearer user.jwt.token", capturedAuth)
        assertNull(capturedStaticHeader)
        assertTrue(capturedBody.contains("\"task\":\"report\""))
        assertTrue(capturedBody.contains("\"feature\":\"invitation\""))
        assertTrue(capturedBody.contains("\"clientReportId\":\""))

        // CancellationException propagates strictly
        val cancelClient = OkHttpClient.Builder().addInterceptor { throw CancellationException("cancelled") }.build()
        var cancelled = false
        try {
            AiReportService(
                prefs = prefs,
                client = cancelClient,
                proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
                authHeadersProvider = { ProxyAuthHeaders("jwt", "anon") },
                cipher = FakeTestCipher()
            ).submitReport(AiReportFeature.BABY_NAMES, AiReportReason.OFFENSIVE, "Name", "", Language.ENGLISH, false)
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }

    @Test
    fun newsRepositoryDeduplicatesArticlesAcrossNormalizedUrls() = runTest {
        val dupJson = """
            {
              "status": "ok",
              "items": [
                {
                  "title": "Tirumala Darshan Update",
                  "link": "https://www.eenadu.net/tirumala-update",
                  "pubDate": "2026-12-21 10:00:00",
                  "description": "Primary story"
                },
                {
                  "title": "Tirumala Darshan Update (dup)",
                  "link": "https://www.eenadu.net/tirumala-update#top",
                  "pubDate": "2026-12-21 09:00:00",
                  "description": "Duplicate with fragment"
                },
                {
                  "title": "Hyderabad Weather Alert",
                  "link": "https://www.sakshi.com/hyd-weather",
                  "pubDate": "2026-12-21 11:00:00",
                  "description": "Second story"
                }
              ]
            }
        """.trimIndent()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(dupJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val repo = NewsRepository(context, client, "https://mock.rss.local/api.json")
        val result = repo.loadNewsForCategory("Telugu", forceRefresh = true)
        assertEquals(NewsSourceType.LIVE, result.sourceType)
        assertEquals(2, result.articles.size)
        assertEquals("Hyderabad Weather Alert", result.articles.first().title)
    }

    @Test
    fun privacyPolicyBodyExistsAndCoversRequiredDisclosuresInBothLanguages() {
        val enBody = Translations.tr("privacy_policy_body", Language.ENGLISH)
        val teBody = Translations.tr("privacy_policy_body", Language.TELUGU)

        assertNotEquals("privacy_policy_body", enBody)
        assertNotEquals("privacy_policy_body", teBody)
        assertTrue(enBody.contains("AdMob"))
        assertTrue(enBody.contains("Supabase"))
        assertTrue(enBody.contains("Gemini"))
        assertTrue(enBody.contains("CricketData"))
        assertTrue(enBody.contains("YouTube"))
        assertTrue(enBody.contains("Keystore"))
        assertTrue(enBody.contains("report", ignoreCase = true))
        assertTrue(teBody.contains("AdMob"))
        assertTrue(teBody.contains("Supabase"))
        assertTrue(teBody.contains("Gemini"))
    }

    @Test
    fun panchangamHandlesYearBoundaryLeapDayAnd2027FestivalsResolve() {
        val city = CityData.defaultCity
        val dec31 = PanchangProvider.getPanchangForDate(LocalDate.of(2026, 12, 31), city)
        val jan01 = PanchangProvider.getPanchangForDate(LocalDate.of(2027, 1, 1), city)
        val leapDay = PanchangProvider.getPanchangForDate(LocalDate.of(2028, 2, 29), city)

        assertTrue(dec31.tithiEn.isNotBlank() && dec31.nakshatramEn.isNotBlank())
        assertTrue(jan01.tithiEn.isNotBlank() && jan01.nakshatramEn.isNotBlank())
        assertTrue(leapDay.tithiEn.isNotBlank() && leapDay.rahuKalam.isNotBlank())

        val festivals2027 = FestivalCalendar.forYear(context, 2027, city.latitude, city.longitude)
        assertTrue("2027 festival calendar must contain entries", festivals2027.isNotEmpty())
        assertTrue(festivals2027.all { it.dateString.startsWith("2027-") })
    }

    @Test
    fun cricketRepositoryOrdersLiveBeforeUpcomingBeforeRecent() {
        val repo = CricketRepository(context, apiKeyProvider = { "" })
        val recent = LiveCricketMatch("r1", "Match R", "t20", "Finished", "Hyd", "", "", emptyList(), emptyList(), emptyList(), matchStarted = true, matchEnded = true)
        val upcoming = LiveCricketMatch("u1", "Match U", "t20", "Starts soon", "Hyd", "", "", emptyList(), emptyList(), emptyList(), matchStarted = false, matchEnded = false)
        val live = LiveCricketMatch("l1", "Match L", "t20", "Live now", "Hyd", "", "", emptyList(), emptyList(), emptyList(), matchStarted = true, matchEnded = false)

        val ordered = repo.orderMatches(listOf(recent, upcoming, live))
        assertEquals(listOf("l1", "u1", "r1"), ordered.map { it.id })
    }

    @Test
    fun liveTvChannelIdsAreUniqueAndValidFormat() {
        val ids = ChannelsData.allChannels.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        val configuredYtIds = ChannelsData.allChannels.map { it.youtubeChannelId }.filter { it.isNotBlank() }
        assertTrue(configuredYtIds.all { Regex("^UC[A-Za-z0-9_-]{22}$").matches(it) })
        assertEquals(11, configuredYtIds.size)
    }
}
