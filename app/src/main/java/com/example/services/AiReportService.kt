package com.example.services

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.Language
import com.example.data.repository.AndroidKeystoreSessionCipher
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SessionCipher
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
import java.util.UUID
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

enum class AiReportStatus {
    PENDING,
    SUBMITTED,
    FAILED
}

sealed interface AiReportResult {
    data class Submitted(
        val reportId: String?,
        val idempotencyKey: String = "",
        val deduplicated: Boolean = false
    ) : AiReportResult

    data class QueuedLocally(
        val queueSize: Int,
        val idempotencyKey: String = "",
        val status: AiReportStatus = AiReportStatus.PENDING
    ) : AiReportResult

    data class Failed(
        val message: String,
        val idempotencyKey: String,
        val httpCode: Int? = null
    ) : AiReportResult

    data class Invalid(val message: String) : AiReportResult
}

data class PendingAiReport(
    val feature: String,
    val reason: String,
    val excerpt: String,
    val note: String,
    val language: String,
    val sourceKind: String,
    val createdAtMs: Long,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val status: AiReportStatus = AiReportStatus.PENDING,
    val attemptCount: Int = 0,
    val lastAttemptAtMs: Long = 0L,
    val lastError: String? = null,
    val serverReportId: String? = null,
    val isPersonalized: Boolean = false
)

data class AiReportSyncOutcome(
    val submitted: Int,
    val remainingPending: Int,
    val failed: Int,
    val skippedUnconfigured: Boolean
)

private sealed interface DeliveryOutcome {
    data class Accepted(val reportId: String?, val deduplicated: Boolean) : DeliveryOutcome
    data class TransientFailure(val errorCode: String) : DeliveryOutcome
    data class PermanentFailure(val httpCode: Int, val errorCode: String) : DeliveryOutcome
}

/**
 * Handles in-app AI content reporting (Google Play GenAI Policy compliance).
 * - Sends validated reports over HTTPS to the authenticated Supabase `ai-proxy` endpoint
 *   (`task: "report"`) with a stable `clientReportId` idempotency key to prevent duplicates.
 * - Persists offline/retryable reports encrypted via Android Keystore AES-256-GCM in
 *   `shubhodaya_ai_reports_queue` (excluded from Auto Backup / D2D transfer).
 * - Automatically migrates and wipes any legacy plaintext queue entries.
 * - Schedules background WorkManager sync (`AiReportSyncScheduler`) with network constraints
 *   and exponential backoff, distinguishing `PENDING`, `SUBMITTED`, and `FAILED` states.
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
    },
    private val cipher: SessionCipher = AndroidKeystoreSessionCipher(KEYSTORE_ALIAS),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onPendingEnqueued: (() -> Unit)? = context?.applicationContext?.let { appCtx ->
        { AiReportSyncScheduler.enqueue(appCtx) }
    }
) {
    private val queueMutex = Mutex()

    suspend fun submitReport(
        feature: AiReportFeature,
        reason: AiReportReason,
        excerpt: String,
        note: String,
        language: Language,
        isOfflineFallback: Boolean,
        isPersonalized: Boolean = false
    ): AiReportResult = withContext(Dispatchers.IO) {
        val cleanExcerpt = if (isPersonalized) {
            REDACTED_PERSONALIZED_EXCERPT
        } else {
            excerpt.replace(CONTROL_CHARS_REGEX, " ").trim().take(MAX_EXCERPT_LEN)
        }
        val cleanNote = note.replace(CONTROL_CHARS_REGEX, " ").trim().take(MAX_NOTE_LEN)
        if (cleanExcerpt.isEmpty()) {
            return@withContext AiReportResult.Invalid("Cannot submit an empty response report.")
        }

        val now = clockMs()
        val langCode = if (language == Language.TELUGU) "te" else "en"
        val sourceKind = if (isOfflineFallback) "offline_fallback" else "ai"
        val report = PendingAiReport(
            feature = feature.key,
            reason = reason.key,
            excerpt = cleanExcerpt,
            note = cleanNote,
            language = langCode,
            sourceKind = sourceKind,
            createdAtMs = now,
            idempotencyKey = UUID.randomUUID().toString(),
            status = AiReportStatus.PENDING,
            isPersonalized = isPersonalized
        )

        val proxyUrl = AiPanditService.resolveHttpsProxy(proxyUrlProvider())
        val authHeaders = if (proxyUrl != null) authHeadersProvider() else null

        if (proxyUrl != null && authHeaders != null) {
            when (val delivery = deliverToBackend(proxyUrl, authHeaders, report)) {
                is DeliveryOutcome.Accepted -> {
                    return@withContext AiReportResult.Submitted(
                        reportId = delivery.reportId,
                        idempotencyKey = report.idempotencyKey,
                        deduplicated = delivery.deduplicated
                    )
                }
                is DeliveryOutcome.PermanentFailure -> {
                    val failedReport = report.copy(
                        status = AiReportStatus.FAILED,
                        attemptCount = 1,
                        lastAttemptAtMs = now,
                        lastError = delivery.errorCode
                    )
                    updateQueue { list -> list + failedReport }
                    return@withContext AiReportResult.Failed(
                        message = "Report was rejected by server (${delivery.errorCode}).",
                        idempotencyKey = report.idempotencyKey,
                        httpCode = delivery.httpCode
                    )
                }
                is DeliveryOutcome.TransientFailure -> {
                    val queued = report.copy(
                        status = AiReportStatus.PENDING,
                        attemptCount = 1,
                        lastAttemptAtMs = now,
                        lastError = delivery.errorCode
                    )
                    val pendingCount = updateQueue { list -> list + queued }
                    if (pendingCount == null) {
                        return@withContext AiReportResult.Failed(
                            message = "Could not securely store report offline.",
                            idempotencyKey = report.idempotencyKey
                        )
                    }
                    onPendingEnqueued?.invoke()
                    return@withContext AiReportResult.QueuedLocally(
                        queueSize = pendingCount,
                        idempotencyKey = report.idempotencyKey,
                        status = AiReportStatus.PENDING
                    )
                }
            }
        }

        val queued = report.copy(
            status = AiReportStatus.PENDING,
            lastError = if (proxyUrl == null) "unconfigured" else "no_session"
        )
        val pendingCount = updateQueue { list -> list + queued }
        if (pendingCount == null) {
            return@withContext AiReportResult.Failed(
                message = "Could not securely store report offline.",
                idempotencyKey = report.idempotencyKey
            )
        }
        if (proxyUrl != null) {
            onPendingEnqueued?.invoke()
        }
        AiReportResult.QueuedLocally(
            queueSize = pendingCount,
            idempotencyKey = report.idempotencyKey,
            status = AiReportStatus.PENDING
        )
    }

    /**
     * Flushes all `PENDING` reports to the backend in FIFO order.
     * - Marks items `SUBMITTED` and scrubs sensitive `excerpt`/`note` text ONLY after
     *   confirmed HTTP 2xx server acceptance.
     * - Marks items `FAILED` on non-retryable HTTP 4xx errors or after [MAX_RETRY_ATTEMPTS].
     * - Retains transient failures as `PENDING` with incremented attempt counts for retry.
     */
    suspend fun flushPendingReports(): AiReportSyncOutcome = withContext(Dispatchers.IO) {
        val now = clockMs()
        val initialList = queueMutex.withLock {
            val pruned = pruneReports(loadAllReportsUnsafe(), now)
            persistReportsUnsafe(pruned)
            pruned
        }

        val pending = initialList.filter { it.status == AiReportStatus.PENDING }
        if (pending.isEmpty()) {
            return@withContext AiReportSyncOutcome(
                submitted = 0,
                remainingPending = 0,
                failed = initialList.count { it.status == AiReportStatus.FAILED },
                skippedUnconfigured = false
            )
        }

        val proxyUrl = AiPanditService.resolveHttpsProxy(proxyUrlProvider())
        val authHeaders = if (proxyUrl != null) authHeadersProvider() else null
        if (proxyUrl == null || authHeaders == null) {
            return@withContext AiReportSyncOutcome(
                submitted = 0,
                remainingPending = pending.size,
                failed = initialList.count { it.status == AiReportStatus.FAILED },
                skippedUnconfigured = proxyUrl == null
            )
        }

        var submittedCount = 0
        var failedNowCount = 0
        var remainingPendingCount = 0
        val updatesByKey = mutableMapOf<String, PendingAiReport>()

        for (item in pending) {
            val attempt = item.attemptCount + 1
            when (val delivery = deliverToBackend(proxyUrl, authHeaders, item)) {
                is DeliveryOutcome.Accepted -> {
                    submittedCount++
                    // Scrub sensitive user text once confirmed accepted by the server;
                    // keep minimal metadata briefly for audit / duplicate awareness.
                    updatesByKey[item.idempotencyKey] = item.copy(
                        excerpt = "",
                        note = "",
                        status = AiReportStatus.SUBMITTED,
                        attemptCount = attempt,
                        lastAttemptAtMs = clockMs(),
                        lastError = null,
                        serverReportId = delivery.reportId
                    )
                }
                is DeliveryOutcome.PermanentFailure -> {
                    failedNowCount++
                    updatesByKey[item.idempotencyKey] = item.copy(
                        status = AiReportStatus.FAILED,
                        attemptCount = attempt,
                        lastAttemptAtMs = clockMs(),
                        lastError = delivery.errorCode
                    )
                }
                is DeliveryOutcome.TransientFailure -> {
                    val terminal = attempt >= MAX_RETRY_ATTEMPTS
                    if (terminal) failedNowCount++ else remainingPendingCount++
                    updatesByKey[item.idempotencyKey] = item.copy(
                        status = if (terminal) AiReportStatus.FAILED else AiReportStatus.PENDING,
                        attemptCount = attempt,
                        lastAttemptAtMs = clockMs(),
                        lastError = delivery.errorCode
                    )
                }
            }
        }

        val totalFailed = queueMutex.withLock {
            val current = loadAllReportsUnsafe().map { existing ->
                updatesByKey[existing.idempotencyKey] ?: existing
            }
            val pruned = pruneReports(current, clockMs())
            persistReportsUnsafe(pruned)
            pruned.count { it.status == AiReportStatus.FAILED }
        }

        AiReportSyncOutcome(
            submitted = submittedCount,
            remainingPending = remainingPendingCount,
            failed = totalFailed,
            skippedUnconfigured = false
        )
    }

    private fun deliverToBackend(
        proxyUrl: String,
        authHeaders: ProxyAuthHeaders,
        report: PendingAiReport
    ): DeliveryOutcome {
        return try {
            val payload = JSONObject()
                .put("task", "report")
                .put("clientReportId", report.idempotencyKey)
                .put("feature", report.feature)
                .put("reason", report.reason)
                .put("excerpt", if (report.isPersonalized) REDACTED_PERSONALIZED_EXCERPT else report.excerpt)
                .put("note", report.note)
                .put("language", report.language)
                .put("sourceKind", report.sourceKind)
                .put("isPersonalized", report.isPersonalized)

            val request = Request.Builder()
                .url(proxyUrl)
                .header("Authorization", "Bearer ${authHeaders.bearerJwt}")
                .apply { authHeaders.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) } }
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                        val reportId = json?.optString("reportId")?.takeIf { it.isNotBlank() }
                        val deduplicated = json?.optBoolean("deduplicated", false) ?: false
                        DeliveryOutcome.Accepted(reportId, deduplicated)
                    }
                    response.code in NON_RETRYABLE_HTTP_CODES -> {
                        runCatching { Log.w(TAG, "AI report rejected with HTTP ${response.code}") }
                        DeliveryOutcome.PermanentFailure(response.code, "http_${response.code}")
                    }
                    else -> {
                        runCatching { Log.w(TAG, "AI report endpoint returned HTTP ${response.code}; keeping queued") }
                        DeliveryOutcome.TransientFailure("http_${response.code}")
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "AI report submission failed (${e.javaClass.simpleName}); keeping queued") }
            DeliveryOutcome.TransientFailure(e.javaClass.simpleName)
        }
    }

    /** Returns all stored reports (pruned to retention limits), including PENDING, SUBMITTED, and FAILED. */
    fun getQueuedReports(): List<PendingAiReport> {
        val now = clockMs()
        return pruneReports(loadAllReportsUnsafe(), now)
    }

    fun getPendingReports(): List<PendingAiReport> =
        getQueuedReports().filter { it.status == AiReportStatus.PENDING }

    fun hasPendingReports(): Boolean = getPendingReports().isNotEmpty()

    private suspend fun updateQueue(transform: (List<PendingAiReport>) -> List<PendingAiReport>): Int? =
        queueMutex.withLock {
            val now = clockMs()
            val updated = pruneReports(transform(loadAllReportsUnsafe()), now)
            if (!persistReportsUnsafe(updated)) {
                return@withLock null
            }
            updated.count { it.status == AiReportStatus.PENDING }
        }

    private fun loadAllReportsUnsafe(): List<PendingAiReport> {
        val p = prefs ?: return emptyList()
        migrateLegacyPlaintextIfNeeded(p)

        val encrypted = p.getString(KEY_QUEUE_ENC, null)
        if (encrypted.isNullOrBlank()) return emptyList()

        val decrypted = cipher.decrypt(encrypted)
        if (decrypted == null) {
            // Corrupted ciphertext or invalidated Keystore key -> wipe safely instead of crashing.
            p.edit().remove(KEY_QUEUE_ENC).apply()
            return emptyList()
        }
        return parseReportsJson(decrypted)
    }

    private fun migrateLegacyPlaintextIfNeeded(p: SharedPreferences) {
        val legacyRaw = p.getString(KEY_LEGACY_QUEUE, null) ?: return
        val hasEncrypted = !p.getString(KEY_QUEUE_ENC, null).isNullOrBlank()
        if (hasEncrypted) {
            p.edit().remove(KEY_LEGACY_QUEUE).apply()
            return
        }

        val migrated = parseReportsJson(legacyRaw)
        if (migrated.isEmpty()) {
            p.edit().remove(KEY_LEGACY_QUEUE).apply()
            return
        }

        val saved = persistReportsUnsafe(pruneReports(migrated, clockMs()))
        if (saved || !p.contains(KEY_QUEUE_ENC)) {
            // Never leave readable legacy report excerpts in plaintext on disk.
            p.edit().remove(KEY_LEGACY_QUEUE).apply()
        }
    }

    private fun persistReportsUnsafe(reports: List<PendingAiReport>): Boolean {
        val p = prefs ?: return false
        if (reports.isEmpty()) {
            p.edit().remove(KEY_QUEUE_ENC).remove(KEY_LEGACY_QUEUE).apply()
            return true
        }

        val array = JSONArray()
        reports.forEach { r ->
            array.put(
                JSONObject()
                    .put("idempotencyKey", r.idempotencyKey)
                    .put("feature", r.feature)
                    .put("reason", r.reason)
                    .put("excerpt", r.excerpt)
                    .put("note", r.note)
                    .put("language", r.language)
                    .put("sourceKind", r.sourceKind)
                    .put("createdAtMs", r.createdAtMs)
                    .put("status", r.status.name)
                    .put("attemptCount", r.attemptCount)
                    .put("lastAttemptAtMs", r.lastAttemptAtMs)
                    .put("isPersonalized", r.isPersonalized)
                    .apply {
                        r.lastError?.let { put("lastError", it) }
                        r.serverReportId?.let { put("serverReportId", it) }
                    }
            )
        }

        val encrypted = cipher.encrypt(array.toString())
        if (encrypted == null) {
            runCatching { Log.w(TAG, "Report queue encryption unavailable; not storing plaintext") }
            return false
        }

        p.edit()
            .putString(KEY_QUEUE_ENC, encrypted)
            .remove(KEY_LEGACY_QUEUE)
            .apply()
        return true
    }

    private fun parseReportsJson(raw: String): List<PendingAiReport> {
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val statusName = obj.optString("status", AiReportStatus.PENDING.name)
                val status = runCatching { AiReportStatus.valueOf(statusName) }
                    .getOrDefault(AiReportStatus.PENDING)
                val key = obj.optString("idempotencyKey").takeIf { it.isNotBlank() }
                    ?: UUID.randomUUID().toString()
                PendingAiReport(
                    feature = obj.optString("feature"),
                    reason = obj.optString("reason"),
                    excerpt = obj.optString("excerpt"),
                    note = obj.optString("note"),
                    language = obj.optString("language"),
                    sourceKind = obj.optString("sourceKind", "ai"),
                    createdAtMs = obj.optLong("createdAtMs", 0L),
                    idempotencyKey = key,
                    status = status,
                    attemptCount = obj.optInt("attemptCount", 0),
                    isPersonalized = obj.optBoolean("isPersonalized", false),
                    lastAttemptAtMs = obj.optLong("lastAttemptAtMs", 0L),
                    lastError = obj.optString("lastError").takeIf { it.isNotBlank() },
                    serverReportId = obj.optString("serverReportId").takeIf { it.isNotBlank() }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun pruneReports(reports: List<PendingAiReport>, nowMs: Long): List<PendingAiReport> {
        val fresh = reports.filter { report ->
            val ageMs = (nowMs - report.createdAtMs).coerceAtLeast(0L)
            when (report.status) {
                AiReportStatus.SUBMITTED -> ageMs <= SUBMITTED_RETENTION_MS
                AiReportStatus.PENDING, AiReportStatus.FAILED -> ageMs <= PENDING_RETENTION_MS
            }
        }
        if (fresh.size <= MAX_QUEUE_SIZE) return fresh

        // Prefer preserving PENDING reports over SUBMITTED/FAILED entries when bounded.
        val pending = fresh.filter { it.status == AiReportStatus.PENDING }
        if (pending.size >= MAX_QUEUE_SIZE) {
            return pending.takeLast(MAX_QUEUE_SIZE)
        }
        val othersBudget = MAX_QUEUE_SIZE - pending.size
        val others = fresh.filter { it.status != AiReportStatus.PENDING }.takeLast(othersBudget)
        return (others + pending).sortedBy { it.createdAtMs }
    }

    fun clearQueue() {
        prefs?.edit()?.remove(KEY_QUEUE_ENC)?.remove(KEY_LEGACY_QUEUE)?.apply()
    }

    companion object {
        private const val TAG = "AiReportService"
        private const val KEYSTORE_ALIAS = "shubhodaya_ai_reports_v1"
        const val PREFS_NAME = "shubhodaya_ai_reports_queue"
        const val KEY_QUEUE_ENC = "reports_queue_enc_v1"
        const val KEY_LEGACY_QUEUE = "pending_reports_json"
        const val MAX_EXCERPT_LEN = 600
        const val MAX_NOTE_LEN = 400
        const val REDACTED_PERSONALIZED_EXCERPT = "[personalized_astrology_response_redacted]"
        const val MAX_QUEUE_SIZE = 25
        const val MAX_RETRY_ATTEMPTS = 8
        const val SUBMITTED_RETENTION_MS = 7L * 24L * 60L * 60L * 1000L
        const val PENDING_RETENTION_MS = 30L * 24L * 60L * 60L * 1000L
        private val NON_RETRYABLE_HTTP_CODES = setOf(400, 413, 415, 422)
        private val CONTROL_CHARS_REGEX = Regex("[\\u0000-\\u001F\\u007F]")

        private val defaultClient: OkHttpClient by lazy {
            com.example.data.repository.BackendConfigValidator.createNoRedirectClient(
                connectTimeoutSec = 10L,
                readTimeoutSec = 12L
            )
        }
    }
}
