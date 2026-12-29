package com.example.data.repository

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Single source of truth for validating Shubhodayam Supabase endpoints, public client keys,
 * and official legal URLs. Never logs secret values, API keys, or bearer tokens.
 */
object BackendConfigValidator {
    const val APPROVED_SUPABASE_HOST = "vdumcpaxmdgjzmfxeplu.supabase.co"
    const val APPROVED_SUPABASE_ORIGIN = "https://$APPROVED_SUPABASE_HOST"

    const val PATH_AI_PROXY = "/functions/v1/ai-proxy"
    const val PATH_CRICKET_PROXY = "/functions/v1/cricket-proxy"
    const val PATH_LIVE_STATUS = "/functions/v1/live-status"
    const val PATH_DELETE_ACCOUNT = "/functions/v1/delete-account"
    const val PATH_BILLING_VERIFY = "/functions/v1/billing-verify"
    const val PATH_BILLING_STATUS = "/functions/v1/billing-status"

    const val OFFICIAL_PRIVACY_POLICY_URL = "https://shubhodayam.prodxstore.com/privacy-policy"
    const val OFFICIAL_TERMS_URL = "https://shubhodayam.prodxstore.com/terms"
    const val OFFICIAL_SUPPORT_URL = "https://shubhodayam.prodxstore.com/support"
    const val OFFICIAL_DATA_DELETION_URL = "https://shubhodayam.prodxstore.com/data-deletion"
    const val OFFICIAL_SUPPORT_EMAIL = "prodxstoresupport@gmail.com"

    private val UUID_PATTERN = Regex(
        "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    )
    private val PUBLISHABLE_KEY_PATTERN = Regex("^sb_publishable_[A-Za-z0-9_-]{16,}$")
    private val JWT_PATTERN = Regex("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$")
    private val EMAIL_PATTERN = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    enum class KeyValidationResult {
        VALID_PUBLISHABLE,
        VALID_LEGACY_ANON_JWT,
        MISSING_OR_PLACEHOLDER,
        REJECTED_SECRET_KEY,
        INVALID_FORMAT
    }

    fun clean(raw: String): String = raw.trim().trim('"', '\'').trim()

    fun isPlaceholder(raw: String): Boolean {
        val value = clean(raw)
        return value.isEmpty() ||
            value.startsWith("MY_", ignoreCase = true) ||
            value.startsWith("YOUR_", ignoreCase = true) ||
            value.startsWith("REPLACE_", ignoreCase = true) ||
            UUID_PATTERN.matches(value) ||
            (value.startsWith("<") && value.endsWith(">"))
    }

    /**
     * Validates that [raw] is an HTTPS base URL targeting the approved Supabase project origin
     * with no embedded credentials, query string, fragment, or unexpected path.
     */
    fun validateSupabaseBaseUrl(raw: String): HttpUrl? {
        val cleaned = clean(raw).trimEnd('/')
        if (isPlaceholder(cleaned)) return null
        val url = cleaned.toHttpUrlOrNull() ?: return null
        if (!url.isHttps) return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        if (!url.host.equals(APPROVED_SUPABASE_HOST, ignoreCase = true)) return null
        if (url.port != 443) return null
        if (url.encodedPath != "/" && url.encodedPath.isNotEmpty()) return null
        if (url.encodedQuery != null || url.encodedFragment != null) return null
        return url
    }

    /**
     * Validates that [raw] is an HTTPS Edge Function endpoint matching the approved Supabase origin
     * and the exact [expectedPath] (e.g. [PATH_LIVE_STATUS]), rejecting credentials, redirects to
     * unrelated hosts, non-standard ports, query parameters, and fragments.
     */
    fun validateFunctionUrl(raw: String, expectedPath: String): HttpUrl? {
        val cleaned = clean(raw).trimEnd('/')
        if (isPlaceholder(cleaned)) return null
        val url = cleaned.toHttpUrlOrNull() ?: return null
        if (!url.isHttps) return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        if (!url.host.equals(APPROVED_SUPABASE_HOST, ignoreCase = true)) return null
        if (url.port != 443) return null
        if (url.encodedPath != expectedPath) return null
        if (url.encodedQuery != null || url.encodedFragment != null) return null
        return url
    }

    /**
     * Resolves an explicit Edge Function URL or derives it from a validated Supabase base URL.
     */
    fun resolveFunctionUrl(rawExplicit: String, rawSupabaseUrl: String, expectedPath: String): HttpUrl? {
        val explicit = clean(rawExplicit)
        if (!isPlaceholder(explicit)) {
            return validateFunctionUrl(explicit, expectedPath)
        }
        val base = validateSupabaseBaseUrl(rawSupabaseUrl) ?: return null
        return validateFunctionUrl(
            base.newBuilder().encodedPath(expectedPath).build().toString(),
            expectedPath
        )
    }

    /**
     * Strictly accepts only public Supabase publishable keys (`sb_publishable_*`) or legacy
     * anon JWTs (`role == "anon"`). Explicitly rejects `sb_secret_*`, `service_role` JWTs,
     * provider keys, private keys, and placeholders.
     */
    fun classifyClientKey(raw: String): KeyValidationResult {
        val cleaned = clean(raw)
        if (isPlaceholder(cleaned)) return KeyValidationResult.MISSING_OR_PLACEHOLDER

        val lower = cleaned.lowercase()
        if (
            lower.startsWith("sb_secret_") ||
            lower.startsWith("sk-") ||
            lower.startsWith("sk_") ||
            lower.startsWith("aizasy") ||
            lower.startsWith("ghp_") ||
            lower.startsWith("akia") ||
            lower.contains("service_role") ||
            lower.contains("private key")
        ) {
            return KeyValidationResult.REJECTED_SECRET_KEY
        }

        if (PUBLISHABLE_KEY_PATTERN.matches(cleaned)) {
            return KeyValidationResult.VALID_PUBLISHABLE
        }

        if (JWT_PATTERN.matches(cleaned)) {
            val payloadRole = decodeJwtRole(cleaned) ?: return KeyValidationResult.INVALID_FORMAT
            return when (payloadRole.lowercase()) {
                "anon" -> KeyValidationResult.VALID_LEGACY_ANON_JWT
                "service_role", "admin", "supabase_admin" -> KeyValidationResult.REJECTED_SECRET_KEY
                else -> KeyValidationResult.INVALID_FORMAT
            }
        }

        return KeyValidationResult.INVALID_FORMAT
    }

    fun validatePublicAnonKey(raw: String): String? {
        val cleaned = clean(raw)
        return when (classifyClientKey(cleaned)) {
            KeyValidationResult.VALID_PUBLISHABLE,
            KeyValidationResult.VALID_LEGACY_ANON_JWT -> cleaned
            else -> null
        }
    }

    /** Validates an external HTTPS legal/support URL (no credentials, no HTTP). */
    fun validateHttpsExternalUrl(raw: String, fallback: String): String {
        val cleaned = clean(raw)
        val candidate = if (isPlaceholder(cleaned)) fallback else cleaned
        val url = candidate.toHttpUrlOrNull() ?: return fallback
        if (!url.isHttps) return fallback
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return fallback
        return url.toString()
    }

    fun validateSupportEmail(raw: String, fallback: String = OFFICIAL_SUPPORT_EMAIL): String {
        val cleaned = clean(raw)
        return if (!isPlaceholder(cleaned) && EMAIL_PATTERN.matches(cleaned)) cleaned else fallback
    }

    /** Builds a redirect-disabled OkHttpClient so Bearer tokens & API keys never leak across redirects. */
    fun createNoRedirectClient(
        connectTimeoutSec: Long = 10L,
        readTimeoutSec: Long = 20L
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
        .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun decodeJwtRole(jwt: String): String? {
        return try {
            val parts = jwt.split('.')
            if (parts.size != 3) return null
            val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            json.optString("role").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
