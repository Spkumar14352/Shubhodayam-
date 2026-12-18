package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.invitation.Invitation
import com.example.data.invitation.Occasion
import com.example.data.model.BabyGender
import com.example.data.model.Language
import com.example.data.repository.CricketRepository
import com.example.data.repository.CricketResult
import com.example.data.repository.NewsRepository
import com.example.data.repository.NewsSourceType
import com.example.data.repository.RadioRepository
import com.example.data.model.RasiData
import com.example.services.AiPanditFallbackReason
import com.example.services.AiPanditResult
import com.example.services.AiPanditService
import com.example.services.BabyNamesAiResult
import com.example.services.BabyNamesAiService
import com.example.services.InvitationAiResult
import com.example.services.InvitationAiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryHardeningTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("shubhodaya_news_cache", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("shubhodaya_cricket_cache", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun fakeClient(statusCode: Int, jsonBody: String): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(statusCode)
                    .message("Mock")
                    .body(jsonBody.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

    @Test
    fun radioRepositoryFiltersOutCleartextHttpStreams() = runTest {
        val radioJson = """
            [
              {"stationuuid":"insecure_1","name":"Cleartext FM","url":"http://insecure.example.com/stream","url_resolved":"http://insecure.example.com/stream","tags":"telugu","bitrate":128},
              {"stationuuid":"secure_1","name":"Secure Telugu FM","url":"https://secure.example.com/stream","url_resolved":"https://secure.example.com/stream","tags":"telugu","bitrate":128}
            ]
        """.trimIndent()

        val repo = RadioRepository(
            client = fakeClient(200, radioJson),
            apiBaseUrl = "https://mock.radio.local"
        )
        val stations = repo.getStations("ALL")

        assertTrue(stations.any { it.stationuuid == "secure_1" })
        assertTrue(stations.none { it.stationuuid == "insecure_1" })
        assertTrue(stations.all { it.getStreamUrl().startsWith("https://", ignoreCase = true) })
    }

    @Test
    fun newsRepositoryDistinguishesLiveCachedAndSampleFallbackAndSanitizesUrls() = runTest {
        assertNull(NewsRepository.sanitizeHttpUrl("javascript:alert(1)"))
        assertNull(NewsRepository.sanitizeHttpUrl("file:///etc/passwd"))
        assertEquals("https://www.eenadu.net/story", NewsRepository.sanitizeHttpUrl(" https://www.eenadu.net/story "))

        val liveRssJson = """
            {
              "status": "ok",
              "items": [
                {
                  "title": "Andhra Pradesh Breaking Update",
                  "link": "https://www.eenadu.net/article-1",
                  "pubDate": "2026-05-10 08:00:00",
                  "description": "Official summary"
                },
                {
                  "title": "Blocked Script Article",
                  "link": "javascript:alert(1)",
                  "pubDate": "2026-05-10 08:00:00"
                }
              ]
            }
        """.trimIndent()

        val liveRepo = NewsRepository(
            context = context,
            client = fakeClient(200, liveRssJson),
            rss2JsonEndpoint = "https://mock.rss.local/api.json"
        )
        val liveResult = liveRepo.loadNewsForCategory("Telugu", forceRefresh = true)
        assertEquals(NewsSourceType.LIVE, liveResult.sourceType)
        assertTrue(liveResult.articles.any { it.title == "Andhra Pradesh Breaking Update" })
        assertTrue(liveResult.articles.none { it.title == "Blocked Script Article" })

        // Now simulate HTTP 429 rate limit with cached data present -> returns CACHED
        val rateLimitedRepo = NewsRepository(
            context = context,
            client = fakeClient(429, """{"status":"error"}"""),
            rss2JsonEndpoint = "https://mock.rss.local/api.json"
        )
        val cachedFallback = rateLimitedRepo.loadNewsForCategory("Telugu", forceRefresh = true)
        assertEquals(NewsSourceType.CACHED, cachedFallback.sourceType)

        // With empty cache and HTTP 429 -> returns SAMPLE_FALLBACK with explicit message
        val emptyCacheSample = rateLimitedRepo.loadNewsForCategory("Sports", forceRefresh = true)
        assertEquals(NewsSourceType.SAMPLE_FALLBACK, emptyCacheSample.sourceType)
        assertNotNull(emptyCacheSample.errorMessage)
    }

    @Test
    fun cricketRepositoryHandlesMissingKeySuccessAndRateLimit() = runTest {
        val missingKeyRepo = CricketRepository(
            context = context,
            client = fakeClient(200, "{}"),
            apiKeyProvider = { "MY_CRICKET_API_KEY" }
        )
        assertTrue(missingKeyRepo.getCurrentMatches() is CricketResult.MissingApiKey)

        val liveCricketJson = """
            {
              "status": "success",
              "data": [
                {
                  "id": "m1",
                  "name": "India vs Australia",
                  "matchType": "odi",
                  "status": "India 140/2",
                  "venue": "Hyderabad",
                  "date": "2026-05-10",
                  "dateTimeGMT": "2026-05-10T09:00:00",
                  "matchStarted": true,
                  "matchEnded": false,
                  "teams": ["India", "Australia"],
                  "teamInfo": [],
                  "score": [{"r": 140, "w": 2, "o": 21.3, "inning": "India Inning 1"}]
                }
              ]
            }
        """.trimIndent()
        val liveRepo = CricketRepository(
            context = context,
            client = fakeClient(200, liveCricketJson),
            apiKeyProvider = { "test-key" },
            endpointBaseUrl = "https://mock.cricapi.local/currentMatches"
        )
        val liveRes = liveRepo.getCurrentMatches(forceRefresh = true)
        assertTrue(liveRes is CricketResult.Success)
        assertEquals(1, (liveRes as CricketResult.Success).matches.size)

        // Clear cache and test HTTP 429
        context.getSharedPreferences("shubhodaya_cricket_cache", Context.MODE_PRIVATE).edit().clear().commit()
        val limitedRepo = CricketRepository(
            context = context,
            client = fakeClient(429, "{}"),
            apiKeyProvider = { "test-key" },
            endpointBaseUrl = "https://mock.cricapi.local/currentMatches"
        )
        val errRes = limitedRepo.getCurrentMatches(forceRefresh = true)
        assertTrue(errRes is CricketResult.Error)
        assertTrue((errRes as CricketResult.Error).isRateLimited)
        assertTrue(errRes.isSampleDemo)
    }

    @Test
    fun aiServicesClassifyNotConfiguredRateLimitedSuccessAndPropagateCancellation() = runTest {
        val unconfiguredNames = BabyNamesAiService(
            client = fakeClient(200, "{}"),
            apiKeyProvider = { "MY_GEMINI_API_KEY" }
        )
        assertEquals(
            BabyNamesAiResult.NotConfigured,
            unconfiguredNames.suggestNames("Ka", BabyGender.BOY, Language.ENGLISH)
        )

        val limitedNames = BabyNamesAiService(
            client = fakeClient(429, "{}"),
            apiKeyProvider = { "fake-key" },
            baseUrl = "https://mock.gemini.local/generateContent"
        )
        assertEquals(
            BabyNamesAiResult.RateLimited,
            limitedNames.suggestNames("Ka", BabyGender.BOY, Language.ENGLISH)
        )

        val cancellingClient = OkHttpClient.Builder()
            .addInterceptor { throw CancellationException("cancelled") }
            .build()
        val cancellingInvite = InvitationAiService(
            client = cancellingClient,
            apiKeyProvider = { "fake-key" },
            baseUrl = "https://mock.gemini.local/generateContent"
        )
        var cancelled = false
        try {
            cancellingInvite.write(Invitation(occasion = Occasion.WEDDING, primaryName = "Sita"), telugu = false)
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue("CancellationException must propagate", cancelled)

        val okInvite = InvitationAiService(
            client = fakeClient(
                200,
                """{"candidates":[{"content":{"parts":[{"text":"\"Cordially inviting you to celebrate with our family.\""}]}}]}"""
            ),
            apiKeyProvider = { "fake-key" },
            baseUrl = "https://mock.gemini.local/generateContent"
        )
        val res = okInvite.write(Invitation(occasion = Occasion.WEDDING, primaryName = "Sita"), telugu = false)
        assertTrue(res is InvitationAiResult.Success)
        assertEquals(
            "Cordially inviting you to celebrate with our family.",
            (res as InvitationAiResult.Success).text
        )
    }

    @Test
    fun networkTimeoutsFallbackSafelyAcrossNewsCricketAndAiPandit() = runTest {
        val timeoutClient = OkHttpClient.Builder()
            .addInterceptor { throw SocketTimeoutException("Read timed out") }
            .build()

        val timedOutNews = NewsRepository(
            context = context,
            client = timeoutClient,
            rss2JsonEndpoint = "https://mock.rss.local/api.json"
        ).loadNewsForCategory("Telugu", forceRefresh = true)
        assertEquals(NewsSourceType.SAMPLE_FALLBACK, timedOutNews.sourceType)
        assertNotNull(timedOutNews.errorMessage)

        val timedOutCricket = CricketRepository(
            context = context,
            client = timeoutClient,
            apiKeyProvider = { "test-key" },
            endpointBaseUrl = "https://mock.cricapi.local/currentMatches"
        ).getCurrentMatches(forceRefresh = true)
        assertTrue(timedOutCricket is CricketResult.Error)
        assertTrue((timedOutCricket as CricketResult.Error).isSampleDemo)

        val timedOutPandit = AiPanditService(
            client = timeoutClient,
            apiKeyProvider = { "fake-key" },
            baseUrl = "https://mock.gemini.local/generateContent"
        ).ask("What is today's muhurtham?", Language.ENGLISH, RasiData.allRasis.first())
        assertTrue(timedOutPandit is AiPanditResult.OfflineFallback)
        assertEquals(AiPanditFallbackReason.FAILED, (timedOutPandit as AiPanditResult.OfflineFallback).reason)
        assertTrue(timedOutPandit.text.isNotBlank())
    }

    @Test
    fun aiPanditServiceHandlesUnconfiguredRateLimitedSuccessAndCancellation() = runTest {
        val rasi = RasiData.allRasis.first()

        val notConfigured = AiPanditService(
            client = fakeClient(200, "{}"),
            apiKeyProvider = { "" }
        ).ask("రాహు కాలం ఎందుకు?", Language.TELUGU, rasi)
        assertTrue(notConfigured is AiPanditResult.OfflineFallback)
        assertEquals(AiPanditFallbackReason.NOT_CONFIGURED, (notConfigured as AiPanditResult.OfflineFallback).reason)

        val rateLimitedService = AiPanditService(
            client = fakeClient(429, "{}"),
            apiKeyProvider = { "fake-key" },
            baseUrl = "https://mock.gemini.local/generateContent"
        )
        val rateLimitedRes = rateLimitedService.ask("When is Ekadashi?", Language.ENGLISH, rasi)
        assertTrue(rateLimitedRes is AiPanditResult.OfflineFallback)
        assertEquals(AiPanditFallbackReason.RATE_LIMITED, (rateLimitedRes as AiPanditResult.OfflineFallback).reason)

        val cancellingClient = OkHttpClient.Builder()
            .addInterceptor { throw CancellationException("cancelled") }
            .build()
        var cancelled = false
        try {
            AiPanditService(
                client = cancellingClient,
                apiKeyProvider = { "fake-key" },
                baseUrl = "https://mock.gemini.local/generateContent"
            ).ask("Test", Language.ENGLISH, rasi)
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue("CancellationException must propagate from AiPanditService", cancelled)

        val successService = AiPanditService(
            client = fakeClient(
                200,
                """{"candidates":[{"content":{"parts":[{"text":"Abhijit Muhurtham is auspicious around midday."}]}}]}"""
            ),
            apiKeyProvider = { "fake-key" },
            baseUrl = "https://mock.gemini.local/generateContent"
        )
        val successRes = successService.ask("Tell me about Abhijit Muhurtham", Language.ENGLISH, rasi)
        assertTrue(successRes is AiPanditResult.Success)
        assertEquals("Abhijit Muhurtham is auspicious around midday.", successRes.text)
    }
}
