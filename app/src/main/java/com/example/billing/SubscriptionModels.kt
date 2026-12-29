package com.example.billing

/**
 * Subscription tier returned by the authoritative Shubhodayam backend.
 * The client never grants [GOLD] from local preferences or UI claims alone.
 */
enum class EntitlementTier {
    FREE,
    GOLD;

    companion object {
        fun fromBackend(raw: String?): EntitlementTier =
            if (raw.equals("gold", ignoreCase = true)) GOLD else FREE
    }
}

/**
 * Complete user-facing and policy-level subscription access status.
 */
enum class SubscriptionAccessStatus {
    FREE,
    GOLD,
    PENDING,
    VERIFICATION_UNAVAILABLE,
    EXPIRED_OR_REVOKED;

    companion object {
        fun fromBackend(raw: String?): SubscriptionAccessStatus = when (raw?.trim()?.lowercase()) {
            "gold", "active", "grace_period" -> GOLD
            "pending" -> PENDING
            "expired", "revoked", "canceled", "cancelled", "on_hold", "paused", "expired_or_revoked" ->
                EXPIRED_OR_REVOKED
            "verification_unavailable" -> VERIFICATION_UNAVAILABLE
            else -> FREE
        }
    }
}

/**
 * Central catalog of implemented Shubhodayam capabilities mapped strictly to Free or Gold.
 * Only features already implemented in the app are listed.
 */
enum class AppFeature(val requiresGold: Boolean) {
    // Free tier features
    DAILY_PANCHANGAM(false),
    FESTIVAL_CALENDAR(false),
    BASIC_KUNDALI_SUMMARY(false),
    SINGLE_BIRTH_PROFILE(false),
    DAILY_HOROSCOPE(false),
    BASIC_COMPATIBILITY_SUMMARY(false),
    GENERAL_MUHURTHAM(false),
    TEMPLE_DIRECTORY(false),
    LIVE_TV_AND_RADIO(false),
    NEWS_AND_CRICKET(false),
    BASIC_GREETINGS(false),
    DAILY_UTILITIES(false),
    AI_PANDIT_BASIC(false),

    // Gold tier features (implemented in existing app modules)
    DETAILED_D1_D9_CHARTS(true),
    DETAILED_BHAVA_DASHA_ANALYSIS(true),
    ADVANCED_KUNDALI_INTERPRETATIONS(true),
    DETAILED_COMPATIBILITY_REPORT(true),
    MULTIPLE_BIRTH_PROFILES(true),
    AI_PANDIT_EXTENDED_QUOTA(true),
    AD_FREE_APP_EXPERIENCE(true),
    PERSONALIZED_MUHURTHAM(true),
    PREMIUM_GREETING_TEMPLATES(true),
    ADVANCED_YATRA_PLANNER(true),
    ENHANCED_OFFLINE_PANCHANGAM(true)
}

object BillingConstants {
    const val PACKAGE_NAME = "com.spk.shubhodaya"
    const val PRODUCT_ID_GOLD = "shubhodayam_gold"
    const val BASE_PLAN_MONTHLY = "monthly"
    const val BASE_PLAN_YEARLY = "yearly"
    val ALLOWED_BASE_PLANS: Set<String> = setOf(BASE_PLAN_MONTHLY, BASE_PLAN_YEARLY)

    const val FREE_MAX_BIRTH_PROFILES = 1
    const val GOLD_MAX_BIRTH_PROFILES = 10

    const val FREE_AI_DAILY_LIMIT = 3
    const val GOLD_AI_DAILY_LIMIT = 30

    const val MANAGE_SUBSCRIPTIONS_URL =
        "https://play.google.com/store/account/subscriptions?sku=$PRODUCT_ID_GOLD&package=$PACKAGE_NAME"
    const val PLAY_STORE_SUBSCRIPTIONS_ROOT =
        "https://play.google.com/store/account/subscriptions"

    // Proposed indicative prices shown only for owner documentation; real UI renders ProductDetails pricing.
    const val PROPOSED_MONTHLY_PRICE_INR = 49
    const val PROPOSED_YEARLY_PRICE_INR = 299
}

data class AiQuotaSnapshot(
    val tier: EntitlementTier = EntitlementTier.FREE,
    val used: Int = 0,
    val limit: Int = BillingConstants.FREE_AI_DAILY_LIMIT,
    val remaining: Int = BillingConstants.FREE_AI_DAILY_LIMIT,
    val resetAtIso: String? = null,
    val isServerSynced: Boolean = false
)

data class EntitlementSnapshot(
    val tier: EntitlementTier = EntitlementTier.FREE,
    val status: SubscriptionAccessStatus = SubscriptionAccessStatus.FREE,
    val productId: String? = null,
    val basePlanId: String? = null,
    val expiryTimeEpochMs: Long? = null,
    val autoRenewing: Boolean = false,
    val isServerVerified: Boolean = false,
    val lastVerifiedEpochMs: Long = 0L,
    val ownerUserId: String? = null,
    val hasRecoveryCode: Boolean = false,
    val aiQuota: AiQuotaSnapshot = AiQuotaSnapshot(),
    val statusMessage: String? = null
) {
    companion object {
        val DEFAULT_FREE = EntitlementSnapshot()
    }
}

data class SubscriptionPlanOffer(
    val productId: String,
    val basePlanId: String,
    val offerToken: String,
    val formattedPrice: String,
    val billingPeriodIso: String,
    val title: String,
    val isAvailable: Boolean = true
)

enum class BillingAvailabilityState {
    CONNECTING,
    READY,
    UNAVAILABLE_BACKEND,
    UNAVAILABLE_PLAY_STORE,
    PRODUCT_NOT_CONFIGURED
}

sealed interface BillingActionState {
    data object Idle : BillingActionState
    data class InProgress(val reason: String) : BillingActionState
    data class Verified(val snapshot: EntitlementSnapshot) : BillingActionState
    data object Pending : BillingActionState
    data object Canceled : BillingActionState
    data class Restored(val snapshot: EntitlementSnapshot, val restoredCount: Int) : BillingActionState
    data class Error(val code: String, val messageEn: String, val messageTe: String) : BillingActionState
}

/**
 * Result returned by the Supabase billing verification and status endpoints.
 */
sealed interface ServerBillingResult {
    data class Success(
        val snapshot: EntitlementSnapshot,
        val shouldAcknowledge: Boolean = false,
        val isReplayConflict: Boolean = false,
        val billingReady: Boolean = false,
        val playApiAuthorized: Boolean = false,
        val checkoutEnabled: Boolean = false,
        val billingReadinessReason: String? = null,
        val userId: String? = null,
        val obfuscatedAccountId: String? = null,
        val rotatedRecoveryCode: String? = null
    ) : ServerBillingResult

    data class Failure(
        val httpCode: Int,
        val errorCode: String,
        val message: String,
        val isConflict: Boolean = false,
        val isUnavailable: Boolean = false
    ) : ServerBillingResult
}

sealed interface RecoveryCodeResult {
    data class Issued(val recoveryCode: String) : RecoveryCodeResult
    data class Failure(val errorCode: String, val message: String) : RecoveryCodeResult
}
