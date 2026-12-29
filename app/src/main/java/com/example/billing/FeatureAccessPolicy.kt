package com.example.billing

/**
 * Pure, deterministic access policy for Shubhodayam Free vs Gold features.
 * All privileged entitlements strictly require:
 * - server verification
 * - GOLD tier & status
 * - matching Gold product ID and allowed base plan ID
 * - a valid, non-null, unexpired expiry timestamp relative to [nowEpochMs]
 */
object FeatureAccessPolicy {

    /**
     * Returns true ONLY when the snapshot has been verified by the backend,
     * carries [EntitlementTier.GOLD] and [SubscriptionAccessStatus.GOLD],
     * matches the expected product ID and allowed base plan ID,
     * and carries a non-null expiry timestamp strictly in the future.
     */
    fun isGoldUnlocked(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!snapshot.isServerVerified) return false
        if (snapshot.tier != EntitlementTier.GOLD) return false
        if (snapshot.status != SubscriptionAccessStatus.GOLD) return false
        if (snapshot.productId != BillingConstants.PRODUCT_ID_GOLD) return false
        val basePlan = snapshot.basePlanId
        if (basePlan.isNullOrBlank() || basePlan !in BillingConstants.ALLOWED_BASE_PLANS) return false
        val expiry = snapshot.expiryTimeEpochMs ?: return false
        return expiry > nowEpochMs
    }

    /**
     * Computes effective status at [nowEpochMs], automatically downgrading an expired
     * or invalid cached Gold record to [SubscriptionAccessStatus.EXPIRED_OR_REVOKED] or [SubscriptionAccessStatus.FREE].
     */
    fun effectiveStatus(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SubscriptionAccessStatus {
        if (snapshot.tier == EntitlementTier.GOLD || snapshot.status == SubscriptionAccessStatus.GOLD) {
            if (!snapshot.isServerVerified) return SubscriptionAccessStatus.FREE
            val expiry = snapshot.expiryTimeEpochMs ?: return SubscriptionAccessStatus.FREE
            if (expiry <= nowEpochMs) return SubscriptionAccessStatus.EXPIRED_OR_REVOKED
            if (snapshot.productId != BillingConstants.PRODUCT_ID_GOLD) return SubscriptionAccessStatus.FREE
            val basePlan = snapshot.basePlanId
            if (basePlan.isNullOrBlank() || basePlan !in BillingConstants.ALLOWED_BASE_PLANS) {
                return SubscriptionAccessStatus.FREE
            }
        }
        return snapshot.status
    }

    /**
     * Returns true if the given [feature] is allowed under the current entitlement state.
     */
    fun canAccess(
        feature: AppFeature,
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!feature.requiresGold) return true
        return isGoldUnlocked(snapshot, nowEpochMs)
    }

    /**
     * Maximum number of birth profiles a user may *create*.
     * Existing profiles exceeding the Free limit after expiry are ALWAYS preserved readably.
     */
    fun maxBirthProfiles(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Int = if (isGoldUnlocked(snapshot, nowEpochMs)) {
        BillingConstants.GOLD_MAX_BIRTH_PROFILES
    } else {
        BillingConstants.FREE_MAX_BIRTH_PROFILES
    }

    fun canCreateBirthProfile(
        currentProfileCount: Int,
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean = currentProfileCount < maxBirthProfiles(snapshot, nowEpochMs)

    fun aiDailyLimit(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Int = if (isGoldUnlocked(snapshot, nowEpochMs)) {
        BillingConstants.GOLD_AI_DAILY_LIMIT
    } else {
        BillingConstants.FREE_AI_DAILY_LIMIT
    }

    /**
     * App-controlled AdMob banner, native, and interstitial ads are suppressed ONLY
     * for verified active Gold users. Third-party media ads (e.g., YouTube/radio) are unaffected.
     */
    fun shouldSuppressAppAds(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean = isGoldUnlocked(snapshot, nowEpochMs)

    /**
     * Normalizes an entitlement snapshot after app restart, cache load, or clock progression.
     * Never elevates privileges; strictly downgrades expired, missing-expiry, wrong-plan, or unverified Gold states.
     */
    fun sanitizeSnapshot(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): EntitlementSnapshot {
        val status = effectiveStatus(snapshot, nowEpochMs)
        return when {
            status == SubscriptionAccessStatus.EXPIRED_OR_REVOKED &&
                snapshot.tier == EntitlementTier.GOLD -> downgradeToFree(snapshot, SubscriptionAccessStatus.EXPIRED_OR_REVOKED)
            (snapshot.tier == EntitlementTier.GOLD || snapshot.status == SubscriptionAccessStatus.GOLD) &&
                !isGoldUnlocked(snapshot, nowEpochMs) -> downgradeToFree(snapshot, SubscriptionAccessStatus.FREE)
            else -> snapshot
        }
    }

    private fun downgradeToFree(
        snapshot: EntitlementSnapshot,
        targetStatus: SubscriptionAccessStatus
    ): EntitlementSnapshot = snapshot.copy(
        tier = EntitlementTier.FREE,
        status = targetStatus,
        autoRenewing = false,
        hasRecoveryCode = false,
        aiQuota = snapshot.aiQuota.copy(
            tier = EntitlementTier.FREE,
            limit = BillingConstants.FREE_AI_DAILY_LIMIT,
            remaining = (BillingConstants.FREE_AI_DAILY_LIMIT - snapshot.aiQuota.used)
                .coerceAtLeast(0)
        )
    )
}
