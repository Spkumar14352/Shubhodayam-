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
        val message: String
    ) : AccountDeletionResult

    data class Error(
        val reason: Reason,
        val httpCode: Int? = null
    ) : AccountDeletionResult {
        enum class Reason {
            NOT_CONFIGURED,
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
                // Offline-only build or unconfigured endpoint: safely wipe local tokens only.
                clearLocalSession()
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
                when (response.code) {
                    200, 204 -> {
                        val json = runCatching { JSONObject(raw) }.getOrNull()
                        val dataDeleted = json?.optBoolean("dataDeleted", true) ?: true
                        val authDeleted = json?.optBoolean("authAccountDeleted", true) ?: true
                        val retention = json?.optString("retentionNote")?.takeIf { it.isNotBlank() }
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
                                message = "Deletion partially completed. Please retry to finish."
                            )
                        }
                    }
                    207 -> {
                        val json = runCatching { JSONObject(raw) }.getOrNull()
                        AccountDeletionResult.PartialFailure(
                            authAccountDeleted = json?.optBoolean("authAccountDeleted", false) ?: false,
                            dataDeleted = json?.optBoolean("dataDeleted", false) ?: false,
                            message = "Deletion partially completed. Please retry to finish."
                        )
                    }
                    401 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.UNAUTHORIZED, 401)
                    403 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.FORBIDDEN, 403)
                    429 -> AccountDeletionResult.Error(AccountDeletionResult.Error.Reason.RATE_LIMITED, 429)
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

        /** Clears all local on-device preference & feature storage files cleanly. */
        fun clearAllLocalData(context: Context) {
            val appCtx = context.applicationContext
            val prefFiles = listOf(
                "shubhodaya_user_prefs",
                "shubhodaya_family_events",
                "shubhodaya_devotional_prefs",
                "shubhodaya_pooja_prefs",
                "shubhodaya_temples_prefs",
                "shubhodaya_reminders_prefs",
                "shubhodaya_ai_reports",
                "shubhodaya_cricket_cache"
            )
            prefFiles.forEach { name ->
                runCatching { appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply() }
            }
            SupabaseSessionProvider.defaultClearSession()
        }
    }
}
