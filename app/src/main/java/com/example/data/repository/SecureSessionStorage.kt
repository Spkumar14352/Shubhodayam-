package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class StoredSessionTokens(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtMs: Long
)

/**
 * Encryption seam so JVM/Robolectric tests can verify migration, persistence, and corruption
 * handling without requiring hardware AndroidKeyStore support.
 */
interface SessionCipher {
    fun encrypt(plaintext: String): String?
    fun decrypt(ciphertext: String): String?
}

/**
 * API 24+ Android Keystore AES-256-GCM cipher using a non-exportable symmetric key.
 * Output format: `v1:<base64(iv)>:<base64(ciphertext+tag)>`.
 * Never logs key material, IVs, or session tokens.
 */
class AndroidKeystoreSessionCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : SessionCipher {

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Keystore key unavailable (${e.javaClass.simpleName})") }
            null
        }
    }

    override fun encrypt(plaintext: String): String? {
        return try {
            val key = getOrCreateKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "$FORMAT_PREFIX:$ivB64:$dataB64"
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Session encryption failed (${e.javaClass.simpleName})") }
            null
        }
    }

    override fun decrypt(ciphertext: String): String? {
        return try {
            val parts = ciphertext.split(":")
            if (parts.size != 3 || parts[0] != FORMAT_PREFIX) return null
            val key = getOrCreateKey() ?: return null
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Session decryption failed (${e.javaClass.simpleName})") }
            null
        }
    }

    companion object {
        private const val TAG = "KeystoreSessionCipher"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "shubhodaya_supabase_session_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val FORMAT_PREFIX = "v1"
    }
}

/**
 * Encrypted local persistence for per-install Supabase Auth tokens.
 * - Uses dedicated `shubhodaya_supabase_session_enc` prefs (excluded from Auto Backup / D2D).
 * - Automatically performs one-time migration from legacy plaintext `shubhodaya_supabase_session`
 *   prefs, wiping plaintext entries immediately after encrypted persistence succeeds.
 * - Recovers cleanly from corrupted ciphertext or invalidated Keystore keys by wiping and
 *   letting [SupabaseSessionProvider] establish a fresh session.
 */
class SecureSessionStorage(
    private val encryptedPrefs: SharedPreferences,
    private val legacyPlaintextPrefs: SharedPreferences? = null,
    private val cipher: SessionCipher = AndroidKeystoreSessionCipher()
) {
    fun load(): StoredSessionTokens? {
        migrateLegacyIfNeeded()

        val encAccess = encryptedPrefs.getString(KEY_ENC_ACCESS_TOKEN, null)
        val encRefresh = encryptedPrefs.getString(KEY_ENC_REFRESH_TOKEN, null)
        val expiresAtMs = encryptedPrefs.getLong(KEY_EXPIRES_AT_MS, 0L)

        if (encAccess.isNullOrBlank()) return null

        val accessToken = cipher.decrypt(encAccess)
        if (accessToken.isNullOrBlank()) {
            // Ciphertext corrupted or Keystore key rotated/invalidated: clear safely.
            clear()
            return null
        }

        val refreshToken = if (!encRefresh.isNullOrBlank()) {
            cipher.decrypt(encRefresh)
        } else {
            null
        }

        return StoredSessionTokens(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtMs = expiresAtMs
        )
    }

    fun save(tokens: StoredSessionTokens): Boolean {
        val encAccess = cipher.encrypt(tokens.accessToken) ?: return false
        val encRefresh = tokens.refreshToken?.takeIf { it.isNotBlank() }?.let { cipher.encrypt(it) }
        if (!tokens.refreshToken.isNullOrBlank() && encRefresh == null) return false

        encryptedPrefs.edit()
            .putString(KEY_ENC_ACCESS_TOKEN, encAccess)
            .apply {
                if (encRefresh != null) {
                    putString(KEY_ENC_REFRESH_TOKEN, encRefresh)
                } else {
                    remove(KEY_ENC_REFRESH_TOKEN)
                }
            }
            .putLong(KEY_EXPIRES_AT_MS, tokens.expiresAtMs)
            .apply()

        // Ensure no plaintext copy remains after successful encrypted write.
        legacyPlaintextPrefs?.edit()?.clear()?.apply()
        return true
    }

    fun clear() {
        encryptedPrefs.edit().clear().apply()
        legacyPlaintextPrefs?.edit()?.clear()?.apply()
    }

    private fun migrateLegacyIfNeeded() {
        val legacy = legacyPlaintextPrefs ?: return
        val legacyAccess = legacy.getString(LEGACY_KEY_ACCESS_TOKEN, null)
        if (legacyAccess.isNullOrBlank()) return

        val alreadyEncrypted = !encryptedPrefs.getString(KEY_ENC_ACCESS_TOKEN, null).isNullOrBlank()
        if (alreadyEncrypted) {
            legacy.edit().clear().apply()
            return
        }

        val migrated = save(
            StoredSessionTokens(
                accessToken = legacyAccess,
                refreshToken = legacy.getString(LEGACY_KEY_REFRESH_TOKEN, null),
                expiresAtMs = legacy.getLong(LEGACY_KEY_EXPIRES_AT_MS, 0L)
            )
        )
        if (!migrated) {
            // Do not leave readable plaintext indefinitely if encryption is permanently broken;
            // wiping allows a fresh session once Keystore is healthy.
            legacy.edit().clear().apply()
        }
    }

    companion object {
        const val ENCRYPTED_PREFS_NAME = "shubhodaya_supabase_session_enc"
        const val LEGACY_PREFS_NAME = "shubhodaya_supabase_session"
        private const val KEY_ENC_ACCESS_TOKEN = "enc_access_token"
        private const val KEY_ENC_REFRESH_TOKEN = "enc_refresh_token"
        private const val KEY_EXPIRES_AT_MS = "expires_at_ms"
        private const val LEGACY_KEY_ACCESS_TOKEN = "access_token"
        private const val LEGACY_KEY_REFRESH_TOKEN = "refresh_token"
        private const val LEGACY_KEY_EXPIRES_AT_MS = "expires_at_ms"

        fun create(context: Context): SecureSessionStorage {
            val appContext = context.applicationContext
            return SecureSessionStorage(
                encryptedPrefs = appContext.getSharedPreferences(ENCRYPTED_PREFS_NAME, Context.MODE_PRIVATE),
                legacyPlaintextPrefs = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            )
        }
    }
}
