package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
import com.example.data.repository.SessionCipher
import com.example.data.repository.SupabaseSessionProvider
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
import java.util.Base64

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

    private class FakeSessionCipher(var failDecrypt: Boolean = false) : SessionCipher {
        override fun encrypt(plaintext: String): String = "enc:${plaintext.reversed()}"
        override fun decrypt(ciphertext: String): String? {
            if (failDecrypt || !ciphertext.startsWith("enc:")) return null
            return ciphertext.removePrefix("enc:").reversed()
        }
    }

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
        EntitlementManager.resetForTest(client = SubscriptionVerificationClient(currentUserIdProvider = { null }))
    }

    @After
    fun tearDown() {
        EntitlementManager.resetForTest(client = SubscriptionVerificationClient(currentUserIdProvider = { null }))
        AdsManager.resetForTest()
    }

    @Test
    fun freeFeaturesAlwaysAccessible_goldFeaturesRequireServerVerifiedActiveGoldWithExpiryAndAllowedPlan() {
        val now = 1_750_000_000_000L
        val free = EntitlementSnapshot.DEFAULT_FREE
        val unverifiedGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_YEARLY,
            expiryTimeEpochMs = now + 86_400_000L,
            isServerVerified = false
        )
        val nullExpiryGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_YEARLY,
            expiryTimeEpochMs = null,
            isServerVerified = true
        )
        val badBasePlanGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = "unknown_plan",
            expiryTimeEpochMs = now + 86_400_000L,
            isServerVerified = true
        )
        val wrongProductGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = "other_sku",
            basePlanId = BillingConstants.BASE_PLAN_MONTHLY,
            expiryTimeEpochMs = now + 86_400_000L,
            isServerVerified = true
        )
        val pendingGold = EntitlementSnapshot(
            tier = EntitlementTier.FREE,
            status = SubscriptionAccessStatus.PENDING,
            isServerVerified = true
        )
        val expiredGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_MONTHLY,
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
                assertFalse("Gold feature $feature must stay locked on null expiry", FeatureAccessPolicy.canAccess(feature, nullExpiryGold, now))
                assertFalse("Gold feature $feature must stay locked on bad base plan", FeatureAccessPolicy.canAccess(feature, badBasePlanGold, now))
                assertFalse("Gold feature $feature must stay locked on wrong product", FeatureAccessPolicy.canAccess(feature, wrongProductGold, now))
                assertFalse("Gold feature $feature must stay locked while Pending", FeatureAccessPolicy.canAccess(feature, pendingGold, now))
                assertFalse("Gold feature $feature must stay locked when expired", FeatureAccessPolicy.canAccess(feature, expiredGold, now))
                assertTrue("Gold feature $feature must unlock for valid server-verified Gold", FeatureAccessPolicy.canAccess(feature, verifiedGold, now))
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
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_MONTHLY,
            expiryTimeEpochMs = now + 86_400_000L,
            isServerVerified = true
        )

        assertEquals(1, FeatureAccessPolicy.maxBirthProfiles(free, now))
        assertTrue(FeatureAccessPolicy.canCreateBirthProfile(0, free, now))
        assertFalse(FeatureAccessPolicy.canCreateBirthProfile(1, free, now))
        assertFalse(FeatureAccessPolicy.canCreateBirthProfile(4, free, now))

        assertEquals(10, FeatureAccessPolicy.maxBirthProfiles(verifiedGold, now))
        assertTrue(FeatureAccessPolicy.canCreateBirthProfile(9, verifiedGold, now))
        assertFalse(FeatureAccessPolicy.canCreateBirthProfile(10, verifiedGold, now))
    }

    @Test
    fun goldAdSuppressionBlocksBannerNativeAndInterstitial_andRestoresWhenExpired() {
        val now = 1_750_000_000_000L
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

        val verifiedGold = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_YEARLY,
            expiryTimeEpochMs = now + 60_000L,
            isServerVerified = true
        )
        EntitlementManager.applySnapshot(verifiedGold, persist = false, nowEpochMs = now)
        assertTrue(AdsManager.uiState.value.isGoldAdSuppressed)
        assertNull(AdsManager.resolveBannerUnitId())
        assertNull(AdsManager.resolveNativeUnitId())
        assertNull(AdsManager.resolveInterstitialUnitId())

        EntitlementManager.applySnapshot(verifiedGold, persist = false, nowEpochMs = now + 120_000L)
        assertFalse(AdsManager.uiState.value.isGoldAdSuppressed)
        assertEquals(SubscriptionAccessStatus.EXPIRED_OR_REVOKED, EntitlementManager.entitlement.value.status)
        assertNotNull(AdsManager.resolveBannerUnitId())
    }

    @Test
    fun encryptedEntitlementCacheBindsToUserId_andFailsClosedOnTamperOrAccountSwitch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testPrefs = context.getSharedPreferences("test_entitlement_hotfix", Context.MODE_PRIVATE)
        testPrefs.edit().clear().commit()
        val cipher = FakeSessionCipher()
        val now = System.currentTimeMillis()
        val clientA = SubscriptionVerificationClient(currentUserIdProvider = { "user-uuid-a" })

        EntitlementManager.resetForTest(client = clientA, cipher = cipher, testPrefs = testPrefs)
        val goldA = EntitlementSnapshot(
            tier = EntitlementTier.GOLD,
            status = SubscriptionAccessStatus.GOLD,
            productId = BillingConstants.PRODUCT_ID_GOLD,
            basePlanId = BillingConstants.BASE_PLAN_YEARLY,
            expiryTimeEpochMs = now + 3_600_000L,
            isServerVerified = true,
            ownerUserId = "user-uuid-a"
        )
        EntitlementManager.applySnapshot(goldA, persist = true, nowEpochMs = now)

        // Same authenticated user reads encrypted cache successfully.
        val reloadedSame = EntitlementManager.loadSanitizedCache("user-uuid-a", now)
        assertTrue(FeatureAccessPolicy.isGoldUnlocked(reloadedSame, now))
        assertEquals("user-uuid-a", reloadedSame.ownerUserId)

        // Different authenticated user MUST NOT inherit user A's cached Gold.
        val reloadedOther = EntitlementManager.loadSanitizedCache("user-uuid-b", now)
        assertFalse(FeatureAccessPolicy.isGoldUnlocked(reloadedOther, now))
        assertEquals(EntitlementTier.FREE, reloadedOther.tier)

        // Re-persist and simulate tampering / Keystore invalidation -> fails closed to FREE.
        EntitlementManager.applySnapshot(goldA, persist = true, nowEpochMs = now)
        cipher.failDecrypt = true
        val tampered = EntitlementManager.loadSanitizedCache("user-uuid-a", now)
        assertFalse(FeatureAccessPolicy.isGoldUnlocked(tampered, now))
        assertEquals(EntitlementTier.FREE, tampered.tier)

        // Corrupted plaintext value written directly to prefs is rejected and cleared.
        cipher.failDecrypt = false
        testPrefs.edit().putString("enc_entitlement_v2", "tampered_not_valid").commit()
        val corrupted = EntitlementManager.loadSanitizedCache("user-uuid-a", now)
        assertEquals(EntitlementTier.FREE, corrupted.tier)
        testPrefs.edit().clear().commit()
    }

    @Test
    fun backendReadinessGatesCheckout_andJwtSubjectDecoderParsesSubClaim() {
        val fakeClient = SubscriptionVerificationClient(
            verifyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/billing-verify" },
            statusUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/billing-status" },
            supabaseUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co" },
            anonKeyProvider = { "sb_publishable_test_key_1234567890" },
            currentUserIdProvider = { "user-123" }
        )
        EntitlementManager.resetForTest(client = fakeClient)
        // Even with valid URLs, checkout MUST stay disabled until live server confirms authorization,
        // checkoutEnabled, AND provides an obfuscatedAccountId for purchase binding.
        assertTrue(EntitlementManager.isBackendConfigured())
        assertFalse(EntitlementManager.isCheckoutBackendReady())
        EntitlementManager.setBackendBillingReadyForTest(true, obfuscatedAccountId = null)
        assertFalse(EntitlementManager.isCheckoutBackendReady())
        EntitlementManager.setBackendBillingReadyForTest(true, obfuscatedAccountId = "shb_verified_binding")
        assertTrue(EntitlementManager.isCheckoutBackendReady())

        val header = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"HS256"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"sub":"abc-user-999","role":"authenticated"}""".toByteArray())
        assertEquals("abc-user-999", SupabaseSessionProvider.decodeJwtSubject("$header.$payload.sig"))
        assertNull(SupabaseSessionProvider.decodeJwtSubject("malformed"))
    }

    @Test
    fun serverBillingResponseParserHandlesActivePendingExpiredMissingExpiryAndBillingReady() {
        val now = 1_750_000_000_000L
        val futureMs = now + 30L * 24 * 60 * 60 * 1000
        val activeBody = """
            {
              "userId": "u-42",
              "billingReady": true,
              "playApiAuthorized": true,
              "checkoutEnabled": true,
              "billingReadinessReason": "ready",
              "obfuscatedAccountId": "shb_opaque123",
              "rotatedRecoveryCode": "SHUB-AAAA-BBBB-CCCC-DDDD",
              "entitlement": {
                "tier": "GOLD",
                "status": "GOLD",
                "productId": "shubhodayam_gold",
                "basePlanId": "yearly",
                "expiryTimeEpochMs": $futureMs,
                "autoRenewing": true,
                "verified": true,
                "hasRecoveryCode": true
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

        val ok = SubscriptionVerificationClient.parseSuccessResponse(activeBody, true, now) as ServerBillingResult.Success
        assertTrue(ok.shouldAcknowledge)
        assertTrue(ok.billingReady)
        assertTrue(ok.playApiAuthorized)
        assertTrue(ok.checkoutEnabled)
        assertEquals("ready", ok.billingReadinessReason)
        assertEquals("u-42", ok.userId)
        assertEquals("shb_opaque123", ok.obfuscatedAccountId)
        assertEquals("SHUB-AAAA-BBBB-CCCC-DDDD", ok.rotatedRecoveryCode)
        assertTrue(FeatureAccessPolicy.isGoldUnlocked(ok.snapshot, now))
        assertEquals(26, ok.snapshot.aiQuota.remaining)

        // Even if billingReady claims true, missing playApiAuthorized or checkoutEnabled MUST keep checkout disabled.
        val unverifiedAuthBody = """
            {
              "billingReady": true,
              "playApiAuthorized": false,
              "checkoutEnabled": true,
              "billingReadinessReason": "play_unauthorized",
              "entitlement": { "tier": "FREE", "status": "FREE", "verified": true }
            }
        """.trimIndent()
        val unauthRes = SubscriptionVerificationClient.parseSuccessResponse(unverifiedAuthBody, false, now) as ServerBillingResult.Success
        assertFalse(unauthRes.billingReady)
        assertFalse(unauthRes.playApiAuthorized)

        val checkoutFlagOffBody = """
            {
              "billingReady": true,
              "playApiAuthorized": true,
              "checkoutEnabled": false,
              "billingReadinessReason": "checkout_disabled_pending_verification",
              "entitlement": { "tier": "FREE", "status": "FREE", "verified": true }
            }
        """.trimIndent()
        val flagOffRes = SubscriptionVerificationClient.parseSuccessResponse(checkoutFlagOffBody, false, now) as ServerBillingResult.Success
        assertFalse(flagOffRes.billingReady)
        assertTrue(flagOffRes.playApiAuthorized)
        assertFalse(flagOffRes.checkoutEnabled)

        // Null expiry from server MUST downgrade to FREE and suppress acknowledgement.
        val missingExpiryBody = """
            {
              "billingReady": true,
              "playApiAuthorized": true,
              "checkoutEnabled": true,
              "entitlement": {
                "tier": "GOLD",
                "status": "GOLD",
                "productId": "shubhodayam_gold",
                "basePlanId": "monthly",
                "verified": true
              },
              "shouldAcknowledge": true
            }
        """.trimIndent()
        val missingRes = SubscriptionVerificationClient.parseSuccessResponse(missingExpiryBody, true, now) as ServerBillingResult.Success
        assertFalse(missingRes.shouldAcknowledge)
        assertFalse(FeatureAccessPolicy.isGoldUnlocked(missingRes.snapshot, now))
        assertEquals(EntitlementTier.FREE, missingRes.snapshot.tier)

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
    }

    @Test
    fun accountDeletionResetsEntitlementAndAdSuppression_andServerErrorsMapBilingually() {
        val now = 1_750_000_000_000L
        EntitlementManager.resetForTest(client = SubscriptionVerificationClient(currentUserIdProvider = { "u-1" }))
        EntitlementManager.applySnapshot(
            EntitlementSnapshot(
                tier = EntitlementTier.GOLD,
                status = SubscriptionAccessStatus.GOLD,
                productId = BillingConstants.PRODUCT_ID_GOLD,
                basePlanId = BillingConstants.BASE_PLAN_MONTHLY,
                expiryTimeEpochMs = now + 86_400_000L,
                isServerVerified = true,
                ownerUserId = "u-1"
            ),
            persist = false,
            nowEpochMs = now
        )
        EntitlementManager.setBackendBillingReadyForTest(true)
        assertTrue(EntitlementManager.isGoldActive(now))
        EntitlementManager.resetForAccountDeletion()
        assertFalse(EntitlementManager.isGoldActive(now))
        assertFalse(EntitlementManager.isBackendBillingReady.value)
        assertFalse(AdsManager.uiState.value.isGoldAdSuppressed)
        assertEquals(AiQuotaSnapshot().limit, EntitlementManager.entitlement.value.aiQuota.limit)

        val bindingErr = PlayBillingManager.mapServerFailure(
            ServerBillingResult.Failure(409, "account_binding_mismatch", "mismatch", isConflict = true)
        )
        assertTrue(bindingErr.messageEn.contains("Google Play account"))
        assertTrue(bindingErr.messageTe.isNotBlank())

        val conflictErr = PlayBillingManager.mapServerFailure(
            ServerBillingResult.Failure(409, "token_owned_by_another_user", "owned", isConflict = true)
        )
        assertTrue(conflictErr.messageEn.contains("Recovery Code"))
        assertTrue(conflictErr.messageTe.isNotBlank())

        val tombstoneErr = PlayBillingManager.mapServerFailure(
            ServerBillingResult.Failure(409, "token_tombstoned_deleted_account", "deleted", isConflict = true)
        )
        assertTrue(tombstoneErr.messageEn.contains("deleted account"))
        assertTrue(tombstoneErr.messageTe.isNotBlank())

        val billingErr = PlayBillingManager.mapBillingFailure(3) // BILLING_UNAVAILABLE
        assertEquals("billing_unavailable", billingErr.code)
        assertTrue(billingErr.messageEn.isNotBlank())
        assertTrue(billingErr.messageTe.isNotBlank())
    }
}
