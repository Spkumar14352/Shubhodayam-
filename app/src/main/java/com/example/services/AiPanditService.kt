package com.example.services

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.Language
import com.example.data.model.Rasi
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SupabaseSessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class AiPanditFallbackReason {
    NOT_CONFIGURED,
    RATE_LIMITED,
    FAILED
}

sealed interface AiPanditResult {
    val text: String

    data class Success(override val text: String) : AiPanditResult
    data class OfflineFallback(
        override val text: String,
        val reason: AiPanditFallbackReason
    ) : AiPanditResult
}

/**
 * Generates traditional Vedic Panchangam & cultural Q&A responses via the HTTPS AI proxy
 * (or Gemini directly in debug builds when proxy is unset), with Mutex deduplication,
 * HTTP 429 cooldown, strict CancellationException propagation, and curated offline fallbacks.
 */
class AiPanditService(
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

    @Volatile
    private var rateLimitedUntilMs: Long = 0L

    suspend fun ask(
        question: String,
        language: Language,
        userRasi: Rasi,
        panchangSummary: String = ""
    ): AiPanditResult = withContext(Dispatchers.IO) {
        val trimmedQuestion = question.trim()
        val isTelugu = language == Language.TELUGU
        val fallbackAnswer = curatedFallback(trimmedQuestion, isTelugu, userRasi)

        val proxyUrl = resolveHttpsProxy(proxyUrlProvider())
        val authHeaders = if (proxyUrl != null) authHeadersProvider() else null
        val canUseProxy = proxyUrl != null && authHeaders != null
        val rawKey = apiKeyProvider().trim()
        val debugKey = if (isDebugBuild && rawKey.isNotBlank() && rawKey != PLACEHOLDER_KEY) rawKey else ""

        if (!canUseProxy && debugKey.isBlank()) {
            return@withContext AiPanditResult.OfflineFallback(
                text = fallbackAnswer,
                reason = AiPanditFallbackReason.NOT_CONFIGURED
            )
        }

        if (System.currentTimeMillis() < rateLimitedUntilMs) {
            return@withContext AiPanditResult.OfflineFallback(
                text = fallbackAnswer,
                reason = AiPanditFallbackReason.RATE_LIMITED
            )
        }

        requestMutex.withLock {
            if (System.currentTimeMillis() < rateLimitedUntilMs) {
                return@withLock AiPanditResult.OfflineFallback(
                    text = fallbackAnswer,
                    reason = AiPanditFallbackReason.RATE_LIMITED
                )
            }

            try {
                val reply = if (canUseProxy) {
                    callProxyApi(proxyUrl!!, authHeaders!!, trimmedQuestion, language, userRasi, panchangSummary)
                } else {
                    callGeminiApi(debugKey, trimmedQuestion, language, userRasi, panchangSummary)
                }
                val cleaned = cleanReply(reply)
                if (cleaned.isBlank()) {
                    AiPanditResult.OfflineFallback(fallbackAnswer, AiPanditFallbackReason.FAILED)
                } else {
                    AiPanditResult.Success(cleaned)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: GeminiRateLimitException) {
                rateLimitedUntilMs = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
                runCatching { Log.w(TAG, "AI Pandit request rate-limited (HTTP 429)") }
                AiPanditResult.OfflineFallback(fallbackAnswer, AiPanditFallbackReason.RATE_LIMITED)
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "AI Pandit request failed (${e.javaClass.simpleName})") }
                AiPanditResult.OfflineFallback(fallbackAnswer, AiPanditFallbackReason.FAILED)
            }
        }
    }

    private fun callProxyApi(
        proxyUrl: String,
        authHeaders: ProxyAuthHeaders,
        question: String,
        language: Language,
        userRasi: Rasi,
        panchangSummary: String
    ): String {
        val body = JSONObject()
            .put("task", "pandit")
            .put("language", if (language == Language.TELUGU) "te" else "en")
            .put("question", question)
            .put("rasiName", if (language == Language.TELUGU) userRasi.nameTe else userRasi.nameEn)
            .put("panchangSummary", panchangSummary)

        val request = Request.Builder()
            .url(proxyUrl)
            .header("Authorization", "Bearer ${authHeaders.bearerJwt}")
            .apply { authHeaders.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) } }
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429) throw GeminiRateLimitException()
            if (!response.isSuccessful) throw RuntimeException("AI proxy HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return json.optString("text", "")
        }
    }

    private fun callGeminiApi(
        apiKey: String,
        question: String,
        language: Language,
        userRasi: Rasi,
        panchangSummary: String
    ): String {
        val targetLang = if (language == Language.TELUGU) "Telugu (natural Telugu script)" else "English"
        val rasiName = if (language == Language.TELUGU) userRasi.nameTe else userRasi.nameEn
        val contextLine = if (panchangSummary.isNotBlank()) "Today's Panchangam context: $panchangSummary\n" else ""
        val prompt = """
            You are a respectful, knowledgeable Telugu Vedic & cultural scholar assisting users of the Shubhodaya Panchangam app.
            Answer the user's question in $targetLang in 2 to 4 concise sentences (under 110 words).
            User's selected Rasi: $rasiName.
            $contextLine
            Safety & policy rules:
            1. Keep advice traditional, culturally accurate, warm, and grounded in Panchangam/festivals/slokas/Vedic tradition.
            2. Do NOT provide medical, legal, financial, or emergency advice.
            3. Do NOT make fearful predictions, curses, or guaranteed supernatural promises.
            4. Output plain text only (no markdown headings or code blocks).

            Question: $question
        """.trimIndent()

        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.5)
                    .put("maxOutputTokens", 260)
            )
        }

        val request = Request.Builder()
            .url(baseUrl)
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429) throw GeminiRateLimitException()
            if (!response.isSuccessful) throw RuntimeException("Gemini HTTP ${response.code}")

            val respBody = response.body?.string() ?: throw RuntimeException("Empty response")
            val jsonResp = JSONObject(respBody)
            val candidates = jsonResp.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            if (parts.length() == 0) return ""
            return parts.getJSONObject(0).optString("text", "")
        }
    }

    private fun cleanReply(raw: String): String =
        raw.trim().trim('"', '`')

    companion object {
        private const val TAG = "AiPanditService"
        private const val PLACEHOLDER_KEY = "MY_GEMINI_API_KEY"
        private const val RATE_LIMIT_COOLDOWN_MS = 60_000L
        private const val DEFAULT_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

        private val defaultClient: OkHttpClient by lazy {
            com.example.data.repository.BackendConfigValidator.createNoRedirectClient(
                connectTimeoutSec = 10L,
                readTimeoutSec = 15L
            )
        }

        internal fun resolveHttpsProxy(raw: String): String? =
            com.example.data.repository.BackendConfigValidator
                .validateFunctionUrl(raw, com.example.data.repository.BackendConfigValidator.PATH_AI_PROXY)
                ?.toString()

        internal fun curatedFallback(query: String, isTe: Boolean, userRasi: Rasi): String {
            val q = query.lowercase()
            return if (isTe) {
                when {
                    q.contains("ముహూర్తం") || q.contains("మంచి సమయం") || q.contains("పంచాంగం") ->
                        "నేటి అభిజిత్ ముహూర్తం ఉదయం 11:45 నుండి మధ్యాహ్నం 12:32 వరకు అత్యంత శ్రేష్టం. ఈ సమయంలో చేపట్టిన నూతన పనులు, ప్రయాణాలు మరియు ఒప్పందాలు నిర్విఘ్నంగా పూర్తవుతాయి. రాహుకాలం సమయంలో ముఖ్యమైన కార్యాలను నివారించండి."
                    q.contains("ఉపవాసం") || q.contains("ఏకాదశి") || q.contains("కార్తీక") ->
                        "ఏకాదశి మరియు పవిత్ర వ్రత నియమాలు: దశమి నాటి రాత్రి నుండే అల్పాహారం తీసుకోవాలి. వ్రత దినమున సూర్యోదయానికి ముందే స్నానమాచరించి తులసీదళాలతో శ్రీమహావిష్ణువును పూజించాలి. మరుసటి రోజు ద్వాదశి నాడు పారణ చేసి వ్రత దీక్షను ముగించాలి."
                    q.contains("రాశి") || q.contains(userRasi.nameTe) ->
                        "${userRasi.nameTe} రాశి వారికి ఈ వారం అనుకూలంగా ఉంది. మీ అధిపతి ${userRasi.rulingPlanetTe} అనుగ్రహంతో నిలిచిపోయిన పనులు సానుకూలమవుతాయి. అదృష్ట సంఖ్య: ${userRasi.luckyNumber}, అనుకూల రంగు: ${userRasi.luckyColorTe}. నిత్యం ఇష్టదేవతారాధన మరియు దీపారాధన శ్రేయస్కరం."
                    else ->
                        "మీ ధర్మ సందేహం శ్లాఘనీయం. వేద వాఙ్మయం ప్రకారం, ఏ సత్కార్యానికైనా ప్రశాంతమైన మనస్సు, ధర్మవర్తన మరియు సద్గుణములు ముఖ్యం. మీ నిత్య దినచర్యలో గాయత్రీ మంత్రం లేదా శివ/విష్ణు నామస్మరణ చేయండి. మీకు సదా శుభం కలుగుగాక! ఓం శాంతిః శాంతిః శాంతిః."
                }
            } else {
                when {
                    q.contains("muhurtham") || q.contains("time") || q.contains("good") || q.contains("panchang") ->
                        "Today's Abhijit Muhurtham around midday (approx. 11:45 AM – 12:32 PM) is traditionally auspicious for new initiatives and travel. Please refer to the Panchangam tab for exact city timings and avoid starting critical tasks during Rahu Kalam."
                    q.contains("fast") || q.contains("ekadasi") || q.contains("vrat") || q.contains("karthika") ->
                        "Ekadashi and traditional vrat guidelines: Take light meals the evening prior, bathe before sunrise, offer prayers with Tulasi leaves, and conclude the fast during Parana hours the following morning."
                    q.contains("rahu") ->
                        "Rahu Kalam is traditionally observed as a period for quiet reflection or routine duties rather than starting new ventures, weddings, or major journeys."
                    else ->
                        "According to Vedic philosophy, steady devotion, righteousness, and peaceful perseverance bring harmony to daily life. Reciting morning prayers or your Ishta Devata slokas cultivates calm focus and gratitude."
                }
            }
        }
    }
}
