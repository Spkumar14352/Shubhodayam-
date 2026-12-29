package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProxyAuthHeaders(
    val bearerJwt: String,
    val anonKey: String? = null
)

/**
 * Establishes and refreshes a per-install Supabase Auth session JWT (`Authorization: Bearer <jwt>`)
 * when optional HTTPS [SUPABASE_URL] and public [SUPABASE_ANON_KEY] are configured.
 *
 * When unconfigured (blank), returns `null` immediately with zero network calls so all callers
 * operate smoothly via offline fallbacks. Never uses static secrets embedded in APK bytecode.
 */
class SupabaseSessionProvider(
    private val prefs: SharedPreferences? = null,
    private val secureStorage: SecureSessionStorage? = null,
    private val client: OkHttpClient = defaultClient,
    private val supabaseUrlProvider: () -> String = {
        runCatching { BuildConfig.SUPABASE_URL }.getOrDefault("")
    },
    private val anonKeyProvider: () -> String = {
        runCatching { BuildConfig.SUPABASE_ANON_KEY }.getOrDefault("")
    },
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedRefreshToken: String? = null

    @Volatile
    private var cachedExpiresAtMs: Long = 0L

    fun isConfigured(): Boolean {
        val baseUrl = BackendConfigValidator.validateSupabaseBaseUrl(supabaseUrlProvider()) ?: return false
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider()) ?: return false
        return baseUrl.isHttps && anonKey.isNotEmpty()
    }

    suspend fun getAuthHeaders(forceRefresh: Boolean = false): ProxyAuthHeaders? = withContext(Dispatchers.IO) {
        val baseUrl = BackendConfigValidator.validateSupabaseBaseUrl(supabaseUrlProvider()) ?: return@withContext null
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider()) ?: return@withContext null

        mutex.withLock {
            loadFromStorageIfNeeded()

            if (!forceRefresh) {
                val currentToken = cachedAccessToken
                if (!currentToken.isNullOrBlank() && nowMs() + EXPIRY_LEEWAY_MS < cachedExpiresAtMs) {
                    return@withLock ProxyAuthHeaders(bearerJwt = currentToken, anonKey = anonKey)
                }
            } else {
                cachedAccessToken = null
                cachedExpiresAtMs = 0L
            }

            val refresh = cachedRefreshToken
            val refreshed = if (!refresh.isNullOrBlank()) {
                requestSession(
                    url = baseUrl.newBuilder()
                        .addPathSegments("auth/v1/token")
                        .addQueryParameter("grant_type", "refresh_token")
                        .build(),
                    anonKey = anonKey,
                    payload = JSONObject().put("refresh_token", refresh)
                )
            } else {
                null
            }

            val session = refreshed ?: requestSession(
                url = baseUrl.newBuilder()
                    .addPathSegments("auth/v1/signup")
                    .build(),
                anonKey = anonKey,
                payload = JSONObject()
            )

            if (session != null) {
                persistSession(session)
                ProxyAuthHeaders(bearerJwt = session.accessToken, anonKey = anonKey)
            } else {
                null
            }
        }
    }

    private fun loadFromStorageIfNeeded() {
        if (cachedAccessToken != null) return
        if (secureStorage != null) {
            val loaded = secureStorage.load() ?: return
            cachedAccessToken = loaded.accessToken
            cachedRefreshToken = loaded.refreshToken
            cachedExpiresAtMs = loaded.expiresAtMs
            return
        }
        if (prefs == null) return
        cachedAccessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
        cachedRefreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
        cachedExpiresAtMs = prefs.getLong(KEY_EXPIRES_AT_MS, 0L)
    }

    private fun persistSession(session: SessionTokens) {
        cachedAccessToken = session.accessToken
        cachedRefreshToken = session.refreshToken
        cachedExpiresAtMs = session.expiresAtMs
        if (secureStorage != null) {
            secureStorage.save(
                StoredSessionTokens(
                    accessToken = session.accessToken,
                    refreshToken = session.refreshToken,
                    expiresAtMs = session.expiresAtMs
                )
            )
            return
        }
        prefs?.edit()
            ?.putString(KEY_ACCESS_TOKEN, session.accessToken)
            ?.putString(KEY_REFRESH_TOKEN, session.refreshToken)
            ?.putLong(KEY_EXPIRES_AT_MS, session.expiresAtMs)
            ?.apply()
    }

    fun hasStoredSession(): Boolean {
        loadFromStorageIfNeeded()
        return !cachedAccessToken.isNullOrBlank() || !cachedRefreshToken.isNullOrBlank()
    }

    /** Returns the authenticated user ID (`sub` claim) from the cached Supabase JWT, or null. */
    fun currentUserId(): String? {
        loadFromStorageIfNeeded()
        return decodeJwtSubject(cachedAccessToken)
    }

    suspend fun revokeAndClearSession() = withContext(Dispatchers.IO) {
        val baseUrl = BackendConfigValidator.validateSupabaseBaseUrl(supabaseUrlProvider())
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider())
        val token = mutex.withLock {
            loadFromStorageIfNeeded()
            cachedAccessToken
        }
        if (baseUrl != null && anonKey != null && !token.isNullOrBlank()) {
            runCatching {
                val req = Request.Builder()
                    .url(baseUrl.newBuilder().addPathSegments("auth/v1/logout").build())
                    .header("Authorization", "Bearer $token")
                    .header("apikey", anonKey)
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { /* best effort server logout */ }
            }
        }
        mutex.withLock { clearSession() }
    }

    fun clearSession() {
        cachedAccessToken = null
        cachedRefreshToken = null
        cachedExpiresAtMs = 0L
        secureStorage?.clear()
        prefs?.edit()?.clear()?.apply()
    }

    private fun requestSession(
        url: HttpUrl,
        anonKey: String,
        payload: JSONObject
    ): SessionTokens? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    runCatching { Log.w(TAG, "Auth session request returned HTTP ${response.code}") }
                    return null
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val accessToken = json.optString("access_token").trim()
                if (accessToken.isEmpty()) return null
                val refreshToken = json.optString("refresh_token").trim().ifEmpty { null }
                val expiresInSec = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
                SessionTokens(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtMs = nowMs() + expiresInSec * 1000L
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Auth session request failed (${e.javaClass.simpleName})") }
            null
        }
    }

    private data class SessionTokens(
        val accessToken: String,
        val refreshToken: String?,
        val expiresAtMs: Long
    )

    companion object {
        private const val TAG = "SupabaseSessionProvider"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT_MS = "expires_at_ms"
        private const val EXPIRY_LEEWAY_MS = 60_000L

        @Volatile
        private var sharedInstance: SupabaseSessionProvider? = null

        private val defaultClient: OkHttpClient by lazy {
            BackendConfigValidator.createNoRedirectClient(connectTimeoutSec = 10L, readTimeoutSec = 15L)
        }

        fun init(context: Context) {
            if (sharedInstance != null) return
            sharedInstance = SupabaseSessionProvider(
                secureStorage = SecureSessionStorage.create(context.applicationContext)
            )
        }

        fun isDefaultConfigured(): Boolean =
            (sharedInstance ?: SupabaseSessionProvider()).isConfigured()

        fun hasDefaultStoredSession(): Boolean =
            (sharedInstance ?: SupabaseSessionProvider()).hasStoredSession()

        fun defaultCurrentUserId(): String? =
            (sharedInstance ?: SupabaseSessionProvider()).currentUserId()

        suspend fun defaultAuthHeaders(forceRefresh: Boolean = false): ProxyAuthHeaders? =
            (sharedInstance ?: SupabaseSessionProvider()).getAuthHeaders(forceRefresh)

        suspend fun defaultRevokeAndClearSession() {
            (sharedInstance ?: SupabaseSessionProvider()).revokeAndClearSession()
        }

        fun defaultClearSession() {
            (sharedInstance ?: SupabaseSessionProvider()).clearSession()
        }

        internal fun decodeJwtSubject(jwt: String?): String? {
            if (jwt.isNullOrBlank()) return null
            return try {
                val parts = jwt.split('.')
                if (parts.size != 3) return null
                val payloadBytes = java.util.Base64.getUrlDecoder().decode(parts[1])
                val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
                json.optString("sub").trim().takeIf { it.isNotEmpty() }
            } catch (_: Exception) {
                null
            }
        }

        internal fun resetForTest() {
            sharedInstance = null
        }

        internal fun resolveHttpsBaseUrl(raw: String): HttpUrl? =
            BackendConfigValidator.validateSupabaseBaseUrl(raw)
    }
}
