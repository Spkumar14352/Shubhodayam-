package com.example.services

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.BabyGender
import com.example.data.model.Language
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

data class AiBabyName(val name: String, val telugu: String, val meaning: String)

sealed interface BabyNamesAiResult {
    data class Success(val names: List<AiBabyName>) : BabyNamesAiResult
    data object NotConfigured : BabyNamesAiResult
    data object RateLimited : BabyNamesAiResult
    data object Failed : BabyNamesAiResult
}

class GeminiRateLimitException : RuntimeException("Gemini HTTP 429 rate limited")

class BabyNamesAiService(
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
    private val cache = mutableMapOf<String, List<AiBabyName>>()

    suspend fun suggestNames(
        syllable: String,
        gender: BabyGender?,
        language: Language
    ): BabyNamesAiResult = withContext(Dispatchers.IO) {
        val proxyUrl = AiPanditService.resolveHttpsProxy(proxyUrlProvider())
        val authHeaders = if (proxyUrl != null) authHeadersProvider() else null
        val canUseProxy = proxyUrl != null && authHeaders != null
        val rawKey = apiKeyProvider().trim()
        val debugKey = if (isDebugBuild && rawKey.isNotBlank() && rawKey != PLACEHOLDER_KEY) rawKey else ""

        if (!canUseProxy && debugKey.isBlank()) {
            return@withContext BabyNamesAiResult.NotConfigured
        }

        val cacheKey = "${syllable.lowercase()}_${gender?.name ?: "ANY"}_${language.name}"
        requestMutex.withLock {
            cache[cacheKey]?.let { cached ->
                if (cached.isNotEmpty()) return@withLock BabyNamesAiResult.Success(cached)
            }

            try {
                val text = if (canUseProxy) {
                    callProxy(proxyUrl!!, authHeaders!!, syllable, gender, language)
                } else {
                    callGemini(debugKey, buildPrompt(syllable, gender, language))
                }
                val names = parseNames(text).filter { startsWithSyllableConsonant(it.name, syllable) }
                if (names.isEmpty()) {
                    BabyNamesAiResult.Failed
                } else {
                    cache[cacheKey] = names
                    BabyNamesAiResult.Success(names)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: GeminiRateLimitException) {
                runCatching { Log.w(TAG, "Baby name AI request rate-limited (HTTP 429)") }
                BabyNamesAiResult.RateLimited
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "Baby name AI request failed (${e.javaClass.simpleName})") }
                BabyNamesAiResult.Failed
            }
        }
    }

    private fun callProxy(
        proxyUrl: String,
        authHeaders: ProxyAuthHeaders,
        syllable: String,
        gender: BabyGender?,
        language: Language
    ): String {
        val who = when (gender) {
            BabyGender.BOY -> "boys"
            BabyGender.GIRL -> "girls"
            BabyGender.UNISEX -> "either boys or girls (unisex names)"
            null -> "boys or girls"
        }
        val body = JSONObject()
            .put("task", "baby_names")
            .put("language", if (language == Language.TELUGU) "te" else "en")
            .put("syllable", syllable.trim())
            .put("gender", who)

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

    private fun buildPrompt(syllable: String, gender: BabyGender?, language: Language): String {
        val who = when (gender) {
            BabyGender.BOY -> "boys"
            BabyGender.GIRL -> "girls"
            BabyGender.UNISEX -> "either boys or girls (unisex names)"
            null -> "boys or girls"
        }
        val meaningLanguage = if (language == Language.TELUGU) "Telugu" else "English"
        return """
            Suggest 20 Telugu or Sanskrit baby names for $who whose first syllable sounds like "$syllable".
            Only use real names with a widely accepted meaning. Do not invent names or meanings.
            Return only a JSON array of 20 objects with these keys:
            "name" (in English letters), "telugu" (in Telugu script), "meaning" (a few words in $meaningLanguage).
        """.trimIndent()
    }

    private fun callGemini(apiKey: String, prompt: String): String {
        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.6)
                    .put("responseMimeType", "application/json")
            )

        val request = Request.Builder()
            .url(baseUrl)
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429) throw GeminiRateLimitException()
            if (!response.isSuccessful) throw RuntimeException("Gemini HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return json.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts").getJSONObject(0)
                .getString("text")
        }
    }

    companion object {
        private const val TAG = "BabyNamesAiService"
        private const val MODEL = "gemini-2.5-flash"
        private const val DEFAULT_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
        private const val PLACEHOLDER_KEY = "MY_GEMINI_API_KEY"

        private val defaultClient: OkHttpClient by lazy {
            com.example.data.repository.BackendConfigValidator.createNoRedirectClient(
                connectTimeoutSec = 10L,
                readTimeoutSec = 45L
            )
        }

        internal fun parseNames(text: String): List<AiBabyName> {
            val start = text.indexOf('[')
            val end = text.lastIndexOf(']')
            if (start < 0 || end <= start) return emptyList()
            val array = JSONArray(text.substring(start, end + 1))
            return (0 until array.length())
                .mapNotNull(array::optJSONObject)
                .map {
                    AiBabyName(
                        name = it.optString("name").trim(),
                        telugu = it.optString("telugu").trim(),
                        meaning = it.optString("meaning").trim()
                    )
                }
                .filter { it.name.isNotEmpty() && it.telugu.isNotEmpty() && it.meaning.isNotEmpty() }
                .distinctBy { it.name.lowercase() }
        }

        /** Spellings of the vowel vary (Keerthi/Ki), so only the opening consonant is checked. */
        internal fun startsWithSyllableConsonant(name: String, syllable: String): Boolean =
            syllable.isNotEmpty() && name.firstOrNull()?.equals(syllable.first(), ignoreCase = true) == true
    }
}
