package com.example.astrology.birthprofile

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Classified cryptographic outcome so [BirthProfilesRepository] never confuses a
 * transient Keystore outage with corrupted data and never auto-deletes recoverable profiles.
 */
sealed interface CipherOutcome<out T> {
    data class Success<T>(val value: T) : CipherOutcome<T>
    data object KeystoreTemporarilyUnavailable : CipherOutcome<Nothing>
    data object KeyPermanentlyInvalidated : CipherOutcome<Nothing>
    data object AuthOrDecryptionFailed : CipherOutcome<Nothing>
    data object MalformedCiphertext : CipherOutcome<Nothing>
}

sealed interface KeyRecoveryResult {
    data object Ready : KeyRecoveryResult
    data class AliasDeleteFailed(val detail: String) : KeyRecoveryResult
    data class KeyRecreationFailed(val detail: String) : KeyRecoveryResult
    data class KeyVerificationFailed(val detail: String) : KeyRecoveryResult
}

interface BirthProfileCipher {
    fun encrypt(plaintext: String): CipherOutcome<String>
    fun decrypt(ciphertext: String): CipherOutcome<String>

    /**
     * Deletes any existing/invalidated key alias, generates a fresh AES-256-GCM key,
     * and verifies it with an in-memory encrypt→decrypt roundtrip probe.
     */
    fun resetKeyAndVerify(): KeyRecoveryResult = KeyRecoveryResult.Ready
}

/**
 * API 24+ Android Keystore AES-256-GCM cipher with explicit failure classification.
 * Output format: `v1:<base64(iv)>:<base64(ciphertext+tag)>`.
 * Never logs plaintext, keys, IVs, or ciphertexts.
 */
class AndroidKeystoreBirthProfileCipher(
    private val keyAlias: String = BirthProfilesRepository.KEYSTORE_ALIAS,
) : BirthProfileCipher {

    private sealed interface KeyLookup {
        data class Found(val key: SecretKey) : KeyLookup
        data object Missing : KeyLookup
        data object TransientError : KeyLookup
        data object Invalidated : KeyLookup
    }

    private fun lookupExistingKey(): KeyLookup = try {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val key = keyStore.getKey(keyAlias, null) as? SecretKey
        if (key != null) KeyLookup.Found(key) else KeyLookup.Missing
    } catch (_: KeyPermanentlyInvalidatedException) {
        KeyLookup.Invalidated
    } catch (e: ProviderException) {
        runCatching { Log.w(TAG, "Keystore transiently unavailable (${e.javaClass.simpleName})") }
        KeyLookup.TransientError
    } catch (e: Exception) {
        runCatching { Log.w(TAG, "Keystore lookup failed (${e.javaClass.simpleName})") }
        KeyLookup.TransientError
    }

    private fun getOrCreateKeyForEncrypt(): KeyLookup {
        val existing = lookupExistingKey()
        if (existing !is KeyLookup.Missing) return existing
        return generateFreshKey()
    }

    private fun generateFreshKey(): KeyLookup = try {
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        KeyLookup.Found(keyGen.generateKey())
    } catch (_: KeyPermanentlyInvalidatedException) {
        KeyLookup.Invalidated
    } catch (e: Exception) {
        runCatching { Log.w(TAG, "Keystore key generation unavailable (${e.javaClass.simpleName})") }
        KeyLookup.TransientError
    }

    override fun resetKeyAndVerify(): KeyRecoveryResult {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) {
                keyStore.deleteEntry(keyAlias)
            }
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Keystore alias deletion failed (${e.javaClass.simpleName})") }
            return KeyRecoveryResult.AliasDeleteFailed(e.javaClass.simpleName)
        }

        when (val created = generateFreshKey()) {
            is KeyLookup.Found -> Unit
            KeyLookup.Invalidated -> return KeyRecoveryResult.KeyRecreationFailed("KeyPermanentlyInvalidatedException")
            KeyLookup.TransientError, KeyLookup.Missing -> return KeyRecoveryResult.KeyRecreationFailed("KeyGenerationUnavailable")
        }

        val probeEncrypted = when (val enc = encrypt(RECOVERY_PROBE_PLAINTEXT)) {
            is CipherOutcome.Success -> enc.value
            else -> return KeyRecoveryResult.KeyVerificationFailed(enc.javaClass.simpleName)
        }
        return when (val dec = decrypt(probeEncrypted)) {
            is CipherOutcome.Success -> {
                if (dec.value == RECOVERY_PROBE_PLAINTEXT) KeyRecoveryResult.Ready
                else KeyRecoveryResult.KeyVerificationFailed("ProbeMismatch")
            }
            else -> KeyRecoveryResult.KeyVerificationFailed(dec.javaClass.simpleName)
        }
    }

    override fun encrypt(plaintext: String): CipherOutcome<String> {
        val key = when (val lookup = getOrCreateKeyForEncrypt()) {
            is KeyLookup.Found -> lookup.key
            KeyLookup.Invalidated -> return CipherOutcome.KeyPermanentlyInvalidated
            KeyLookup.TransientError, KeyLookup.Missing -> return CipherOutcome.KeystoreTemporarilyUnavailable
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            CipherOutcome.Success("$FORMAT_PREFIX:$ivB64:$dataB64")
        } catch (_: KeyPermanentlyInvalidatedException) {
            CipherOutcome.KeyPermanentlyInvalidated
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Birth profile encryption failed (${e.javaClass.simpleName})") }
            CipherOutcome.KeystoreTemporarilyUnavailable
        }
    }

    override fun decrypt(ciphertext: String): CipherOutcome<String> {
        val parts = ciphertext.split(":")
        if (parts.size != 3 || parts[0] != FORMAT_PREFIX) {
            return CipherOutcome.MalformedCiphertext
        }
        val iv: ByteArray
        val encrypted: ByteArray
        try {
            iv = Base64.decode(parts[1], Base64.NO_WRAP)
            encrypted = Base64.decode(parts[2], Base64.NO_WRAP)
            if (iv.size !in 12..16 || encrypted.size < 16) {
                return CipherOutcome.MalformedCiphertext
            }
        } catch (_: IllegalArgumentException) {
            return CipherOutcome.MalformedCiphertext
        }

        val key = when (val lookup = lookupExistingKey()) {
            is KeyLookup.Found -> lookup.key
            // Key vanished while ciphertext still exists — do NOT silently mint a new key and wipe!
            KeyLookup.Missing, KeyLookup.Invalidated -> return CipherOutcome.KeyPermanentlyInvalidated
            KeyLookup.TransientError -> return CipherOutcome.KeystoreTemporarilyUnavailable
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            CipherOutcome.Success(String(cipher.doFinal(encrypted), StandardCharsets.UTF_8))
        } catch (_: KeyPermanentlyInvalidatedException) {
            CipherOutcome.KeyPermanentlyInvalidated
        } catch (_: AEADBadTagException) {
            CipherOutcome.AuthOrDecryptionFailed
        } catch (e: ProviderException) {
            runCatching { Log.w(TAG, "Birth profile decryption transient error (${e.javaClass.simpleName})") }
            CipherOutcome.KeystoreTemporarilyUnavailable
        } catch (_: Exception) {
            CipherOutcome.AuthOrDecryptionFailed
        }
    }

    companion object {
        private const val TAG = "BirthProfileCipher"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val FORMAT_PREFIX = "v1"
        private const val RECOVERY_PROBE_PLAINTEXT = "shubhodaya_ks_probe_v1"
    }
}
