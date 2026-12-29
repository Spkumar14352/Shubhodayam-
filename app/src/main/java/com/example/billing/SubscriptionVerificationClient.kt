package com.example.billing

import com.example.BuildConfig
import com.example.data.repository.BackendConfigValidator
import com.example.data.repository.SupabaseSessionProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Redirect-disabled HTTPS client for Shubhodayam Supabase billing verification Edge Functions.
 * Security guarantees:
 * - Only targets approved Supabase project origin endpoints.
 * - Never logs raw purchase tokens, recovery codes, bearer JWTs, or response payloads.
 * - Never grants Gold locally when backend verification is unreachable or returns an error.
 */
class SubscriptionVerificationClient(
    private val httpClient: OkHttpClient = BackendConfigValidator.createNoRedirectClient(
        connectTimeoutSec = 10L,
        readTimeoutSec = 20L
    ),
    private val verifyUrlProvider: () -> String = { BuildConfig.BILLING_VERIFY_URL },
    private val statusUrlProvider: () -> String = { BuildConfig.BILLING_STATUS_URL },
    private val supabaseUrlProvider: () -> String = { BuildConfig.SUPABASE_URL },
    private val anonKeyProvider: () -> String = { BuildConfig.SUPABASE_ANON_KEY },
    private val accessTokenProvider: suspend () -> String? = {
        SupabaseSessionProvider.defaultAuthHeaders()?.bearerJwt
    },
    private val currentUserIdProvider: () -> String? = {
        SupabaseSessionProvider.defaultCurrentUserId()
    }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun currentUserId(): String? = currentUserIdProvider()

    fun isConfigured(): Boolean {
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider()) ?: return false
        if (anonKey.isBlank()) return false
        val verifyUrl = BackendConfigValidator.resolveFunctionUrl(
            verifyUrlProvider(), supabaseUrlProvider(), BackendConfigValidator.PATH_BILLING_VERIFY
        )
        val statusUrl = BackendConfigValidator.resolveFunctionUrl(
            statusUrlProvider(), supabaseUrlProvider(), BackendConfigValidator.PATH_BILLING_STATUS
        )
        return verifyUrl != null && statusUrl != null
    }

    suspend fun verifyPurchase(
        productId: String,
        purchaseToken: String,
        basePlanId: String? = null,
        isRestore: Boolean = false,
        recoveryCode: String? = null
    ): ServerBillingResult = withContext(Dispatchers.IO) {
        if (purchaseToken.isBlank() || productId.isBlank()) {
            return@withContext ServerBillingResult.Failure(
                httpCode = 400,
                errorCode = "invalid_purchase_payload",
                message = "Purchase details are missing."
            )
        }
        val verifyUrl = BackendConfigValidator.resolveFunctionUrl(
            verifyUrlProvider(), supabaseUrlProvider(), BackendConfigValidator.PATH_BILLING_VERIFY
        )
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider())
        if (verifyUrl == null || anonKey == null) {
            return@withContext ServerBillingResult.Failure(
                httpCode = 503,
                errorCode = "backend_not_configured",
                message = "Subscription verification service is not configured.",
                isUnavailable = true
            )
        }
        val accessToken = accessTokenProvider()
        if (accessToken.isNullOrBlank()) {
            return@withContext ServerBillingResult.Failure(
                httpCode = 401,
                errorCode = "session_unavailable",
                message = "Unable to authenticate for subscription verification.",
                isUnavailable = true
            )
        }

        val bodyJson = JSONObject()
            .put("packageName", BillingConstants.PACKAGE_NAME)
            .put("productId", productId)
            .put("purchaseToken", purchaseToken)
            .put("isRestore", isRestore)
        if (!basePlanId.isNullOrBlank()) {
            bodyJson.put("basePlanId", basePlanId)
        }
        if (!recoveryCode.isNullOrBlank()) {
            bodyJson.put("recoveryCode", recoveryCode.trim())
        }

        val request = Request.Builder()
            .url(verifyUrl)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .build()

        executeBillingRequest(request, expectVerifyAckFlag = true)
    }

    suspend fun fetchEntitlementStatus(): ServerBillingResult = withContext(Dispatchers.IO) {
        val statusUrl = BackendConfigValidator.resolveFunctionUrl(
            statusUrlProvider(), supabaseUrlProvider(), BackendConfigValidator.PATH_BILLING_STATUS
        )
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider())
        if (statusUrl == null || anonKey == null) {
            return@withContext ServerBillingResult.Failure(
                httpCode = 503,
                errorCode = "backend_not_configured",
                message = "Subscription status service is not configured.",
                isUnavailable = true
            )
        }
        val accessToken = accessTokenProvider()
        if (accessToken.isNullOrBlank()) {
            return@withContext ServerBillingResult.Failure(
                httpCode = 401,
                errorCode = "session_unavailable",
                message = "Unable to authenticate for subscription status.",
                isUnavailable = true
            )
        }

        val request = Request.Builder()
            .url(statusUrl)
            .get()
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .build()

        executeBillingRequest(request, expectVerifyAckFlag = false)
    }

    suspend fun issueRecoveryCode(): RecoveryCodeResult = withContext(Dispatchers.IO) {
        val statusUrl = BackendConfigValidator.resolveFunctionUrl(
            statusUrlProvider(), supabaseUrlProvider(), BackendConfigValidator.PATH_BILLING_STATUS
        )
        val anonKey = BackendConfigValidator.validatePublicAnonKey(anonKeyProvider())
        if (statusUrl == null || anonKey == null) {
            return@withContext RecoveryCodeResult.Failure(
                errorCode = "backend_not_configured",
                message = "Subscription service is not configured."
            )
        }
        val accessToken = accessTokenProvider()
        if (accessToken.isNullOrBlank()) {
            return@withContext RecoveryCodeResult.Failure(
                errorCode = "session_unavailable",
                message = "Unable to authenticate right now."
            )
        }
        val payload = JSONObject().put("action", "issue_recovery_code")
        val request = Request.Builder()
            .url(statusUrl)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .build()
        try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isRedirect || !response.isSuccessful) {
                    val errJson = runCatching { JSONObject(rawBody) }.getOrNull()
                    return@withContext RecoveryCodeResult.Failure(
                        errorCode = errJson?.optString("error").orEmpty().ifBlank { "http_${response.code}" },
                        message = errJson?.optString("message").orEmpty().ifBlank { "Unable to generate recovery code." }
                    )
                }
                val json = runCatching { JSONObject(rawBody) }.getOrNull()
                val code = json?.optString("recoveryCode").orEmpty().trim()
                if (code.isBlank()) {
                    RecoveryCodeResult.Failure("invalid_response", "Recovery code was not returned.")
                } else {
                    RecoveryCodeResult.Issued(code)
                }
            }
        } catch (_: Exception) {
            RecoveryCodeResult.Failure("network_error", "Unable to reach subscription service.")
        }
    }

    private fun executeBillingRequest(
        request: Request,
        expectVerifyAckFlag: Boolean
    ): ServerBillingResult {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isRedirect) {
                    return ServerBillingResult.Failure(
                        httpCode = response.code,
                        errorCode = "unexpected_redirect",
                        message = "Verification endpoint returned an unexpected redirect.",
                        isUnavailable = true
                    )
                }
                if (!response.isSuccessful) {
                    val errJson = runCatching { JSONObject(rawBody) }.getOrNull()
                    val code = errJson?.optString("error").orEmpty().ifBlank { "http_${response.code}" }
                    val msg = errJson?.optString("message").orEmpty()
                        .ifBlank { "Subscription verification failed (${response.code})." }
                    return ServerBillingResult.Failure(
                        httpCode = response.code,
                        errorCode = code,
                        message = msg,
                        isConflict = response.code == 409,
                        isUnavailable = response.code >= 500 || response.code == 404
                    )
                }
                parseSuccessResponse(rawBody, expectVerifyAckFlag)
            }
        } catch (_: Exception) {
            // Never log exception messages that could indirectly echo tokens or headers.
            ServerBillingResult.Failure(
                httpCode = 0,
                errorCode = "network_error",
                message = "Unable to reach subscription verification service.",
                isUnavailable = true
            )
        }
    }

    companion object {
        internal fun parseSuccessResponse(
            rawBody: String,
            expectVerifyAckFlag: Boolean,
            nowEpochMs: Long = System.currentTimeMillis()
        ): ServerBillingResult {
            val json = runCatching { JSONObject(rawBody) }.getOrNull()
                ?: return ServerBillingResult.Failure(
                    httpCode = 502,
                    errorCode = "invalid_response",
                    message = "Unexpected response from subscription service.",
                    isUnavailable = true
                )

            val entJson = json.optJSONObject("entitlement") ?: json
            val tier = EntitlementTier.fromBackend(entJson.optString("tier"))
            val status = SubscriptionAccessStatus.fromBackend(entJson.optString("status"))
            val expiryMs = entJson.optLong("expiryTimeEpochMs", -1L).takeIf { it > 0L }
                ?: entJson.optString("expiryTime").takeIf { it.isNotBlank() }?.let { parseIsoEpochMs(it) }
            val userId = json.optString("userId").trim().takeIf { it.isNotEmpty() }
            val billingReady = json.optBoolean("billingReady", false)
            val playApiAuthorized = json.optBoolean("playApiAuthorized", false)
            val checkoutEnabled = json.optBoolean("checkoutEnabled", false)
            val billingReadinessReason = json.optString("billingReadinessReason").trim().takeIf { it.isNotEmpty() }
            val obfuscatedAccountId = json.optString("obfuscatedAccountId").trim().takeIf { it.isNotEmpty() }
            val rotatedRecoveryCode = json.optString("rotatedRecoveryCode").trim().takeIf { it.isNotEmpty() }
            val hasRecoveryCode = entJson.optBoolean("hasRecoveryCode", false)

            val serverVerified = entJson.optBoolean("verified", true) &&
                (tier == EntitlementTier.GOLD || status == SubscriptionAccessStatus.EXPIRED_OR_REVOKED ||
                    status == SubscriptionAccessStatus.PENDING || status == SubscriptionAccessStatus.FREE)

            val quotaJson = json.optJSONObject("quota") ?: entJson.optJSONObject("quota")
            val quota = parseQuotaJson(quotaJson, tier)

            val rawSnapshot = EntitlementSnapshot(
                tier = tier,
                status = status,
                productId = entJson.optString("productId").takeIf { it.isNotBlank() },
                basePlanId = entJson.optString("basePlanId").takeIf { it.isNotBlank() },
                expiryTimeEpochMs = expiryMs,
                autoRenewing = entJson.optBoolean("autoRenewing", false),
                isServerVerified = serverVerified,
                lastVerifiedEpochMs = nowEpochMs,
                ownerUserId = userId,
                hasRecoveryCode = hasRecoveryCode,
                aiQuota = quota,
                statusMessage = json.optString("message").takeIf { it.isNotBlank() }
            )

            val sanitized = FeatureAccessPolicy.sanitizeSnapshot(rawSnapshot, nowEpochMs)
            val shouldAck = expectVerifyAckFlag &&
                json.optBoolean("shouldAcknowledge", false) &&
                FeatureAccessPolicy.isGoldUnlocked(sanitized, nowEpochMs)

            return ServerBillingResult.Success(
                snapshot = sanitized,
                shouldAcknowledge = shouldAck,
                billingReady = billingReady && playApiAuthorized && checkoutEnabled,
                playApiAuthorized = playApiAuthorized,
                checkoutEnabled = checkoutEnabled,
                billingReadinessReason = billingReadinessReason,
                userId = userId,
                obfuscatedAccountId = obfuscatedAccountId,
                rotatedRecoveryCode = rotatedRecoveryCode
            )
        }

        fun parseQuotaJson(quotaJson: JSONObject?, fallbackTier: EntitlementTier): AiQuotaSnapshot {
            val defaultLimit = if (fallbackTier == EntitlementTier.GOLD) {
                BillingConstants.GOLD_AI_DAILY_LIMIT
            } else {
                BillingConstants.FREE_AI_DAILY_LIMIT
            }
            if (quotaJson == null) {
                return AiQuotaSnapshot(
                    tier = fallbackTier,
                    used = 0,
                    limit = defaultLimit,
                    remaining = defaultLimit,
                    isServerSynced = false
                )
            }
            val tier = EntitlementTier.fromBackend(quotaJson.optString("tier", fallbackTier.name))
            val limit = quotaJson.optInt("limit", defaultLimit).coerceAtLeast(1)
            val used = quotaJson.optInt("used", 0).coerceAtLeast(0)
            val remaining = quotaJson.optInt("remaining", (limit - used).coerceAtLeast(0)).coerceAtLeast(0)
            return AiQuotaSnapshot(
                tier = tier,
                used = used,
                limit = limit,
                remaining = remaining,
                resetAtIso = quotaJson.optString("resetAt").takeIf { it.isNotBlank() },
                isServerSynced = true
            )
        }

        private fun parseIsoEpochMs(iso: String): Long? = try {
            java.time.Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
}
