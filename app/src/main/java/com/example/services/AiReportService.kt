package com.example.services

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.Language
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SupabaseSessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class AiReportReason(val key: String, val labelTe: String, val labelEn: String) {
    INACCURATE("inaccurate", "సమాచారం తప్పుగా ఉంది", "Inaccurate"),
    INAPPROPRIATE("inappropriate", "అనుచితమైన కంటెంట్", "Inappropriate"),
    OFFENSIVE("offensive", "అభ్యంతరకరం", "Offensive"),
    MISLEADING("misleading", "తప్పుదారి పట్టిస్తోంది", "Misleading"),
    OTHER("other", "ఇతర కారణం", "Other")
}

enum class AiReportFeature(val key: String) {
    PANDIT("pandit"),
    BABY_NAMES("baby_names"),
    GREETING("greeting"),
    INVITATION("invitation")
}

sealed interface AiReportResult {
    data class Submitted(val reportId: String?) : AiReportResult
    data class QueuedLocally(val queueSize: Int) : AiReportResult
    data class Invalid(val message: String) : AiReportResult
}

data class PendingAiReport(
    val feature: String,
    val reason: String,
    val excerpt: String,
    val note: String,
    val language: String,
    val sourceKind: String,
    val createdAtMs: Long
)

/**
 * Handles in-app AI content reporting (Google Play GenAI Policy compliance).
 * Sends validated reports over HTTPS to the authenticated Supabase `ai-proxy` endpoint
 * (`task: "report"`). If offline, unconfigured, or backend migration is pending, queues
 * the report in a bounded local store (excluded from cloud backups) so user feedback is
 * never falsely marked as "sent to Google" or silently dropped.
 */
class AiReportService(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    ),
    private val client: OkHttpClient = defaultClient,
    private val proxyUrlProvider: () -> String = {
        runCatching { BuildConfig.AI_PROXY_URL }.getOrDefault("")
    },
    private val authHeadersProvider: suspend () -> ProxyAuthHeaders? = {
        SupabaseSessionProvider.defaultAuthHeaders()
    }
) {
    suspend fun submitReport(
        feature: AiReportFeature,
        reason: AiReportReason,
        excerpt: String,
        note: String,
        language: Language,
        isOfflineFallback: Boolean
    ): AiReportResult = withContext(Dispatchers.IO) {
        val cleanExcerpt = excerpt.replace(CONTROL_CHARS_REGEX, " ").trim().take(MAX_EXCERPT_LEN)
        val cleanNote = note.replace(CONTROL_CHARS_REGEX, " ").trim().take(MAX_NOTE_LEN)
        if (cleanExcerpt.isEmpty()) {
            return@withContext AiReportResult.Invalid("Cannot submit an empty response report.")
        }

        val langCode = if (language == Language.TELUGU) "te" else "en"
        val sourceKind = if (isOfflineFallback) "offline_fallback" else "ai"

        val report = PendingAiReport(
            feature = feature.key,
            reason = reason.key,
            excerpt = cleanExcerpt,
            note = cleanNote,
            language = langCode,
            sourceKind = sourceKind,
            createdAtMs = System.currentTimeMillis()
        )

        val proxyUrl = AiPanditService.resolveHttpsProxy(proxyUrlProvider())
        val authHeaders = if (proxyUrl != null) authHeadersProvider() else null

        if (proxyUrl != null && authHeaders != null) {
            try {
                val payload = JSONObject()
                    .put("task", "report")
                    .put("feature", report.feature)
                    .put("reason", report.reason)
                    .put("excerpt", report.excerpt)
                    .put("note", report.note)
                    .put("language", report.language)
                    .put("sourceKind", report.sourceKind)

                val request = Request.Builder()
                    .url(proxyUrl)
                    .header("Authorization", "Bearer ${authHeaders.bearerJwt}")
                    .apply { authHeaders.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) } }
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                        val reportId = json?.optString("reportId")?.takeIf { it.isNotBlank() }
                        return@withContext AiReportResult.Submitted(reportId)
                    } else {
                        runCatching { Log.w(TAG, "AI report endpoint returned HTTP ${response.code}; queueing locally") }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "AI report submission failed (${e.javaClass.simpleName}); queueing locally") }
            }
        }

        val queueSize = enqueueLocally(report)
        AiReportResult.QueuedLocally(queueSize)
    }

    fun getQueuedReports(): List<PendingAiReport> {
        val raw = prefs?.getString(KEY_QUEUE, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                PendingAiReport(
                    feature = obj.optString("feature"),
                    reason = obj.optString("reason"),
                    excerpt = obj.optString("excerpt"),
                    note = obj.optString("note"),
                    language = obj.optString("language"),
                    sourceKind = obj.optString("sourceKind", "ai"),
                    createdAtMs = obj.optLong("createdAtMs", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun enqueueLocally(report: PendingAiReport): Int {
        val p = prefs ?: return 0
        val current = getQueuedReports().toMutableList()
        current.add(report)
        val bounded = current.takeLast(MAX_QUEUE_SIZE)

        val array = JSONArray()
        bounded.forEach { r ->
            array.put(
                JSONObject()
                    .put("feature", r.feature)
                    .put("reason", r.reason)
                    .put("excerpt", r.excerpt)
                    .put("note", r.note)
                    .put("language", r.language)
                    .put("sourceKind", r.sourceKind)
                    .put("createdAtMs", r.createdAtMs)
            )
        }
        p.edit().putString(KEY_QUEUE, array.toString()).apply()
        return bounded.size
    }

    fun clearQueue() {
        prefs?.edit()?.remove(KEY_QUEUE)?.apply()
    }

    companion object {
        private const val TAG = "AiReportService"
        const val PREFS_NAME = "shubhodaya_ai_reports_queue"
        private const val KEY_QUEUE = "pending_reports_json"
        const val MAX_EXCERPT_LEN = 600
        const val MAX_NOTE_LEN = 400
        const val MAX_QUEUE_SIZE = 25
        private val CONTROL_CHARS_REGEX = Regex("[\\u0000-\\u001F\\u007F]")

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }
}
