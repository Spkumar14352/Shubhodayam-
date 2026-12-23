package com.example.services

import android.util.Log
import com.example.BuildConfig
import com.example.data.invitation.Invitation
import com.example.data.invitation.Occasion
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SupabaseSessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface InvitationAiResult {
    data class Success(val text: String) : InvitationAiResult
    data object NotConfigured : InvitationAiResult
    data object RateLimited : InvitationAiResult
    data object Failed : InvitationAiResult
}

/** Asks Gemini for a short, traditional invitation paragraph built only from the user's details. */
class InvitationAiService(
    private val client: OkHttpClient = defaultClient,
    private val apiKeyProvider: () -> String = {
        runCatching { BuildConfig.GEMINI_API_KEY }.getOrDefault("")
    },
    private val baseUrl: String = DEFAULT_ENDPOINT,
    private val proxyUrlProvider: () -> String = {
        runCatching { BuildConfig.AI_PROXY_URL }.getOrDefault("")
    },
    private val authHeadersProvider: suspend () -> ProxyAuthHeaders? = {
        SupabaseSessionProvider.defaultAuthHeaders()
    },
    private val isDebugBuild: Boolean = BuildConfig.DEBUG
) {
    private val requestMutex = Mutex()

    suspend fun write(invitation: Invitation, telugu: Boolean): InvitationAiResult = withContext(Dispatchers.IO) {
        val proxyUrl = AiPanditService.resolveHttpsProxy(proxyUrlProvider())
        val authHeaders = if (proxyUrl != null) authHeadersProvider() else null
        val canUseProxy = proxyUrl != null && authHeaders != null
        val rawKey = apiKeyProvider().trim()
        val debugKey = if (isDebugBuild && rawKey.isNotBlank() && rawKey != PLACEHOLDER_KEY) rawKey else ""

        if (!canUseProxy && debugKey.isBlank()) {
            return@withContext InvitationAiResult.NotConfigured
        }

        requestMutex.withLock {
            try {
                val raw = if (canUseProxy) {
                    callProxy(proxyUrl!!, authHeaders!!, invitation, telugu)
                } else {
                    callGemini(debugKey, prompt(invitation, telugu))
                }
                val text = limitWords(raw, MAX_WORDS)
                if (text.isBlank()) InvitationAiResult.Failed else InvitationAiResult.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (_: GeminiRateLimitException) {
                runCatching { Log.w(TAG, "Invitation AI request rate-limited (HTTP 429)") }
                InvitationAiResult.RateLimited
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "Invitation AI request failed (${e.javaClass.simpleName})") }
                InvitationAiResult.Failed
            }
        }
    }

    private fun formatDetails(invitation: Invitation): String = listOfNotNull(
        "Occasion: ${invitation.occasion.nameEn}",
        invitation.primaryName.takeIf { it.isNotBlank() }?.let {
            (if (invitation.occasion == Occasion.WEDDING) "Bride: " else "Name: ") + it +
                invitation.primaryParents.takeIf { p -> p.isNotBlank() }?.let { p -> " (parents: $p)" }.orEmpty()
        },
        invitation.secondaryName.takeIf { it.isNotBlank() && invitation.occasion == Occasion.WEDDING }?.let {
            "Groom: $it" + invitation.secondaryParents.takeIf { p -> p.isNotBlank() }?.let { p -> " (parents: $p)" }.orEmpty()
        },
        invitation.date?.let { "Date: $it" + (invitation.time?.let { t -> " at $t" } ?: "") },
        invitation.venueName.takeIf { it.isNotBlank() }?.let { "Venue: $it" }
    ).joinToString("\n")

    private fun callProxy(
        proxyUrl: String,
        authHeaders: ProxyAuthHeaders,
        invitation: Invitation,
        telugu: Boolean
    ): String {
        val body = JSONObject()
            .put("task", "invitation")
            .put("language", if (telugu) "te" else "en")
            .put("occasion", invitation.occasion.nameEn)
            .put("details", formatDetails(invitation))

        val request = Request.Builder()
            .url(proxyUrl)
            .header("Authorization", "Bearer ${authHeaders.bearerJwt}")
            .apply { authHeaders.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) } }
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429) throw GeminiRateLimitException()
            if (!response.isSuccessful) throw RuntimeException("AI proxy HTTP ${response.code}")
            return JSONObject(response.body?.string().orEmpty()).optString("text", "")
        }
    }

    private fun prompt(invitation: Invitation, telugu: Boolean): String {
        val details = formatDetails(invitation)
        val language = if (telugu) "Telugu (in Telugu script)" else "English"
        return """
            Write a traditional, warm and respectful invitation paragraph in $language for this family function.
            Use at most $MAX_WORDS words. Use only the details below; do not invent names, dates or places.
            Output only the paragraph, with no title, quotes or markdown.

            $details
        """.trimIndent()
    }

    private fun callGemini(apiKey: String, prompt: String): String {
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("temperature", 0.7))
        val request = Request.Builder()
            .url(baseUrl)
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 429) throw GeminiRateLimitException()
            if (!response.isSuccessful) throw RuntimeException("Gemini HTTP ${response.code}")
            return JSONObject(response.body?.string().orEmpty())
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                .getString("text")
        }
    }

    companion object {
        private const val TAG = "InvitationAiService"
        private const val MODEL = "gemini-2.5-flash"
        private const val DEFAULT_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
        private const val PLACEHOLDER_KEY = "MY_GEMINI_API_KEY"
        const val MAX_WORDS = 60

        private val defaultClient: OkHttpClient by lazy {
            com.example.data.repository.BackendConfigValidator.createNoRedirectClient(
                connectTimeoutSec = 10L,
                readTimeoutSec = 45L
            )
        }

        /** Trims quotes and markdown and cuts to [max] words. */
        internal fun limitWords(text: String, max: Int): String {
            val words = text.trim().trim('"', '“', '”', '*', '`').split(Regex("\\s+")).filter { it.isNotEmpty() }
            return words.take(max).joinToString(" ")
        }
    }
}
