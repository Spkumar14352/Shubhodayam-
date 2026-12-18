package com.example.ads

import com.example.BuildConfig

/**
 * Resolves AdMob application and ad-unit IDs while enforcing strict separation
 * between development test inventory and production release configuration.
 */
data class AdMobConfig(
    val isDebugBuild: Boolean,
    val appId: String?,
    val bannerUnitId: String?,
    val interstitialUnitId: String?,
    val nativeUnitId: String?
) {
    val hasUsableAppId: Boolean get() = appId != null
    val hasBannerUnit: Boolean get() = hasUsableAppId && bannerUnitId != null
    val hasInterstitialUnit: Boolean get() = hasUsableAppId && interstitialUnitId != null
    val hasNativeUnit: Boolean get() = hasUsableAppId && nativeUnitId != null

    companion object {
        // Official Google Mobile Ads test IDs — used exclusively for debug builds.
        const val GOOGLE_TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val GOOGLE_TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
        const val GOOGLE_TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
        const val GOOGLE_TEST_NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

        private const val UNCONFIGURED_RELEASE_APP_ID = "ca-app-pub-0000000000000000~0000000000"
        private const val TEST_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"

        private val APP_ID_PATTERN = Regex("^ca-app-pub-[0-9]{16}~[0-9]{10}$")
        private val UNIT_ID_PATTERN = Regex("^ca-app-pub-[0-9]{16}/[0-9]{10}$")

        fun fromBuildConfig(): AdMobConfig = resolve(
            isDebugBuild = BuildConfig.DEBUG,
            isReleaseAppConfigured = BuildConfig.ADMOB_RELEASE_APP_CONFIGURED,
            rawAppId = BuildConfig.ADMOB_APP_ID,
            rawBannerUnitId = BuildConfig.ADMOB_BANNER_UNIT_ID,
            rawInterstitialUnitId = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID,
            rawNativeUnitId = BuildConfig.ADMOB_NATIVE_UNIT_ID
        )

        fun resolve(
            isDebugBuild: Boolean,
            isReleaseAppConfigured: Boolean,
            rawAppId: String?,
            rawBannerUnitId: String?,
            rawInterstitialUnitId: String?,
            rawNativeUnitId: String?
        ): AdMobConfig {
            if (isDebugBuild) {
                // Debug builds MUST ignore configured production IDs and exclusively use Google test IDs.
                return AdMobConfig(
                    isDebugBuild = true,
                    appId = GOOGLE_TEST_APP_ID,
                    bannerUnitId = GOOGLE_TEST_BANNER_UNIT_ID,
                    interstitialUnitId = GOOGLE_TEST_INTERSTITIAL_UNIT_ID,
                    nativeUnitId = GOOGLE_TEST_NATIVE_UNIT_ID
                )
            }

            val cleanedAppId = rawAppId.orEmpty().trim()
            val cleanedBanner = rawBannerUnitId.orEmpty().trim()
            val cleanedInterstitial = rawInterstitialUnitId.orEmpty().trim()
            val cleanedNative = rawNativeUnitId.orEmpty().trim()

            // Production release: NEVER fall back to Google test IDs or invent IDs.
            if (!isReleaseAppConfigured) {
                return AdMobConfig(
                    isDebugBuild = false,
                    appId = null,
                    bannerUnitId = null,
                    interstitialUnitId = null,
                    nativeUnitId = null
                )
            }

            val validProdAppId = cleanedAppId.takeIf { isValidProductionAppId(it) }
                ?: return AdMobConfig(
                    isDebugBuild = false,
                    appId = null,
                    bannerUnitId = null,
                    interstitialUnitId = null,
                    nativeUnitId = null
                )

            return AdMobConfig(
                isDebugBuild = false,
                appId = validProdAppId,
                bannerUnitId = cleanedBanner.takeIf { isValidProductionUnitId(it) },
                interstitialUnitId = cleanedInterstitial.takeIf { isValidProductionUnitId(it) },
                nativeUnitId = cleanedNative.takeIf { isValidProductionUnitId(it) }
            )
        }

        internal fun isValidAppId(value: String): Boolean =
            APP_ID_PATTERN.matches(value) && value != UNCONFIGURED_RELEASE_APP_ID

        internal fun isValidProductionAppId(value: String): Boolean =
            isValidAppId(value) && !value.startsWith(TEST_PUBLISHER_PREFIX)

        internal fun isValidUnitId(value: String): Boolean =
            UNIT_ID_PATTERN.matches(value)

        internal fun isValidProductionUnitId(value: String): Boolean =
            isValidUnitId(value) && !value.startsWith(TEST_PUBLISHER_PREFIX)
    }
}
