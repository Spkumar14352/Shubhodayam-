package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.invitation.Invitation
import com.example.data.invitation.Occasion
import com.example.data.model.BabyGender
import com.example.data.model.GreetingTemplatesData
import com.example.data.model.Language
import com.example.data.repository.CricketRepository
import com.example.data.repository.CricketResult
import com.example.data.repository.NewsRepository
import com.example.data.repository.NewsSourceType
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.RadioRepository
import com.example.data.repository.SupabaseSessionProvider
import com.example.data.model.RasiData
import com.example.services.AiPanditFallbackReason
import com.example.services.AiPanditResult
import com.example.services.AiPanditService
import com.example.services.BabyNamesAiResult
import com.example.services.BabyNamesAiService
import com.example.services.GreetingAiService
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
import org.junit.Assert.assertFalse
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
        context.getSharedPreferences("shubhodaya_supabase_session", Context.MODE_PRIVATE).edit().clear().commit()
        SupabaseSessionProvider.resetForTest()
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

    @Test
    fun releaseBuildNeverUsesDirectApiKeysWhenProxyIsUnset() = runTest {
        var networkCalled = false
        val forbidNetworkClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                networkCalled = true
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(500)
                    .message("Forbidden")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val cricketRes = CricketRepository(
            context = context,
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-cricket-key" },
            proxyUrlProvider = { "" },
            isDebugBuild = false
        ).getCurrentMatches(forceRefresh = true)
        assertTrue(cricketRes is CricketResult.MissingApiKey)

        val panditRes = AiPanditService(
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-gemini-key" },
            proxyUrlProvider = { "" },
            isDebugBuild = false
        ).ask("What is Rahu Kalam?", Language.ENGLISH, RasiData.allRasis.first())
        assertTrue(panditRes is AiPanditResult.OfflineFallback)
        assertEquals(AiPanditFallbackReason.NOT_CONFIGURED, (panditRes as AiPanditResult.OfflineFallback).reason)

        val babyRes = BabyNamesAiService(
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-gemini-key" },
            proxyUrlProvider = { "" },
            isDebugBuild = false
        ).suggestNames("Ka", BabyGender.BOY, Language.ENGLISH)
        assertEquals(BabyNamesAiResult.NotConfigured, babyRes)

        val greetingTemplate = GreetingTemplatesData.templates.first()
        val greetingMsg = GreetingAiService(
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-gemini-key" },
            proxyUrlProvider = { "" },
            isDebugBuild = false
        ).generateGreetingMessage(greetingTemplate, Language.ENGLISH)
        assertTrue(greetingMsg.isNotBlank())

        val inviteRes = InvitationAiService(
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-gemini-key" },
            proxyUrlProvider = { "" },
            isDebugBuild = false
        ).write(Invitation(occasion = Occasion.WEDDING, primaryName = "Rama"), telugu = false)
        assertEquals(InvitationAiResult.NotConfigured, inviteRes)

        // Cleartext http:// proxy URLs must also be rejected without network calls
        val httpCricketRes = CricketRepository(
            context = context,
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-cricket-key" },
            proxyUrlProvider = { "http://insecure.proxy.local/cricket-proxy" },
            isDebugBuild = false
        ).getCurrentMatches(forceRefresh = true)
        assertTrue(httpCricketRes is CricketResult.MissingApiKey)

        val httpPanditRes = AiPanditService(
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-gemini-key" },
            proxyUrlProvider = { "http://insecure.proxy.local/ai-proxy" },
            isDebugBuild = false
        ).ask("Test", Language.ENGLISH, RasiData.allRasis.first())
        assertEquals(AiPanditFallbackReason.NOT_CONFIGURED, (httpPanditRes as AiPanditResult.OfflineFallback).reason)

        // Even when proxy URLs are configured, release mode without a verified user session JWT falls back cleanly offline.
        val missingSessionCricket = CricketRepository(
            context = context,
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-cricket-key" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/cricket-proxy" },
            authHeadersProvider = { null },
            isDebugBuild = false
        ).getCurrentMatches(forceRefresh = true)
        assertTrue(missingSessionCricket is CricketResult.MissingApiKey)

        val missingSessionPandit = AiPanditService(
            client = forbidNetworkClient,
            apiKeyProvider = { "secret-gemini-key" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { null },
            isDebugBuild = false
        ).ask("Test", Language.ENGLISH, RasiData.allRasis.first())
        assertEquals(AiPanditFallbackReason.NOT_CONFIGURED, (missingSessionPandit as AiPanditResult.OfflineFallback).reason)

        assertFalse("Release mode without valid HTTPS proxy and session JWT must never make HTTP calls", networkCalled)
    }

    @Test
    fun releaseBuildRoutesRequestsThroughHttpsProxiesWithBearerJwtAndNoStaticAppSecret() = runTest {
        val capturedRequests = mutableListOf<okhttp3.Request>()
        val proxyClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedRequests.add(req)
                val bodyJson = when {
                    req.url.encodedPath.contains("cricket-proxy") ->
                        """{"status":"success","data":[{"id":"m1","name":"IND vs AUS","matchType":"odi","status":"Live","venue":"Hyd","date":"2026-05-10","dateTimeGMT":"2026-05-10T09:00:00","matchStarted":true,"matchEnded":false,"teams":["IND","AUS"],"teamInfo":[],"score":[{"r":120,"w":1,"o":18.0,"inning":"IND"}]}]}"""
                    req.url.encodedPath.contains("ai-proxy") -> {
                        val buffer = okio.Buffer()
                        req.body?.writeTo(buffer)
                        val reqText = buffer.readUtf8()
                        if (reqText.contains("\"baby_names\"")) {
                            """{"text":"[{\"name\":\"Karthik\",\"telugu\":\"కార్తీక్\",\"meaning\":\"Bestower of courage\"}]"}"""
                        } else {
                            """{"text":"Warm auspicious blessings from backend proxy."}"""
                        }
                    }
                    else -> "{}"
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val testAuth: suspend () -> ProxyAuthHeaders = {
            ProxyAuthHeaders(bearerJwt = "header.payload.signature", anonKey = "public-anon-key")
        }

        val cricketRes = CricketRepository(
            context = context,
            client = proxyClient,
            apiKeyProvider = { "" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/cricket-proxy" },
            authHeadersProvider = testAuth,
            isDebugBuild = false
        ).getCurrentMatches(forceRefresh = true)
        assertTrue(cricketRes is CricketResult.Success)

        val panditRes = AiPanditService(
            client = proxyClient,
            apiKeyProvider = { "" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = testAuth,
            isDebugBuild = false
        ).ask("What is Ekadashi?", Language.ENGLISH, RasiData.allRasis.first())
        assertTrue(panditRes is AiPanditResult.Success)

        val babyRes = BabyNamesAiService(
            client = proxyClient,
            apiKeyProvider = { "" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = testAuth,
            isDebugBuild = false
        ).suggestNames("Ka", BabyGender.BOY, Language.ENGLISH)
        assertTrue(babyRes is BabyNamesAiResult.Success)

        val greetingRes = GreetingAiService(
            client = proxyClient,
            apiKeyProvider = { "" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = testAuth,
            isDebugBuild = false
        ).generateGreetingMessage(
            GreetingTemplatesData.templates.first(),
            Language.ENGLISH
        )
        assertEquals("Warm auspicious blessings from backend proxy.", greetingRes)

        val inviteRes = InvitationAiService(
            client = proxyClient,
            apiKeyProvider = { "" },
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = testAuth,
            isDebugBuild = false
        ).write(Invitation(occasion = Occasion.WEDDING, primaryName = "Rama"), telugu = false)
        assertTrue(inviteRes is InvitationAiResult.Success)

        assertEquals(5, capturedRequests.size)
        capturedRequests.forEach { req ->
            assertEquals("https", req.url.scheme)
            assertEquals("vdumcpaxmdgjzmfxeplu.supabase.co", req.url.host)
            assertNull("Proxy URL must not expose apikey query param", req.url.queryParameter("apikey"))
            assertNull("Proxy request must not send client-side x-goog-api-key", req.header("x-goog-api-key"))
            assertNull("Static x-app-client-token header must not be sent", req.header("x-app-client-token"))
            assertEquals("Bearer header.payload.signature", req.header("Authorization"))
            assertEquals("public-anon-key", req.header("apikey"))
        }
    }

    @Test
    fun supabaseSessionProviderHandlesUnconfiguredCacheAndRefresh() = runTest {
        var callCount = 0
        var clockMs = 1_000_000L
        val authPaths = mutableListOf<String>()
        val authClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                callCount++
                authPaths.add(req.url.encodedPath)
                val body = if (req.url.encodedPath.endsWith("/token")) {
                    """{"access_token":"refreshed.jwt.token","refresh_token":"refresh-2","expires_in":3600}"""
                } else {
                    """{"access_token":"initial.jwt.token","refresh_token":"refresh-1","expires_in":3600}"""
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // Blank config -> null without network calls
        val blankProvider = SupabaseSessionProvider(
            prefs = context.getSharedPreferences("shubhodaya_supabase_session", Context.MODE_PRIVATE),
            client = authClient,
            supabaseUrlProvider = { "" },
            anonKeyProvider = { "" },
            nowMs = { clockMs }
        )
        assertNull(blankProvider.getAuthHeaders())
        assertEquals(0, callCount)

        // Cleartext http:// URL -> rejected without network calls
        val insecureProvider = SupabaseSessionProvider(
            prefs = context.getSharedPreferences("shubhodaya_supabase_session", Context.MODE_PRIVATE),
            client = authClient,
            supabaseUrlProvider = { "http://example.supabase.co" },
            anonKeyProvider = { "public-anon-key" },
            nowMs = { clockMs }
        )
        assertNull(insecureProvider.getAuthHeaders())
        assertEquals(0, callCount)

        // Valid HTTPS config -> signs up once, caches token, and refreshes after expiry
        val provider = SupabaseSessionProvider(
            prefs = context.getSharedPreferences("shubhodaya_supabase_session", Context.MODE_PRIVATE),
            client = authClient,
            supabaseUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co" },
            anonKeyProvider = { "sb_publishable_testkey_0123456789abcdef" },
            nowMs = { clockMs }
        )
        val first = provider.getAuthHeaders()
        assertEquals("initial.jwt.token", first?.bearerJwt)
        assertEquals(1, callCount)
        assertEquals("/auth/v1/signup", authPaths.last())

        val second = provider.getAuthHeaders()
        assertEquals("initial.jwt.token", second?.bearerJwt)
        assertEquals(1, callCount)

        clockMs += 3_600_000L
        val third = provider.getAuthHeaders()
        assertEquals("refreshed.jwt.token", third?.bearerJwt)
        assertEquals(2, callCount)
        assertEquals("/auth/v1/token", authPaths.last())
    }
}
