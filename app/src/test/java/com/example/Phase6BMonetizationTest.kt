package com.example

import com.example.ads.AdMobConfig
import com.example.ads.AdsManager
import com.example.ads.AdsUiState
import com.example.billing.AiQuotaSnapshot
import com.example.billing.AppFeature
import com.example.billing.BillingConstants
import com.example.billing.EntitlementManager
import com.example.billing.EntitlementSnapshot
import com.example.billing.EntitlementTier
import com.example.billing.FeatureAccessPolicy
import com.example.billing.PlayBillingManager
import com.example.billing.ServerBillingResult
import com.example.billing.SubscriptionAccessStatus
import com.example.billing.SubscriptionVerificationClient
import com.example.services.AiPanditFallbackReason
import com.example.services.AiPanditService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase6BMonetizationTest {

    private val testAdConfig = AdMobConfig(
        isDebugBuild = true,
        appId = "ca-app-pub-3940256099942544~3347511713",
        bannerUnitId = "ca-app-pub-3940256099942544/9214589741",
        interstitialUnitId = "ca-app-pub-3940256099942544/1033173712",
        nativeUnitId = "ca-app-pub-3940256099942544/2247696110"
    )

    @Before
    fun setUp() {
        AdsManager.resetForTest(
            customConfig = testAdConfig,
            state = AdsUiState(
                isAdsConfigured = true,
                isConsentFlowCompleted = true,
                canRequestAds = true,
                isDebugAds = true,
                isGoldAdSuppressed = false
            )
        )
        EntitlementManager.resetForTest()
    }

    @After
    fun tearDown() {
        EntitlementManager.resetForTest()
        AdsManager.resetForTest()
    }

    @Test
    fun freeFeaturesAlwaysAccessible_goldFeaturesRequireServerVerifiedActiveGold() {
        val now = 1_750_000_000_000L
        val free = EntitlementSnapshot.DEFAULT_FREE
        val unverifiedGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            expiryTimeEpochMs = now + 86_400_000L,
            isServerVerified = false
        )
        val pendingGold = EntitlementSnapshot(
            tier = EntitlementTier.FREE,
            status = SubscriptionAccessStatus.PENDING,
            isServerVerified = true
        )
        val expiredGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            expiryTimeEpochMs = now - 1_000L,
            isServerVerified = true
        )
        val verifiedGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_YEARLY,
            expiryTimeEpochMs = now + 86_400_000L,
            autoRenewing = true,
            isServerVerified = true
        )

        AppFeature.entries.forEach { feature ->
            if (!feature.requiresGold) {
                assertTrue("Free feature $feature must be accessible on Free", FeatureAccessPolicy.canAccess(feature, free, now))
                assertTrue("Free feature $feature must stay accessible when expired", FeatureAccessPolicy.canAccess(feature, expiredGold, now))
            } else {
                assertFalse("Gold feature $feature must stay locked on Free", FeatureAccessPolicy.canAccess(feature, free, now))
                assertFalse("Gold feature $feature must stay locked on unverified Gold", FeatureAccessPolicy.canAccess(feature, unverifiedGold, now))
                assertFalse("Gold feature $feature must stay locked while Pending", FeatureAccessPolicy.canAccess(feature, pendingGold, now))
                assertFalse("Gold feature $feature must stay locked when expired", FeatureAccessPolicy.canAccess(feature, expiredGold, now))
                assertTrue("Gold feature $feature must unlock for server-verified Gold", FeatureAccessPolicy.canAccess(feature, verifiedGold, now))
            }
        }
    }

    @Test
    fun birthProfileCapAllows1FreeAnd10Gold_andPreservesExistingCountChecks() {
        val now = 1_750_000_000_000L
        val free = EntitlementSnapshot.DEFAULT_FREE
        val verifiedGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            expiryTimeEpochMs = now + 86_400_000L,
            isServerVerified = true
        )

        assertEquals(1, FeatureAccessPolicy.maxBirthProfiles(free, now))
        assertTrue(FeatureAccessPolicy.canCreateBirthProfile(0, free, now))
        assertFalse(FeatureAccessPolicy.canCreateBirthProfile(1, free, now))
        // Expired user who previously saved 4 profiles cannot create a 5th, while existing profiles remain untouched.
        assertFalse(FeatureAccessPolicy.canCreateBirthProfile(4, free, now))

        assertEquals(10, FeatureAccessPolicy.maxBirthProfiles(verifiedGold, now))
        assertTrue(FeatureAccessPolicy.canCreateBirthProfile(9, verifiedGold, now))
        assertFalse(FeatureAccessPolicy.canCreateBirthProfile(10, verifiedGold, now))
    }

    @Test
    fun goldAdSuppressionBlocksBannerNativeAndInterstitial_andRestoresWhenExpired() {
        val now = 1_750_000_000_000L
        // Free user with consent receives ads.
        assertNotNull(AdsManager.resolveBannerUnitId())
        assertNotNull(AdsManager.resolveNativeUnitId())
        assertNotNull(AdsManager.resolveInterstitialUnitId())
        assertTrue(
            AdsManager.shouldShowInterstitial(
                canRequestAds = true,
                hasAdReady = true,
                isRadioPlaying = false,
                actionsSinceLast = 5,
                nowMs = now,
                lastShownMs = 0L,
                isGoldAdSuppressed = false
            )
        )

        // Verified Gold suppresses all app-controlled ads immediately.
        val verifiedGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            expiryTimeEpochMs = now + 60_000L,
            isServerVerified = true
        )
        EntitlementManager.applySnapshot(verifiedGold, persist = false, nowEpochMs = now)
        assertTrue(AdsManager.uiState.value.isGoldAdSuppressed)
        assertNull(AdsManager.resolveBannerUnitId())
        assertNull(AdsManager.resolveNativeUnitId())
        assertNull(AdsManager.resolveInterstitialUnitId())
        assertFalse(
            AdsManager.shouldShowInterstitial(
                canRequestAds = true,
                hasAdReady = true,
                isRadioPlaying = false,
                actionsSinceLast = 10,
                nowMs = now,
                lastShownMs = 0L,
                isGoldAdSuppressed = true
            )
        )

        // Once expired, sanitization downgrades to Free and re-enables consented Free ads.
        EntitlementManager.applySnapshot(verifiedGold, persist = false, nowEpochMs = now + 120_000L)
        assertFalse(AdsManager.uiState.value.isGoldAdSuppressed)
        assertEquals(SubscriptionAccessStatus.EXPIRED_OR_REVOKED, EntitlementManager.entitlement.value.status)
        assertNotNull(AdsManager.resolveBannerUnitId())
    }

    @Test
    fun serverBillingResponseParserHandlesActivePendingExpiredAndAcknowledgementFlag() {
        val now = 1_750_000_000_000L
        val futureMs = now + 30L * 24 * 60 * 60 * 1000
        val activeBody = """
            {
              "entitlement": {
                "tier": "GOLD",
                "status": "GOLD",
                "productId": "shubhodayam_gold",
                "basePlanId": "yearly",
                "expiryTimeEpochMs": $futureMs,
                "autoRenewing": true,
                "verified": true
              },
              "quota": {
                "tier": "GOLD",
                "used": 4,
                "limit": 30,
                "remaining": 26,
                "resetAt": "2026-12-30T00:00:00Z"
              },
              "shouldAcknowledge": true
            }
        """.trimIndent()

        val activeRes = SubscriptionVerificationClient.parseSuccessResponse(activeBody, true, now)
        assertTrue(activeRes is ServerBillingResult.Success)
        val ok = activeRes as ServerBillingResult.Success
        assertTrue(ok.shouldAcknowledge)
        assertTrue(FeatureAccessPolicy.isGoldUnlocked(ok.snapshot, now))
        assertEquals(26, ok.snapshot.aiQuota.remaining)
        assertEquals(30, ok.snapshot.aiQuota.limit)

        val pendingBody = """
            {
              "entitlement": { "tier": "GOLD", "status": "PENDING", "verified": true },
              "shouldAcknowledge": true
            }
        """.trimIndent()
        val pendingRes = SubscriptionVerificationClient.parseSuccessResponse(pendingBody, true, now) as ServerBillingResult.Success
        assertFalse(pendingRes.shouldAcknowledge)
        assertFalse(FeatureAccessPolicy.isGoldUnlocked(pendingRes.snapshot, now))
    }

    @Test
    fun aiPanditParsesQuotaAndDistinguishesDailyQuotaVsGlobalCapacityMessages() {
        val quotaBody = """
            {
              "error": "limit reached",
              "reason": "daily_quota_exceeded",
              "quota": { "tier": "FREE", "used": 3, "limit": 3, "remaining": 0, "resetAt": "2026-12-30T00:00:00Z" }
            }
        """.trimIndent()
        val parsed = AiPanditService.parseQuotaFromResponseBody(quotaBody)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.used)
        assertEquals(3, parsed.limit)
        assertEquals(0, parsed.remaining)

        val dailyEn = AiPanditService.unavailableMessage(
            isTelugu = false,
            reason = AiPanditFallbackReason.QUOTA_EXCEEDED,
            httpCode = 429,
            errorCode = "daily_quota_exceeded"
        )
        val globalEn = AiPanditService.unavailableMessage(
            isTelugu = false,
            reason = AiPanditFallbackReason.GLOBAL_CAPACITY,
            httpCode = 429,
            errorCode = "global_capacity_reached"
        )
        assertTrue(dailyEn.contains("30 questions/day"))
        assertTrue(globalEn.contains("not counted"))

        val dailyTe = AiPanditService.unavailableMessage(
            isTelugu = true,
            reason = AiPanditFallbackReason.QUOTA_EXCEEDED,
            httpCode = 429,
            errorCode = "daily_quota_exceeded"
        )
        assertTrue(dailyTe.contains("గోల్డ్"))
    }

    @Test
    fun accountDeletionResetsEntitlementAndAdSuppression_andBillingErrorsMapBilingually() {
        val now = 1_750_000_000_000L
        EntitlementManager.applySnapshot(
            EntitlementSnapshot(
                tier = EntitlementTier.GOLD,
                status = SubscriptionAccessStatus.GOLD,
                expiryTimeEpochMs = now + 86_400_000L,
                isServerVerified = true
            ),
            persist = false,
            nowEpochMs = now
        )
        assertTrue(EntitlementManager.isGoldActive(now))
        EntitlementManager.resetForAccountDeletion()
        assertFalse(EntitlementManager.isGoldActive(now))
        assertFalse(AdsManager.uiState.value.isGoldAdSuppressed)
        assertEquals(AiQuotaSnapshot().limit, EntitlementManager.entitlement.value.aiQuota.limit)

        val err = PlayBillingManager.mapBillingFailure(3) // BILLING_UNAVAILABLE
        assertEquals("billing_unavailable", err.code)
        assertTrue(err.messageEn.isNotBlank())
        assertTrue(err.messageTe.isNotBlank())
    }
}
