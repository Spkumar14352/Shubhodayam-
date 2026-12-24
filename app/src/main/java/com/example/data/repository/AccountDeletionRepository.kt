package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

sealed interface AccountDeletionResult {
    data class Success(
        val authAccountDeleted: Boolean,
        val dataDeleted: Boolean,
        val retentionNote: String? = null
    ) : AccountDeletionResult

    data class PartialFailure(
        val authAccountDeleted: Boolean,
        val dataDeleted: Boolean,
        val message: String,
        val stage: String? = null,
        val retryable: Boolean = true
    ) : AccountDeletionResult

    data class Error(
        val reason: Reason,
        val httpCode: Int? = null
    ) : AccountDeletionResult {
        enum class Reason {
            NOT_CONFIGURED,
            FUNCTION_NOT_DEPLOYED,
            NETWORK_ERROR,
            UNAUTHORIZED,
            FORBIDDEN,
            RATE_LIMITED,
            SERVER_ERROR
        }
    }
}

/**
 * Handles authenticated cloud account & personal-data deletion and optional local-only wipe.
 * Never accepts or sends a client-supplied user ID — the backend derives identity solely
 * from the verified session JWT.
 *
 * Local session tokens are cleared ONLY after confirmed completion (`Success`) so that any
 * partial failure, network error, or undeployed endpoint preserves account ownership for retry.
 */
class AccountDeletionRepository(
    deleteUrlProvider: () -> String = {
        runCatching { BuildConfig.DELETE_ACCOUNT_URL }.getOrDefault("")
    },
    private val client: OkHttpClient = defaultClient,
    private val authHeadersProvider: suspend (forceRefresh: Boolean) -> ProxyAuthHeaders? = { force ->
        SupabaseSessionProvider.defaultAuthHeaders(forceRefresh = force)
    },
    private val hasStoredSessionProvider: () -> Boolean = {
        SupabaseSessionProvider.hasDefaultStoredSession()
    },
    private val clearLocalSession: suspend () -> Unit = {
        SupabaseSessionProvider.defaultRevokeAndClearSession()
    }
) {
    private val resolvedDeleteUrl = deleteUrlProvider

    suspend fun deleteAccountAndServerData(confirmed: Boolean): AccountDeletionResult =
        withContext(Dispatchers.IO) {
            if (!confirmed) {
                return@withContext AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.FORBIDDEN)
            }

            val endpoint = BackendConfigValidator.validateFunctionUrl(
                resolvedDeleteUrl(),
                BackendConfigValidator.PATH_DELETE_ACCOUNT
            )
            if (endpoint == null) {
                // Only clear local remnants if there is no active cloud session that would need retry.
                if (!hasStoredSessionProvider()) {
                    clearLocalSession()
                }
                return@withContext AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.NOT_CONFIGURED)
            }

            if (!hasStoredSessionProvider()) {
                // No active server-side session exists on this install; clear any remnants cleanly.
                clearLocalSession()
                return@withContext AccountDeletionResult.Success(
                    authAccountDeleted = false,
                    dataDeleted = true,
                    retentionNote = "No cloud account session was active on this device."
                )
            }

            val initialAuth = authHeadersProvider(false)
                ?: return@withContext AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.UNAUTHORIZED, 401)

            val first = executeDelete(endpoint.toString(), initialAuth)
            if (first is AccountDeletionResult.Error && first.reason == AccountDeletionResult.Error.Reason.UNAUTHORIZED) {
                val refreshed = authHeadersProvider(true)
                if (refreshed != null) {
                    val retry = executeDelete(endpoint.toString(), refreshed)
                    if (retry is AccountDeletionResult.Success) {
                        clearLocalSession()
                    }
                    return@withContext retry
                }
            }

            if (first is AccountDeletionResult.Success) {
                clearLocalSession()
            }
            first
        }

    private fun executeDelete(url: String, auth: ProxyAuthHeaders): AccountDeletionResult {
        return try {
            val payload = JSONObject().put("confirm", true).toString()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${auth.bearerJwt}")
                .apply {
                    auth.anonKey?.takeIf { it.isNotEmpty() }?.let { header("apikey", it) }
                }
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                when (response.code) {
                    200, 204 -> {
                        val dataDeleted = json?.optBoolean("dataDeleted", true) ?: true
                        val authDeleted = json?.optBoolean("authAccountDeleted", true) ?: true
                        val retention = json?.optString("retentionNote")?.takeIf { it.isNotBlank() }
                        val stage = json?.optString("stage")?.takeIf { it.isNotBlank() }
                        if (dataDeleted && authDeleted) {
                            AccountDeletionResult.Success(
                                authAccountDeleted = true,
                                dataDeleted = true,
                                retentionNote = retention
                            )
                        } else {
                            AccountDeletionResult.PartialFailure(
                                authAccountDeleted = authDeleted,
                                dataDeleted = dataDeleted,
                                message = if (!dataDeleted && !authDeleted) {
                                    "Server data cleanup could not finish. Your account is still active — please retry."
                                } else {
                                    "Deletion partially completed. Please retry to finish."
                                },
                                stage = stage,
                                retryable = json?.optBoolean("retryable", true) ?: true
                            )
                        }
                    }
                    207 -> {
                        val dataDeleted = json?.optBoolean("dataDeleted", false) ?: false
                        val authDeleted = json?.optBoolean("authAccountDeleted", false) ?: false
                        val stage = json?.optString("stage")?.takeIf { it.isNotBlank() }
                        val retryable = json?.optBoolean("retryable", true) ?: true
                        AccountDeletionResult.PartialFailure(
                            authAccountDeleted = authDeleted,
                            dataDeleted = dataDeleted,
                            message = if (dataDeleted && !authDeleted) {
                                "Server data was removed, but account removal could not finish. Please retry."
                            } else {
                                "Deletion partially completed. Your account is still active — please retry."
                            },
                            stage = stage,
                            retryable = retryable
                        )
                    }
                    401 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.UNAUTHORIZED, 401)
                    403 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.FORBIDDEN, 403)
                    404 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.FUNCTION_NOT_DEPLOYED, 404)
                    429 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.RATE_LIMITED, 429)
                    503, 502, 500 -> {
                        val isPartial = json?.optBoolean("partialFailure", false) == true
                        if (isPartial) {
                            val dataDeleted = json.optBoolean("dataDeleted", false)
                            val authDeleted = json.optBoolean("authAccountDeleted", false)
                            val stage = json.optString("stage").takeIf { it.isNotBlank() }
                            val retryable = json.optBoolean("retryable", true)
                            AccountDeletionResult.PartialFailure(
                                authAccountDeleted = authDeleted,
                                dataDeleted = dataDeleted,
                                message = "Server data cleanup could not finish. Your account is still active — please retry.",
                                stage = stage,
                                retryable = retryable
                            )
                        } else {
                            runCatching { Log.w(TAG, "Account deletion returned HTTP ${response.code}") }
                            AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.SERVER_ERROR, response.code)
                        }
                    }
                    else -> {
                        runCatching { Log.w(TAG, "Account deletion returned HTTP ${response.code}") }
                        AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.SERVER_ERROR, response.code)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            runCatching { Log.w(TAG, "Account deletion network error (${e.javaClass.simpleName})") }
            AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.NETWORK_ERROR)
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Account deletion failed (${e.javaClass.simpleName})") }
            AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.SERVER_ERROR)
        }
    }

    companion object {
        private const val TAG = "AccountDeletionRepo"

        private val defaultClient: OkHttpClient by lazy {
            BackendConfigValidator.createNoRedirectClient(connectTimeoutSec = 10L, readTimeoutSec = 20L)
        }

        data class LocalDataCleanupResult(
            val failedPrefs: List<String> = emptyList(),
            val keystoreKeyDeleted: Boolean = true,
        ) {
            val isComplete: Boolean get() = failedPrefs.isEmpty() && keystoreKeyDeleted
        }

        /** Clears all local on-device preference & feature storage files cleanly, checking every commit(). */
        fun clearAllLocalData(context: Context): LocalDataCleanupResult {
            val appCtx = context.applicationContext
            val prefFiles = listOf(
                "shubhodaya_user_prefs",
                "shubhodaya_family_events",
                "shubhodaya_family_profiles_prefs",
                "shubhodaya_personal_events_prefs",
                "shubhodaya_birth_profiles_enc",
                "shubhodaya_devotional_prefs",
                "shubhodaya_pooja_prefs",
                "shubhodaya_temples_prefs",
                "shubhodaya_reminders_prefs",
                "shubhodaya_ai_reports",
                "shubhodaya_cricket_cache"
            )
            val failedPrefs = mutableListOf<String>()
            prefFiles.forEach { name ->
                val ok = try {
                    appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
                } catch (_: Exception) {
                    false
                }
                if (!ok) failedPrefs.add(name)
            }
            // Remove the dedicated Android Keystore key used for birth profiles so wiped data is unrecoverable.
            val keystoreDeleted = try {
                val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                if (ks.containsAlias(com.example.astrology.birthprofile.BirthProfilesRepository.KEYSTORE_ALIAS)) {
                    ks.deleteEntry(com.example.astrology.birthprofile.BirthProfilesRepository.KEYSTORE_ALIAS)
                }
                true
            } catch (_: Exception) {
                false
            }
            SupabaseSessionProvider.defaultClearSession()
            val result = LocalDataCleanupResult(
                failedPrefs = failedPrefs,
                keystoreKeyDeleted = keystoreDeleted,
            )
            if (result.isComplete) {
                localDataClearedListeners.forEach { listener -> runCatching { listener() } }
            } else {
                runCatching { Log.w(TAG, "Incomplete local cleanup: ${failedPrefs.size} pref(s) failed, keystoreDeleted=$keystoreDeleted") }
            }
            return result
        }

        private val localDataClearedListeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

        fun registerOnLocalDataCleared(listener: () -> Unit): () -> Unit {
            localDataClearedListeners.add(listener)
            return { localDataClearedListeners.remove(listener) }
        }
    }
}
