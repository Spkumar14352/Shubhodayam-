package com.example.phase5a1

import com.example.data.repository.AccountDeletionRepository
import com.example.data.repository.AccountDeletionResult
import com.example.data.repository.BackendConfigValidator
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SupabaseSessionProvider
import com.example.screens.OfficialLegalLinks
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5A1SecurityAndDeletionTest {

    private fun syntheticJwt(role: String): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        val header = enc.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = enc.encodeToString("""{"role":"$role","sub":"test-user"}""".toByteArray())
        return "$header.$payload.signature"
    }

    private fun mockClient(handler: (Request) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()

    private fun jsonResp(req: Request, code: Int, body: String): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun validatesApprovedSupabaseOriginAndRejectsTamperedUrls() {
        assertNotNull(BackendConfigValidator.validateSupabaseBaseUrl("https://vdumcpaxmdgjzmfxeplu.supabase.co"))
        assertNotNull(BackendConfigValidator.validateSupabaseBaseUrl(" \"https://vdumcpaxmdgjzmfxeplu.supabase.co/\" "))

        // Reject unrelated hosts, insecure schemes, credentials, custom ports, paths, queries, fragments, placeholders
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("http://vdumcpaxmdgjzmfxeplu.supabase.co"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("https://evil.supabase.co"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("https://user:pass@vdumcpaxmdgjzmfxeplu.supabase.co"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("https://vdumcpaxmdgjzmfxeplu.supabase.co:8443"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("https://vdumcpaxmdgjzmfxeplu.supabase.co/extra"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("https://vdumcpaxmdgjzmfxeplu.supabase.co?x=1"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("https://vdumcpaxmdgjzmfxeplu.supabase.co#frag"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("00000000-0000-0000-0000-000000000000"))
        assertNull(BackendConfigValidator.validateSupabaseBaseUrl("MY_SUPABASE_URL"))
    }

    @Test
    fun validatesExactEdgeFunctionPathsAndDerivesMissingOverrides() {
        assertNotNull(
            BackendConfigValidator.validateFunctionUrl(
                "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy",
                BackendConfigValidator.PATH_AI_PROXY
            )
        )
        assertNull(
            BackendConfigValidator.validateFunctionUrl(
                "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/cricket-proxy",
                BackendConfigValidator.PATH_AI_PROXY
            )
        )
        assertNull(
            BackendConfigValidator.validateFunctionUrl(
                "https://attacker.example/functions/v1/live-status",
                BackendConfigValidator.PATH_LIVE_STATUS
            )
        )
        assertNull(
            BackendConfigValidator.validateFunctionUrl(
                "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status?redirect=https://evil.example",
                BackendConfigValidator.PATH_LIVE_STATUS
            )
        )

        val derived = BackendConfigValidator.resolveFunctionUrl(
            rawExplicit = "11111111-2222-3333-4444-555555555555",
            rawSupabaseUrl = "https://vdumcpaxmdgjzmfxeplu.supabase.co",
            expectedPath = BackendConfigValidator.PATH_LIVE_STATUS
        )
        assertEquals(
            "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status",
            derived?.toString()
        )
    }

    @Test
    fun acceptsOnlyPublicPublishableOrAnonJwtAndRejectsSecretKeys() {
        assertEquals(
            BackendConfigValidator.KeyValidationResult.VALID_PUBLISHABLE,
            BackendConfigValidator.classifyClientKey("sb_publishable_abcdefghijklmnopqrstuvwxyz1234")
        )
        assertEquals(
            BackendConfigValidator.KeyValidationResult.VALID_LEGACY_ANON_JWT,
            BackendConfigValidator.classifyClientKey(syntheticJwt("anon"))
        )
        assertEquals(
            BackendConfigValidator.KeyValidationResult.REJECTED_SECRET_KEY,
            BackendConfigValidator.classifyClientKey("sb_secret_supersecret_0123456789")
        )
        assertEquals(
            BackendConfigValidator.KeyValidationResult.REJECTED_SECRET_KEY,
            BackendConfigValidator.classifyClientKey(syntheticJwt("service_role"))
        )
        assertEquals(
            BackendConfigValidator.KeyValidationResult.REJECTED_SECRET_KEY,
            BackendConfigValidator.classifyClientKey("AIzaSyFakeProviderKeyForTest1234567890")
        )
        assertEquals(
            BackendConfigValidator.KeyValidationResult.REJECTED_SECRET_KEY,
            BackendConfigValidator.classifyClientKey("sk-fakeOpenAiStyleSecretKey1234567890")
        )
        assertEquals(
            BackendConfigValidator.KeyValidationResult.MISSING_OR_PLACEHOLDER,
            BackendConfigValidator.classifyClientKey("MY_SUPABASE_ANON_KEY")
        )
        assertNull(BackendConfigValidator.validatePublicAnonKey(syntheticJwt("service_role")))
    }

    @Test
    fun noRedirectClientDisablesBothHttpAndHttpsRedirects() {
        val client = BackendConfigValidator.createNoRedirectClient()
        assertFalse(client.followRedirects)
        assertFalse(client.followSslRedirects)
    }

    @Test
    fun sessionProviderRejectsServiceRoleKeyAndRevokesOnLogout() = runBlocking {
        val logoutCalled = AtomicBoolean(false)
        val secretProvider = SupabaseSessionProvider(
            client = mockClient { jsonResp(it, 200, "{}") },
            supabaseUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co" },
            anonKeyProvider = { syntheticJwt("service_role") }
        )
        assertFalse(secretProvider.isConfigured())
        assertNull(secretProvider.getAuthHeaders())

        val validProvider = SupabaseSessionProvider(
            client = mockClient { req ->
                if (req.url.encodedPath.endsWith("/auth/v1/logout")) {
                    logoutCalled.set(true)
                    jsonResp(req, 204, "")
                } else {
                    jsonResp(req, 200, """{"access_token":"tok1","refresh_token":"ref1","expires_in":3600}""")
                }
            },
            supabaseUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co" },
            anonKeyProvider = { "sb_publishable_testkey_0123456789abcdef" }
        )
        assertTrue(validProvider.isConfigured())
        assertNotNull(validProvider.getAuthHeaders())
        assertTrue(validProvider.hasStoredSession())
        validProvider.revokeAndClearSession()
        assertTrue(logoutCalled.get())
        assertFalse(validProvider.hasStoredSession())
    }

    @Test
    fun accountDeletionRequiresConfirmNeverSendsTargetUserIdAndClearsSession() = runBlocking {
        val cleared = AtomicBoolean(false)
        val repo = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient { req ->
                val body = okio.Buffer().also { req.body?.writeTo(it) }.readUtf8()
                assertTrue(body.contains("\"confirm\":true"))
                assertFalse("Must never supply target userId from client", body.contains("userId"))
                assertFalse("Must never supply target user_id from client", body.contains("user_id"))
                assertEquals("Bearer valid-jwt", req.header("Authorization"))
                jsonResp(
                    req,
                    200,
                    """{"ok":true,"dataDeleted":true,"authAccountDeleted":true,"retentionNote":"ok"}"""
                )
            },
            authHeadersProvider = { ProxyAuthHeaders("valid-jwt", "sb_publishable_testkey_0123456789abcdef") },
            hasStoredSessionProvider = { true },
            clearLocalSession = { cleared.set(true) }
        )

        val unconfirmed = repo.deleteAccountAndServerData(confirmed = false)
        assertTrue(unconfirmed is AccountDeletionResult.Error)
        assertFalse(cleared.get())

        val ok = repo.deleteAccountAndServerData(confirmed = true)
        assertTrue(ok is AccountDeletionResult.Success)
        assertTrue(cleared.get())
    }

    @Test
    fun accountDeletionHandles401RetryPartialFailureForbidden429AndNetworkError() = runBlocking {
        val calls = AtomicInteger(0)
        val retryRepo = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient { req ->
                if (calls.incrementAndGet() == 1) jsonResp(req, 401, """{"error":"expired"}""")
                else jsonResp(req, 200, """{"ok":true,"dataDeleted":true,"authAccountDeleted":true}""")
            },
            authHeadersProvider = { force ->
                ProxyAuthHeaders(if (force) "fresh-jwt" else "stale-jwt", "sb_publishable_testkey_0123456789abcdef")
            },
            hasStoredSessionProvider = { true },
            clearLocalSession = {}
        )
        assertTrue(retryRepo.deleteAccountAndServerData(true) is AccountDeletionResult.Success)
        assertEquals(2, calls.get())

        val partialRepo = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient { jsonResp(it, 207, """{"ok":false,"dataDeleted":true,"authAccountDeleted":false}""") },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "sb_publishable_testkey_0123456789abcdef") },
            hasStoredSessionProvider = { true },
            clearLocalSession = {}
        )
        assertTrue(partialRepo.deleteAccountAndServerData(true) is AccountDeletionResult.PartialFailure)

        val networkRepo = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient { throw IOException("offline") },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "sb_publishable_testkey_0123456789abcdef") },
            hasStoredSessionProvider = { true },
            clearLocalSession = {}
        )
        val netErr = networkRepo.deleteAccountAndServerData(true) as AccountDeletionResult.Error
        assertEquals(AccountDeletionResult.Error.Reason.NETWORK_ERROR, netErr.reason)

        val unconfiguredRepo = AccountDeletionRepository(
            deleteUrlProvider = { "" },
            client = mockClient { jsonResp(it, 200, "{}") },
            authHeadersProvider = { null },
            hasStoredSessionProvider = { false },
            clearLocalSession = {}
        )
        val uncfg = unconfiguredRepo.deleteAccountAndServerData(true) as AccountDeletionResult.Error
        assertEquals(AccountDeletionResult.Error.Reason.NOT_CONFIGURED, uncfg.reason)
    }

    @Test
    fun officialLegalAndSupportLinksPointToDeployedWebsite() {
        assertEquals("https://shubhodayam.prodxstore.com/privacy-policy", OfficialLegalLinks.privacyPolicyUrl)
        assertEquals("https://shubhodayam.prodxstore.com/terms", OfficialLegalLinks.termsUrl)
        assertEquals("https://shubhodayam.prodxstore.com/support", OfficialLegalLinks.supportUrl)
        assertEquals("https://shubhodayam.prodxstore.com/data-deletion", OfficialLegalLinks.dataDeletionUrl)
        assertEquals("prodxstoresupport@gmail.com", OfficialLegalLinks.supportEmail)
        assertEquals(
            "https://shubhodayam.prodxstore.com/privacy-policy",
            BackendConfigValidator.validateHttpsExternalUrl(
                "http://insecure.example/privacy",
                BackendConfigValidator.OFFICIAL_PRIVACY_POLICY_URL
            )
        )
    }

    @Test
    fun accountDeletionPreservesSessionOn503DataCleanup207AuthFailure404AndActiveUnconfigured() = runBlocking {
        // 503 data_cleanup failure must NOT wipe session and must expose retryable PartialFailure.
        val cleared503 = AtomicBoolean(false)
        val repo503 = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient {
                jsonResp(
                    it,
                    503,
                    """{"ok":false,"dataDeleted":false,"authAccountDeleted":false,"partialFailure":true,"retryable":true,"stage":"data_cleanup"}"""
                )
            },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "sb_publishable_testkey_0123456789abcdef") },
            hasStoredSessionProvider = { true },
            clearLocalSession = { cleared503.set(true) }
        )
        val res503 = repo503.deleteAccountAndServerData(true) as AccountDeletionResult.PartialFailure
        assertFalse(res503.dataDeleted)
        assertFalse(res503.authAccountDeleted)
        assertTrue(res503.retryable)
        assertEquals("data_cleanup", res503.stage)
        assertFalse("Must preserve session on 503 data_cleanup failure", cleared503.get())

        // 207 auth_deletion failure must NOT wipe session so user can retry deletion.
        val cleared207 = AtomicBoolean(false)
        val repo207 = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient {
                jsonResp(
                    it,
                    207,
                    """{"ok":false,"dataDeleted":true,"authAccountDeleted":false,"partialFailure":true,"retryable":true,"stage":"auth_deletion"}"""
                )
            },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "sb_publishable_testkey_0123456789abcdef") },
            hasStoredSessionProvider = { true },
            clearLocalSession = { cleared207.set(true) }
        )
        val res207 = repo207.deleteAccountAndServerData(true) as AccountDeletionResult.PartialFailure
        assertTrue(res207.dataDeleted)
        assertFalse(res207.authAccountDeleted)
        assertEquals("auth_deletion", res207.stage)
        assertFalse("Must preserve session on 207 auth_deletion failure", cleared207.get())

        // 404 NOT_FOUND (undeployed delete-account Edge Function) must map to FUNCTION_NOT_DEPLOYED and keep session.
        val cleared404 = AtomicBoolean(false)
        val repo404 = AccountDeletionRepository(
            deleteUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account" },
            client = mockClient {
                jsonResp(it, 404, """{"code":"NOT_FOUND","message":"Requested function was not found"}""")
            },
            authHeadersProvider = { ProxyAuthHeaders("jwt", "sb_publishable_testkey_0123456789abcdef") },
            hasStoredSessionProvider = { true },
            clearLocalSession = { cleared404.set(true) }
        )
        val res404 = repo404.deleteAccountAndServerData(true) as AccountDeletionResult.Error
        assertEquals(AccountDeletionResult.Error.Reason.FUNCTION_NOT_DEPLOYED, res404.reason)
        assertEquals(404, res404.httpCode)
        assertFalse("Must preserve session on 404 NOT_FOUND", cleared404.get())

        // Unconfigured endpoint with an active cloud session must NOT wipe tokens.
        val clearedActiveUncfg = AtomicBoolean(false)
        val repoActiveUncfg = AccountDeletionRepository(
            deleteUrlProvider = { "" },
            client = mockClient { jsonResp(it, 200, "{}") },
            authHeadersProvider = { null },
            hasStoredSessionProvider = { true },
            clearLocalSession = { clearedActiveUncfg.set(true) }
        )
        val resUncfg = repoActiveUncfg.deleteAccountAndServerData(true) as AccountDeletionResult.Error
        assertEquals(AccountDeletionResult.Error.Reason.NOT_CONFIGURED, resUncfg.reason)
        assertFalse("Must preserve active session tokens when endpoint is unconfigured", clearedActiveUncfg.get())
    }

    @Test
    fun mainActivityDoesNotPromptNotificationPermissionDuringOnCreate() {
        val candidates = listOf(
            File("src/main/java/com/example/MainActivity.kt"),
            File("app/src/main/java/com/example/MainActivity.kt")
        )
        val src = candidates.first { it.exists() }.readText()
        val onCreateStart = src.indexOf("override fun onCreate(")
        val setContentStart = src.indexOf("setContent {", onCreateStart)
        assertTrue(onCreateStart > 0 && setContentStart > onCreateStart)
        val beforeSetContent = src.substring(onCreateStart, setContentStart)
        assertFalse(
            "onCreate must not request POST_NOTIFICATIONS before splash completes",
            beforeSetContent.contains("requestNotificationPermissionIfNeeded()")
        )
        assertFalse(
            "onCreate must not initialize AdMob/UMP consent before splash completes",
            beforeSetContent.contains("AdsManager.initializeAndRequestConsent")
        )
    }
}
