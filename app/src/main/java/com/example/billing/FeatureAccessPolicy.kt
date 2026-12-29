package com.example.billing

/**
 * Pure, deterministic access policy for Shubhodayam Free vs Gold features.
 * All privileged entitlements strictly require server-verified Gold status with a non-expired window.
 */
object FeatureAccessPolicy {

    /**
     * Returns true ONLY when the snapshot has been verified by the backend,
     * carries [EntitlementTier.GOLD] and [SubscriptionAccessStatus.GOLD],
     * and has not expired relative to [nowEpochMs].
     */
    fun isGoldUnlocked(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!snapshot.isServerVerified) return false
        if (snapshot.tier != EntitlementTier.GOLD) return false
        if (snapshot.status != SubscriptionAccessStatus.GOLD) return false
        val expiry = snapshot.expiryTimeEpochMs
        if (expiry != null && expiry <= nowEpochMs) return false
        return true
    }

    /**
     * Computes effective status at [nowEpochMs], automatically downgrading an expired
     * cached Gold record to [SubscriptionAccessStatus.EXPIRED_OR_REVOKED].
     */
    fun effectiveStatus(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SubscriptionAccessStatus {
        val expiry = snapshot.expiryTimeEpochMs
        if (snapshot.tier == EntitlementTier.GOLD && expiry != null && expiry <= nowEpochMs) {
            return SubscriptionAccessStatus.EXPIRED_OR_REVOKED
        }
        if (snapshot.status == SubscriptionAccessStatus.GOLD && !snapshot.isServerVerified) {
            return SubscriptionAccessStatus.FREE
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
     * Normalizes an entitlement snapshot after app restart or clock progression.
     * Never elevates privileges; only downgrades expired or unverified Gold states.
     */
    fun sanitizeSnapshot(
        snapshot: EntitlementSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): EntitlementSnapshot {
        val status = effectiveStatus(snapshot, nowEpochMs)
        return when {
            status == SubscriptionAccessStatus.EXPIRED_OR_REVOKED &&
                snapshot.tier == EntitlementTier.GOLD -> snapshot.copy(
                tier = EntitlementTier.FREE,
                status = SubscriptionAccessStatus.EXPIRED_OR_REVOKED,
                autoRenewing = false,
                aiQuota = snapshot.aiQuota.copy(
                    tier = EntitlementTier.FREE,
                    limit = BillingConstants.FREE_AI_DAILY_LIMIT,
                    remaining = (BillingConstants.FREE_AI_DAILY_LIMIT - snapshot.aiQuota.used)
                        .coerceAtLeast(0)
                )
            )
            snapshot.tier == EntitlementTier.GOLD && !snapshot.isServerVerified -> snapshot.copy(
                tier = EntitlementTier.FREE,
                status = SubscriptionAccessStatus.FREE,
                autoRenewing = false,
                aiQuota = snapshot.aiQuota.copy(
                    tier = EntitlementTier.FREE,
                    limit = BillingConstants.FREE_AI_DAILY_LIMIT,
                    remaining = (BillingConstants.FREE_AI_DAILY_LIMIT - snapshot.aiQuota.used)
                        .coerceAtLeast(0)
                )
            )
            else -> snapshot
        }
    }
}
