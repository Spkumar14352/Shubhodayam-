package com.example.ads

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsManagerTest {

    @After
    fun tearDown() {
        AdsManager.resetForTest()
    }

    @Test
    fun debugBuildExclusivelyUsesGoogleTestIdsEvenWhenProductionIdsAreConfigured() {
        val prodAppId = "ca-app-pub-1234567890123456~9876543210"
        val prodBannerId = "ca-app-pub-1234567890123456/1111111111"
        val prodInterstitialId = "ca-app-pub-1234567890123456/2222222222"
        val prodNativeId = "ca-app-pub-1234567890123456/3333333333"

        val config = AdMobConfig.resolve(
            isDebugBuild = true,
            isReleaseAppConfigured = true,
            rawAppId = prodAppId,
            rawBannerUnitId = prodBannerId,
            rawInterstitialUnitId = prodInterstitialId,
            rawNativeUnitId = prodNativeId
        )

        assertTrue(config.hasUsableAppId)
        assertEquals(AdMobConfig.GOOGLE_TEST_APP_ID, config.appId)
        assertEquals(AdMobConfig.GOOGLE_TEST_BANNER_UNIT_ID, config.bannerUnitId)
        assertEquals("ca-app-pub-3940256099942544/9214589741", config.bannerUnitId)
        assertEquals(AdMobConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID, config.interstitialUnitId)
        assertEquals(AdMobConfig.GOOGLE_TEST_NATIVE_UNIT_ID, config.nativeUnitId)

        assertNotEquals(prodAppId, config.appId)
        assertNotEquals(prodBannerId, config.bannerUnitId)
        assertNotEquals(prodInterstitialId, config.interstitialUnitId)
        assertNotEquals(prodNativeId, config.nativeUnitId)
    }

    @Test
    fun debugBuildFallsBackToGoogleTestIdsWhenEnvBlankOrInvalid() {
        val config = AdMobConfig.resolve(
            isDebugBuild = true,
            isReleaseAppConfigured = false,
            rawAppId = "",
            rawBannerUnitId = "MY_ADMOB_BANNER_UNIT_ID",
            rawInterstitialUnitId = "invalid",
            rawNativeUnitId = ""
        )

        assertTrue(config.hasUsableAppId)
        assertEquals(AdMobConfig.GOOGLE_TEST_APP_ID, config.appId)
        assertEquals(AdMobConfig.GOOGLE_TEST_BANNER_UNIT_ID, config.bannerUnitId)
        assertEquals(AdMobConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID, config.interstitialUnitId)
        assertEquals(AdMobConfig.GOOGLE_TEST_NATIVE_UNIT_ID, config.nativeUnitId)
    }

    @Test
    fun releaseBuildDisablesAdsWhenNotConfigured() {
        val config = AdMobConfig.resolve(
            isDebugBuild = false,
            isReleaseAppConfigured = false,
            rawAppId = "",
            rawBannerUnitId = "",
            rawInterstitialUnitId = "",
            rawNativeUnitId = ""
        )

        assertFalse(config.hasUsableAppId)
        assertNull(config.appId)
        assertNull(config.bannerUnitId)
        assertNull(config.interstitialUnitId)
        assertNull(config.nativeUnitId)
    }

    @Test
    fun releaseBuildRejectsGoogleTestIdsEvenIfProvided() {
        val config = AdMobConfig.resolve(
            isDebugBuild = false,
            isReleaseAppConfigured = true,
            rawAppId = AdMobConfig.GOOGLE_TEST_APP_ID,
            rawBannerUnitId = AdMobConfig.GOOGLE_TEST_BANNER_UNIT_ID,
            rawInterstitialUnitId = AdMobConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID,
            rawNativeUnitId = AdMobConfig.GOOGLE_TEST_NATIVE_UNIT_ID
        )

        assertFalse(config.hasUsableAppId)
        assertNull(config.appId)
        assertNull(config.bannerUnitId)
    }

    @Test
    fun releaseBuildAcceptsGenuineProductionIdsOnly() {
        val prodAppId = "ca-app-pub-1234567890123456~1234567890"
        val prodBannerId = "ca-app-pub-1234567890123456/1111111111"
        val prodInterstitialId = "ca-app-pub-1234567890123456/2222222222"

        val config = AdMobConfig.resolve(
            isDebugBuild = false,
            isReleaseAppConfigured = true,
            rawAppId = prodAppId,
            rawBannerUnitId = prodBannerId,
            rawInterstitialUnitId = prodInterstitialId,
            rawNativeUnitId = AdMobConfig.GOOGLE_TEST_NATIVE_UNIT_ID // test unit rejected in release
        )

        assertTrue(config.hasUsableAppId)
        assertEquals(prodAppId, config.appId)
        assertEquals(prodBannerId, config.bannerUnitId)
        assertEquals(prodInterstitialId, config.interstitialUnitId)
        assertNull(config.nativeUnitId)
    }

    @Test
    fun interstitialBlockedWhenConsentMissingOrRadioPlayingOrWithinCooldown() {
        val now = 1_000_000L

        assertFalse(
            AdsManager.shouldShowInterstitial(
                canRequestAds = false,
                hasAdReady = true,
                isRadioPlaying = false,
                actionsSinceLast = 10,
                nowMs = now,
                lastShownMs = 0L
            )
        )
        assertFalse(
            AdsManager.shouldShowInterstitial(
                canRequestAds = true,
                hasAdReady = true,
                isRadioPlaying = true,
                actionsSinceLast = 10,
                nowMs = now,
                lastShownMs = 0L
            )
        )
        assertFalse(
            AdsManager.shouldShowInterstitial(
                canRequestAds = true,
                hasAdReady = true,
                isRadioPlaying = false,
                actionsSinceLast = AdsManager.INTERSTITIAL_MIN_ACTIONS - 1,
                nowMs = now,
                lastShownMs = 0L
            )
        )
        assertFalse(
            AdsManager.shouldShowInterstitial(
                canRequestAds = true,
                hasAdReady = true,
                isRadioPlaying = false,
                actionsSinceLast = AdsManager.INTERSTITIAL_MIN_ACTIONS,
                nowMs = now,
                lastShownMs = now - (AdsManager.INTERSTITIAL_MIN_INTERVAL_MS - 1_000L)
            )
        )
        assertTrue(
            AdsManager.shouldShowInterstitial(
                canRequestAds = true,
                hasAdReady = true,
                isRadioPlaying = false,
                actionsSinceLast = AdsManager.INTERSTITIAL_MIN_ACTIONS,
                nowMs = now,
                lastShownMs = now - AdsManager.INTERSTITIAL_MIN_INTERVAL_MS
            )
        )
    }

    @Test
    fun bannerAndNativeUnitResolutionRespectsConsentState() {
        val debugConfig = AdMobConfig.resolve(
            isDebugBuild = true,
            isReleaseAppConfigured = false,
            rawAppId = "",
            rawBannerUnitId = "",
            rawInterstitialUnitId = "",
            rawNativeUnitId = ""
        )

        AdsManager.resetForTest(
            customConfig = debugConfig,
            state = AdsUiState(isAdsConfigured = true, canRequestAds = false)
        )
        assertNull(AdsManager.resolveBannerUnitId())
        assertNull(AdsManager.resolveNativeUnitId())

        AdsManager.resetForTest(
            customConfig = debugConfig,
            state = AdsUiState(isAdsConfigured = true, canRequestAds = true)
        )
        assertEquals(AdMobConfig.GOOGLE_TEST_BANNER_UNIT_ID, AdsManager.resolveBannerUnitId())
        assertEquals(AdMobConfig.GOOGLE_TEST_NATIVE_UNIT_ID, AdsManager.resolveNativeUnitId())
    }

    @Test
    fun consentStateTransitionsControlInterstitialAndPrivacyOptionsGate() {
        val debugConfig = AdMobConfig.resolve(
            isDebugBuild = true,
            isReleaseAppConfigured = false,
            rawAppId = "",
            rawBannerUnitId = "",
            rawInterstitialUnitId = "",
            rawNativeUnitId = ""
        )

        AdsManager.resetForTest(
            customConfig = debugConfig,
            state = AdsUiState(
                isAdsConfigured = true,
                isConsentFlowCompleted = true,
                canRequestAds = false,
                privacyOptionsRequired = true
            )
        )
        assertNull(AdsManager.resolveInterstitialUnitId())
        assertTrue(AdsManager.uiState.value.privacyOptionsRequired)

        AdsManager.resetForTest(
            customConfig = debugConfig,
            state = AdsUiState(
                isAdsConfigured = true,
                isConsentFlowCompleted = true,
                canRequestAds = true,
                privacyOptionsRequired = true
            )
        )
        assertEquals(AdMobConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID, AdsManager.resolveInterstitialUnitId())
        assertTrue(AdsManager.uiState.value.canRequestAds)
    }
}
