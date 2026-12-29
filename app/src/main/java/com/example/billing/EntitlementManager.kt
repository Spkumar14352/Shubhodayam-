package com.example.billing

import android.content.Context
import android.content.SharedPreferences
import com.example.ads.AdsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Authoritative client-side coordinator for Shubhodayam Gold entitlement state.
 * Security invariants:
 * - Never grants [EntitlementTier.GOLD] from SharedPreferences alone without a prior server-verified
 *   record and non-expired timestamp.
 * - Never stores raw purchase tokens or billing secrets on device.
 * - Automatically downgrades expired records on restart and clock checks.
 * - Syncs app-controlled ad suppression directly to [AdsManager].
 */
object EntitlementManager {
    private const val PREFS_NAME = "shubhodayam_entitlement_cache"
    private const val KEY_TIER = "tier"
    private const val KEY_STATUS = "status"
    private const val KEY_PRODUCT_ID = "product_id"
    private const val KEY_BASE_PLAN_ID = "base_plan_id"
    private const val KEY_EXPIRY_MS = "expiry_ms"
    private const val KEY_AUTO_RENEW = "auto_renew"
    private const val KEY_SERVER_VERIFIED = "server_verified"
    private const val KEY_LAST_VERIFIED_MS = "last_verified_ms"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var verificationClient: SubscriptionVerificationClient = SubscriptionVerificationClient()

    private val _entitlement = MutableStateFlow(EntitlementSnapshot.DEFAULT_FREE)
    val entitlement: StateFlow<EntitlementSnapshot> = _entitlement.asStateFlow()

    private val _offers = MutableStateFlow<List<SubscriptionPlanOffer>>(emptyList())
    val offers: StateFlow<List<SubscriptionPlanOffer>> = _offers.asStateFlow()

    private val _availability = MutableStateFlow(BillingAvailabilityState.CONNECTING)
    val availability: StateFlow<BillingAvailabilityState> = _availability.asStateFlow()

    private val _actionState = MutableStateFlow<BillingActionState>(BillingActionState.Idle)
    val actionState: StateFlow<BillingActionState> = _actionState.asStateFlow()

    fun initialize(
        context: Context,
        client: SubscriptionVerificationClient = SubscriptionVerificationClient()
    ) {
        verificationClient = client
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = loadSanitizedCache(System.currentTimeMillis())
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

    fun canAccess(feature: AppFeature, nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        FeatureAccessPolicy.canAccess(feature, _entitlement.value, nowEpochMs)

    fun isGoldActive(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        FeatureAccessPolicy.isGoldUnlocked(_entitlement.value, nowEpochMs)

    fun maxBirthProfiles(nowEpochMs: Long = System.currentTimeMillis()): Int =
        FeatureAccessPolicy.maxBirthProfiles(_entitlement.value, nowEpochMs)

    fun canCreateBirthProfile(
        currentProfileCount: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean = FeatureAccessPolicy.canCreateBirthProfile(currentProfileCount, _entitlement.value, nowEpochMs)

    suspend fun refreshFromServer(
        nowEpochMs: Long = System.currentTimeMillis()
    ): ServerBillingResult {
        if (!verificationClient.isConfigured()) {
            _availability.value = BillingAvailabilityState.UNAVAILABLE_BACKEND
            val sanitized = FeatureAccessPolicy.sanitizeSnapshot(_entitlement.value, nowEpochMs)
            applySnapshot(
                sanitized.copy(
                    status = if (FeatureAccessPolicy.isGoldUnlocked(sanitized, nowEpochMs)) {
                        SubscriptionAccessStatus.GOLD
                    } else {
                        SubscriptionAccessStatus.FREE
                    }
                ),
                persist = false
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
                applySnapshot(result.snapshot, persist = true)
            }
            is ServerBillingResult.Failure -> {
                val sanitized = FeatureAccessPolicy.sanitizeSnapshot(_entitlement.value, nowEpochMs)
                if (!FeatureAccessPolicy.isGoldUnlocked(sanitized, nowEpochMs) && result.isUnavailable) {
                    applySnapshot(
                        sanitized.copy(
                            status = SubscriptionAccessStatus.VERIFICATION_UNAVAILABLE,
                            statusMessage = result.message
                        ),
                        persist = false
                    )
                } else {
                    applySnapshot(sanitized, persist = false)
                }
            }
        }
        return result
    }

    suspend fun verifyPurchaseWithServer(
        productId: String,
        purchaseToken: String,
        basePlanId: String? = null,
        isRestore: Boolean = false
    ): ServerBillingResult {
        val result = verificationClient.verifyPurchase(
            productId = productId,
            purchaseToken = purchaseToken,
            basePlanId = basePlanId,
            isRestore = isRestore
        )
        when (result) {
            is ServerBillingResult.Success -> {
                applySnapshot(result.snapshot, persist = true)
            }
            is ServerBillingResult.Failure -> {
                // Never grant Gold on verification failure or conflict.
                val sanitized = FeatureAccessPolicy.sanitizeSnapshot(_entitlement.value)
                applySnapshot(sanitized, persist = false)
            }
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
     * Clears cached server entitlement metadata on account deletion so local state resets cleanly.
     * Note: recurring Play Store billing must still be canceled by the user in Google Play.
     */
    fun resetForAccountDeletion() {
        prefs?.edit()?.clear()?.apply()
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

    private fun loadSanitizedCache(nowEpochMs: Long): EntitlementSnapshot {
        val store = prefs ?: return EntitlementSnapshot.DEFAULT_FREE
        val verified = store.getBoolean(KEY_SERVER_VERIFIED, false)
        if (!verified) return EntitlementSnapshot.DEFAULT_FREE

        val tier = EntitlementTier.fromBackend(store.getString(KEY_TIER, null))
        val status = SubscriptionAccessStatus.fromBackend(store.getString(KEY_STATUS, null))
        val expiry = store.getLong(KEY_EXPIRY_MS, -1L).takeIf { it > 0L }
        val loaded = EntitlementSnapshot(
            tier = tier,
            status = status,
            productId = store.getString(KEY_PRODUCT_ID, null),
            basePlanId = store.getString(KEY_BASE_PLAN_ID, null),
            expiryTimeEpochMs = expiry,
            autoRenewing = store.getBoolean(KEY_AUTO_RENEW, false),
            isServerVerified = verified,
            lastVerifiedEpochMs = store.getLong(KEY_LAST_VERIFIED_MS, 0L),
            aiQuota = AiQuotaSnapshot(
                tier = if (tier == EntitlementTier.GOLD && (expiry == null || expiry > nowEpochMs)) {
                    EntitlementTier.GOLD
                } else {
                    EntitlementTier.FREE
                },
                limit = if (tier == EntitlementTier.GOLD && (expiry == null || expiry > nowEpochMs)) {
                    BillingConstants.GOLD_AI_DAILY_LIMIT
                } else {
                    BillingConstants.FREE_AI_DAILY_LIMIT
                },
                remaining = if (tier == EntitlementTier.GOLD && (expiry == null || expiry > nowEpochMs)) {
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
        val editor = store.edit()
        if (!snapshot.isServerVerified) {
            editor.clear().apply()
            return
        }
        editor
            .putString(KEY_TIER, snapshot.tier.name)
            .putString(KEY_STATUS, snapshot.status.name)
            .putString(KEY_PRODUCT_ID, snapshot.productId)
            .putString(KEY_BASE_PLAN_ID, snapshot.basePlanId)
            .putLong(KEY_EXPIRY_MS, snapshot.expiryTimeEpochMs ?: -1L)
            .putBoolean(KEY_AUTO_RENEW, snapshot.autoRenewing)
            .putBoolean(KEY_SERVER_VERIFIED, snapshot.isServerVerified)
            .putLong(KEY_LAST_VERIFIED_MS, snapshot.lastVerifiedEpochMs)
            .apply()
    }

    /** Test-only reset helper so unit tests start deterministically. */
    internal fun resetForTest(client: SubscriptionVerificationClient? = null) {
        prefs = null
        if (client != null) {
            verificationClient = client
        }
        _entitlement.value = EntitlementSnapshot.DEFAULT_FREE
        _offers.value = emptyList()
        _availability.value = BillingAvailabilityState.CONNECTING
        _actionState.value = BillingActionState.Idle
        AdsManager.setGoldAdSuppression(false)
    }
}
