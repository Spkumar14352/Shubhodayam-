package com.example.billing

import android.content.Context
import android.content.SharedPreferences
import com.example.ads.AdsManager
import com.example.data.repository.AndroidKeystoreSessionCipher
import com.example.data.repository.SessionCipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Authoritative client-side coordinator for Shubhodayam Gold entitlement state.
 * Security invariants:
 * - Persisted entitlement cache is AES-256-GCM encrypted via Android Keystore and strictly
 *   bound to the authenticated user ID (`ownerUserId`). Tampered, corrupt, or mismatched-user
 *   cache entries fail closed to [EntitlementTier.FREE].
 * - Never grants [EntitlementTier.GOLD] without server verification, matching product/base plan,
 *   and a non-null unexpired expiry timestamp.
 * - Real checkout is gated on live server readiness ([isBackendBillingReady] == true), never
 *   merely on BuildConfig URL presence.
 * - Never stores raw purchase tokens or plaintext recovery codes on device.
 * - Refreshes entitlements on app resume (debounced) and downgrades expired records automatically.
 */
object EntitlementManager {
    private const val PREFS_NAME = "shubhodayam_entitlement_cache_enc"
    private const val KEY_ENCRYPTED_PAYLOAD = "enc_entitlement_v2"
    private const val CACHE_KEY_ALIAS = "shubhodaya_entitlement_cache_v1"
    private const val CACHE_SCHEMA_VERSION = 2
    private const val RESUME_REFRESH_DEBOUNCE_MS = 15_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var cacheCipher: SessionCipher = AndroidKeystoreSessionCipher(CACHE_KEY_ALIAS)

    @Volatile
    private var verificationClient: SubscriptionVerificationClient = SubscriptionVerificationClient()

    @Volatile
    private var lastResumeRefreshMs: Long = 0L

    private val _entitlement = MutableStateFlow(EntitlementSnapshot.DEFAULT_FREE)
    val entitlement: StateFlow<EntitlementSnapshot> = _entitlement.asStateFlow()

    private val _offers = MutableStateFlow<List<SubscriptionPlanOffer>>(emptyList())
    val offers: StateFlow<List<SubscriptionPlanOffer>> = _offers.asStateFlow()

    private val _availability = MutableStateFlow(BillingAvailabilityState.CONNECTING)
    val availability: StateFlow<BillingAvailabilityState> = _availability.asStateFlow()

    private val _actionState = MutableStateFlow<BillingActionState>(BillingActionState.Idle)
    val actionState: StateFlow<BillingActionState> = _actionState.asStateFlow()

    private val _isBackendBillingReady = MutableStateFlow(false)
    val isBackendBillingReady: StateFlow<Boolean> = _isBackendBillingReady.asStateFlow()

    private val _obfuscatedAccountId = MutableStateFlow<String?>(null)
    val obfuscatedAccountId: StateFlow<String?> = _obfuscatedAccountId.asStateFlow()

    private val _lastIssuedRecoveryCode = MutableStateFlow<String?>(null)
    val lastIssuedRecoveryCode: StateFlow<String?> = _lastIssuedRecoveryCode.asStateFlow()

    fun initialize(
        context: Context,
        client: SubscriptionVerificationClient = SubscriptionVerificationClient(),
        cipher: SessionCipher = AndroidKeystoreSessionCipher(CACHE_KEY_ALIAS)
    ) {
        verificationClient = client
        cacheCipher = cipher
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _isBackendBillingReady.value = false
        _obfuscatedAccountId.value = null
        val cached = loadSanitizedCache(
            activeUserId = client.currentUserId(),
            nowEpochMs = System.currentTimeMillis()
        )
        applySnapshot(cached, persist = false)
        if (!client.isConfigured()) {
            _availability.value = BillingAvailabilityState.UNAVAILABLE_BACKEND
        } else {
            scope.launch {
                refreshFromServer()
            }
        }
    }

    fun isBackendConfigured(): Boolean = verificationClient.isConfigured()

    fun isCheckoutBackendReady(): Boolean =
        verificationClient.isConfigured() &&
            _isBackendBillingReady.value &&
            !_obfuscatedAccountId.value.isNullOrBlank()

    fun updateOffers(newOffers: List<SubscriptionPlanOffer>) {
        _offers.value = newOffers
    }

    fun updateAvailability(state: BillingAvailabilityState) {
        _availability.value = state
    }

    fun updateActionState(state: BillingActionState) {
        _actionState.value = state
    }

    fun clearActionState() {
        _actionState.value = BillingActionState.Idle
    }

    fun clearIssuedRecoveryCode() {
        _lastIssuedRecoveryCode.value = null
    }

    fun canAccess(feature: AppFeature, nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        enforceActiveUserBinding(nowEpochMs)
        return FeatureAccessPolicy.canAccess(feature, _entitlement.value, nowEpochMs)
    }

    fun isGoldActive(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        enforceActiveUserBinding(nowEpochMs)
        return FeatureAccessPolicy.isGoldUnlocked(_entitlement.value, nowEpochMs)
    }

    fun maxBirthProfiles(nowEpochMs: Long = System.currentTimeMillis()): Int {
        enforceActiveUserBinding(nowEpochMs)
        return FeatureAccessPolicy.maxBirthProfiles(_entitlement.value, nowEpochMs)
    }

    fun canCreateBirthProfile(
        currentProfileCount: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        enforceActiveUserBinding(nowEpochMs)
        return FeatureAccessPolicy.canCreateBirthProfile(currentProfileCount, _entitlement.value, nowEpochMs)
    }

    /**
     * Triggered from [android.app.Activity.onResume] to re-verify subscription status,
     * downgrade expired records, and refresh live backend readiness.
     */
    fun refreshOnResume(nowEpochMs: Long = System.currentTimeMillis()) {
        // Always enforce immediate local expiry downgrade & user-binding check synchronously.
        val downgraded = enforceUserBindingAndExpiry(_entitlement.value, verificationClient.currentUserId(), nowEpochMs)
        if (downgraded != _entitlement.value) {
            applySnapshot(downgraded, persist = false, nowEpochMs = nowEpochMs)
        }
        if (!verificationClient.isConfigured()) {
            _isBackendBillingReady.value = false
            _availability.value = BillingAvailabilityState.UNAVAILABLE_BACKEND
            return
        }
        if (nowEpochMs - lastResumeRefreshMs < RESUME_REFRESH_DEBOUNCE_MS) return
        lastResumeRefreshMs = nowEpochMs
        scope.launch {
            refreshFromServer(nowEpochMs)
        }
    }

    suspend fun refreshFromServer(
        nowEpochMs: Long = System.currentTimeMillis()
    ): ServerBillingResult {
        if (!verificationClient.isConfigured()) {
            _isBackendBillingReady.value = false
            _obfuscatedAccountId.value = null
            _availability.value = BillingAvailabilityState.UNAVAILABLE_BACKEND
            val sanitized = enforceUserBindingAndExpiry(_entitlement.value, verificationClient.currentUserId(), nowEpochMs)
            applySnapshot(
                sanitized.copy(
                    status = if (FeatureAccessPolicy.isGoldUnlocked(sanitized, nowEpochMs)) {
                        SubscriptionAccessStatus.GOLD
                    } else {
                        SubscriptionAccessStatus.FREE
                    }
                ),
                persist = false,
                nowEpochMs = nowEpochMs
            )
            return ServerBillingResult.Failure(
                httpCode = 503,
                errorCode = "backend_not_configured",
                message = "Subscription verification service is not configured.",
                isUnavailable = true
            )
        }

        val result = verificationClient.fetchEntitlementStatus()
        when (result) {
            is ServerBillingResult.Success -> {
                val ready = result.billingReady &&
                    result.playApiAuthorized &&
                    result.checkoutEnabled &&
                    !result.obfuscatedAccountId.isNullOrBlank()
                _isBackendBillingReady.value = ready
                if (!result.obfuscatedAccountId.isNullOrBlank()) {
                    _obfuscatedAccountId.value = result.obfuscatedAccountId
                } else {
                    _obfuscatedAccountId.value = null
                }
                if (!ready) {
                    _availability.value = BillingAvailabilityState.UNAVAILABLE_BACKEND
                }
                val boundSnapshot = result.snapshot.copy(
                    ownerUserId = result.userId ?: verificationClient.currentUserId()
                )
                applySnapshot(boundSnapshot, persist = true, nowEpochMs = nowEpochMs)
            }
            is ServerBillingResult.Failure -> {
                if (result.isUnavailable) {
                    _isBackendBillingReady.value = false
                }
                val sanitized = enforceUserBindingAndExpiry(_entitlement.value, verificationClient.currentUserId(), nowEpochMs)
                if (!FeatureAccessPolicy.isGoldUnlocked(sanitized, nowEpochMs) && result.isUnavailable) {
                    applySnapshot(
                        sanitized.copy(
                            status = SubscriptionAccessStatus.VERIFICATION_UNAVAILABLE,
                            statusMessage = result.message
                        ),
                        persist = false,
                        nowEpochMs = nowEpochMs
                    )
                } else {
                    applySnapshot(sanitized, persist = false, nowEpochMs = nowEpochMs)
                }
            }
        }
        return result
    }

    suspend fun verifyPurchaseWithServer(
        productId: String,
        purchaseToken: String,
        basePlanId: String? = null,
        isRestore: Boolean = false,
        recoveryCode: String? = null
    ): ServerBillingResult {
        val result = verificationClient.verifyPurchase(
            productId = productId,
            purchaseToken = purchaseToken,
            basePlanId = basePlanId,
            isRestore = isRestore,
            recoveryCode = recoveryCode
        )
        when (result) {
            is ServerBillingResult.Success -> {
                if (!result.rotatedRecoveryCode.isNullOrBlank()) {
                    _lastIssuedRecoveryCode.value = result.rotatedRecoveryCode
                }
                val boundSnapshot = result.snapshot.copy(
                    ownerUserId = result.userId ?: verificationClient.currentUserId()
                )
                applySnapshot(boundSnapshot, persist = true)
            }
            is ServerBillingResult.Failure -> {
                // Never grant Gold on verification failure, tombstone block, or ownership conflict.
                val sanitized = enforceUserBindingAndExpiry(_entitlement.value, verificationClient.currentUserId(), System.currentTimeMillis())
                applySnapshot(sanitized, persist = false)
            }
        }
        return result
    }

    suspend fun issueRecoveryCode(): RecoveryCodeResult {
        val result = verificationClient.issueRecoveryCode()
        if (result is RecoveryCodeResult.Issued) {
            _lastIssuedRecoveryCode.value = result.recoveryCode
            _entitlement.value = _entitlement.value.copy(hasRecoveryCode = true)
        }
        return result
    }

    fun markPendingPurchase() {
        val current = _entitlement.value
        if (FeatureAccessPolicy.isGoldUnlocked(current)) return
        applySnapshot(
            current.copy(
                tier = EntitlementTier.FREE,
                status = SubscriptionAccessStatus.PENDING,
                isServerVerified = false
            ),
            persist = false
        )
        _actionState.value = BillingActionState.Pending
    }

    fun updateAiQuotaFromServer(quota: AiQuotaSnapshot) {
        val current = _entitlement.value
        _entitlement.value = current.copy(aiQuota = quota)
    }

    /**
     * Clears encrypted entitlement cache and in-memory state on account deletion.
     * Note: recurring Play Store billing must still be canceled by the user in Google Play.
     */
    fun resetForAccountDeletion() {
        prefs?.edit()?.clear()?.apply()
        _isBackendBillingReady.value = false
        _obfuscatedAccountId.value = null
        _lastIssuedRecoveryCode.value = null
        applySnapshot(EntitlementSnapshot.DEFAULT_FREE, persist = false)
        _actionState.value = BillingActionState.Idle
    }

    internal fun applySnapshot(
        snapshot: EntitlementSnapshot,
        persist: Boolean,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val sanitized = FeatureAccessPolicy.sanitizeSnapshot(snapshot, nowEpochMs)
        _entitlement.value = sanitized
        AdsManager.setGoldAdSuppression(FeatureAccessPolicy.shouldSuppressAppAds(sanitized, nowEpochMs))
        if (persist) {
            persistCache(sanitized)
        }
    }

    private fun enforceActiveUserBinding(nowEpochMs: Long = System.currentTimeMillis()) {
        val current = _entitlement.value
        if (current.ownerUserId == null && current.tier == EntitlementTier.FREE) return
        val checked = enforceUserBindingAndExpiry(current, verificationClient.currentUserId(), nowEpochMs)
        if (checked != current) {
            prefs?.edit()?.clear()?.apply()
            applySnapshot(checked, persist = false, nowEpochMs = nowEpochMs)
        }
    }

    private fun enforceUserBindingAndExpiry(
        snapshot: EntitlementSnapshot,
        activeUserId: String?,
        nowEpochMs: Long
    ): EntitlementSnapshot {
        val owner = snapshot.ownerUserId
        if (!owner.isNullOrBlank() && !activeUserId.isNullOrBlank() && owner != activeUserId) {
            return EntitlementSnapshot.DEFAULT_FREE
        }
        return FeatureAccessPolicy.sanitizeSnapshot(snapshot, nowEpochMs)
    }

    internal fun loadSanitizedCache(
        activeUserId: String?,
        nowEpochMs: Long
    ): EntitlementSnapshot {
        val store = prefs ?: return EntitlementSnapshot.DEFAULT_FREE
        val ciphertext = store.getString(KEY_ENCRYPTED_PAYLOAD, null) ?: return EntitlementSnapshot.DEFAULT_FREE
        val plaintext = cacheCipher.decrypt(ciphertext)
        if (plaintext.isNullOrBlank()) {
            // Tampered ciphertext or invalidated/unavailable Keystore key: fail closed to Free.
            store.edit().clear().apply()
            return EntitlementSnapshot.DEFAULT_FREE
        }
        val json = runCatching { JSONObject(plaintext) }.getOrNull() ?: run {
            store.edit().clear().apply()
            return EntitlementSnapshot.DEFAULT_FREE
        }
        if (json.optInt("v", -1) != CACHE_SCHEMA_VERSION) {
            store.edit().clear().apply()
            return EntitlementSnapshot.DEFAULT_FREE
        }
        val cachedUserId = json.optString("userId").trim().takeIf { it.isNotEmpty() }
        // Require strict user binding whenever a cached Gold entitlement exists.
        if (cachedUserId.isNullOrBlank() || (!activeUserId.isNullOrBlank() && cachedUserId != activeUserId)) {
            store.edit().clear().apply()
            return EntitlementSnapshot.DEFAULT_FREE
        }
        val verified = json.optBoolean("verified", false)
        if (!verified) return EntitlementSnapshot.DEFAULT_FREE

        val tier = EntitlementTier.fromBackend(json.optString("tier"))
        val status = SubscriptionAccessStatus.fromBackend(json.optString("status"))
        val expiry = json.optLong("expiryMs", -1L).takeIf { it > 0L }
        val loaded = EntitlementSnapshot(
            tier = tier,
            status = status,
            productId = json.optString("productId").takeIf { it.isNotBlank() },
            basePlanId = json.optString("basePlanId").takeIf { it.isNotBlank() },
            expiryTimeEpochMs = expiry,
            autoRenewing = json.optBoolean("autoRenew", false),
            isServerVerified = verified,
            lastVerifiedEpochMs = json.optLong("lastVerifiedMs", 0L),
            ownerUserId = cachedUserId,
            hasRecoveryCode = json.optBoolean("hasRecoveryCode", false),
            aiQuota = AiQuotaSnapshot(
                tier = if (tier == EntitlementTier.GOLD && expiry != null && expiry > nowEpochMs) {
                    EntitlementTier.GOLD
                } else {
                    EntitlementTier.FREE
                },
                limit = if (tier == EntitlementTier.GOLD && expiry != null && expiry > nowEpochMs) {
                    BillingConstants.GOLD_AI_DAILY_LIMIT
                } else {
                    BillingConstants.FREE_AI_DAILY_LIMIT
                },
                remaining = if (tier == EntitlementTier.GOLD && expiry != null && expiry > nowEpochMs) {
                    BillingConstants.GOLD_AI_DAILY_LIMIT
                } else {
                    BillingConstants.FREE_AI_DAILY_LIMIT
                }
            )
        )
        return FeatureAccessPolicy.sanitizeSnapshot(loaded, nowEpochMs)
    }

    private fun persistCache(snapshot: EntitlementSnapshot) {
        val store = prefs ?: return
        val ownerId = snapshot.ownerUserId
        if (!snapshot.isServerVerified || ownerId.isNullOrBlank()) {
            store.edit().clear().apply()
            return
        }
        val payload = JSONObject()
            .put("v", CACHE_SCHEMA_VERSION)
            .put("userId", ownerId)
            .put("tier", snapshot.tier.name)
            .put("status", snapshot.status.name)
            .put("productId", snapshot.productId ?: "")
            .put("basePlanId", snapshot.basePlanId ?: "")
            .put("expiryMs", snapshot.expiryTimeEpochMs ?: -1L)
            .put("autoRenew", snapshot.autoRenewing)
            .put("verified", snapshot.isServerVerified)
            .put("lastVerifiedMs", snapshot.lastVerifiedEpochMs)
            .put("hasRecoveryCode", snapshot.hasRecoveryCode)
            .toString()
        val encrypted = cacheCipher.encrypt(payload)
        if (encrypted.isNullOrBlank()) {
            // Never fall back to plaintext cache if Keystore encryption is unavailable.
            store.edit().clear().apply()
            return
        }
        store.edit().putString(KEY_ENCRYPTED_PAYLOAD, encrypted).apply()
    }

    /** Test-only reset helper so unit tests start deterministically. */
    internal fun resetForTest(
        client: SubscriptionVerificationClient? = null,
        cipher: SessionCipher? = null,
        testPrefs: SharedPreferences? = null
    ) {
        prefs = testPrefs
        if (cipher != null) {
            cacheCipher = cipher
        }
        if (client != null) {
            verificationClient = client
        }
        lastResumeRefreshMs = 0L
        _entitlement.value = EntitlementSnapshot.DEFAULT_FREE
        _offers.value = emptyList()
        _availability.value = BillingAvailabilityState.CONNECTING
        _actionState.value = BillingActionState.Idle
        _isBackendBillingReady.value = false
        _obfuscatedAccountId.value = null
        _lastIssuedRecoveryCode.value = null
        AdsManager.setGoldAdSuppression(false)
    }

    internal fun setBackendBillingReadyForTest(ready: Boolean, obfuscatedAccountId: String? = "shb_test_binding") {
        _isBackendBillingReady.value = ready
        _obfuscatedAccountId.value = if (ready) obfuscatedAccountId else null
    }
}
