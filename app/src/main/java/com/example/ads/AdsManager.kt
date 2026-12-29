package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class AdsUiState(
    val isAdsConfigured: Boolean = false,
    val isConsentFlowCompleted: Boolean = false,
    val canRequestAds: Boolean = false,
    val privacyOptionsRequired: Boolean = false,
    val isMobileAdsInitialized: Boolean = false,
    val isDebugAds: Boolean = false,
    val isGoldAdSuppressed: Boolean = false,
    val lastStatusNote: String? = null
)

/**
 * Coordinates Google User Messaging Platform (UMP) consent, Mobile Ads SDK initialization,
 * adaptive banner unit resolution, native ad loading, and frequency-capped interstitials.
 */
object AdsManager {
    private const val TAG = "AdsManager"
    internal const val INTERSTITIAL_MIN_INTERVAL_MS = 3 * 60 * 1000L // 3 minutes
    internal const val INTERSTITIAL_MIN_ACTIONS = 4

    private val scope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
    private val initStarted = AtomicBoolean(false)
    private val sdkInitialized = AtomicBoolean(false)

    @Volatile
    private var config: AdMobConfig = AdMobConfig.fromBuildConfig()

    private val _uiState = MutableStateFlow(
        AdsUiState(
            isAdsConfigured = config.hasUsableAppId,
            isDebugAds = config.isDebugBuild
        )
    )
    val uiState: StateFlow<AdsUiState> = _uiState.asStateFlow()

    @Volatile
    private var interstitialAd: InterstitialAd? = null
    @Volatile
    private var isInterstitialLoading: Boolean = false
    private var actionsSinceLastInterstitial: Int = 0
    private var lastInterstitialShownAtMs: Long = 0L

    fun initializeAndRequestConsent(activity: Activity) {
        config = AdMobConfig.fromBuildConfig()
        if (!config.hasUsableAppId) {
            _uiState.value = AdsUiState(
                isAdsConfigured = false,
                isConsentFlowCompleted = true,
                canRequestAds = false,
                privacyOptionsRequired = false,
                isMobileAdsInitialized = false,
                isDebugAds = config.isDebugBuild,
                lastStatusNote = "AdMob disabled: production App ID not configured."
            )
            return
        }

        val appContext = activity.applicationContext
        val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
        val initialCanRequest = runCatching { consentInfo.canRequestAds() }.getOrDefault(false)
        _uiState.value = _uiState.value.copy(
            isAdsConfigured = true,
            canRequestAds = initialCanRequest,
            privacyOptionsRequired = consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
            isDebugAds = config.isDebugBuild
        )

        if (initialCanRequest) {
            initializeMobileAdsOnce(appContext)
        }

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (activity.isFinishing || activity.isDestroyed) return@requestConsentInfoUpdate
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP consent form notice (${formError.errorCode}): ${formError.message}")
                    }
                    val canRequestNow = runCatching { consentInfo.canRequestAds() }.getOrDefault(false)
                    val privacyReq = consentInfo.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    _uiState.value = _uiState.value.copy(
                        isConsentFlowCompleted = true,
                        canRequestAds = canRequestNow,
                        privacyOptionsRequired = privacyReq,
                        lastStatusNote = formError?.message
                    )
                    if (canRequestNow) {
                        initializeMobileAdsOnce(appContext)
                    }
                }
            },
            { requestError ->
                Log.w(TAG, "UMP consent info update failed (${requestError.errorCode}): ${requestError.message}")
                val canRequestNow = runCatching { consentInfo.canRequestAds() }.getOrDefault(false)
                _uiState.value = _uiState.value.copy(
                    isConsentFlowCompleted = true,
                    canRequestAds = canRequestNow,
                    privacyOptionsRequired = consentInfo.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
                    lastStatusNote = requestError.message
                )
                if (canRequestNow) {
                    initializeMobileAdsOnce(appContext)
                }
            }
        )
    }

    fun showPrivacyOptionsForm(activity: Activity, onCompleted: (String?) -> Unit = {}) {
        val appContext = activity.applicationContext
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
            val canRequestNow = runCatching { consentInfo.canRequestAds() }.getOrDefault(false)
            val privacyReq = consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            _uiState.value = _uiState.value.copy(
                canRequestAds = canRequestNow,
                privacyOptionsRequired = privacyReq,
                lastStatusNote = formError?.message
            )
            if (canRequestNow) {
                initializeMobileAdsOnce(appContext)
            } else {
                interstitialAd = null
            }
            onCompleted(formError?.message)
        }
    }

    private fun initializeMobileAdsOnce(appContext: Context) {
        if (!initStarted.compareAndSet(false, true)) {
            if (sdkInitialized.get()) {
                preloadInterstitialIfPermitted(appContext)
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                MobileAds.initialize(appContext) {
                    sdkInitialized.set(true)
                    _uiState.value = _uiState.value.copy(isMobileAdsInitialized = true)
                    scope.launch(Dispatchers.Main.immediate) {
                        preloadInterstitialIfPermitted(appContext)
                    }
                }
            } catch (e: Exception) {
                initStarted.set(false)
                Log.w(TAG, "MobileAds initialization failed: ${e.javaClass.simpleName}")
            }
        }
    }

    /**
     * Suppresses app-controlled AdMob banner, native, and interstitial ads strictly for
     * server-verified Gold subscribers. Immediately clears any cached interstitial.
     * Third-party media ads (e.g., YouTube/radio streams) are unaffected.
     */
    fun setGoldAdSuppression(suppressed: Boolean) {
        if (suppressed) {
            interstitialAd = null
            isInterstitialLoading = false
        }
        val current = _uiState.value
        if (current.isGoldAdSuppressed != suppressed) {
            _uiState.value = current.copy(isGoldAdSuppressed = suppressed)
        }
    }

    private fun canServeAppAds(): Boolean =
        _uiState.value.canRequestAds && !_uiState.value.isGoldAdSuppressed

    fun resolveBannerUnitId(): String? =
        if (canServeAppAds()) config.bannerUnitId else null

    fun resolveNativeUnitId(): String? =
        if (canServeAppAds()) config.nativeUnitId else null

    fun resolveInterstitialUnitId(): String? =
        if (canServeAppAds()) config.interstitialUnitId else null

    fun preloadInterstitialIfPermitted(context: Context) {
        val unitId = resolveInterstitialUnitId() ?: return
        if (!canServeAppAds() || !sdkInitialized.get()) return
        if (interstitialAd != null || isInterstitialLoading) return

        isInterstitialLoading = true
        InterstitialAd.load(
            context.applicationContext,
            unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isInterstitialLoading = false
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isInterstitialLoading = false
                    interstitialAd = null
                    Log.d(TAG, "Interstitial failed to load (code=${error.code})")
                }
            }
        )
    }

    /**
     * Pure frequency-gate evaluation for unit testing and pre-flight checks.
     */
    internal fun shouldShowInterstitial(
        canRequestAds: Boolean,
        hasAdReady: Boolean,
        isRadioPlaying: Boolean,
        actionsSinceLast: Int,
        nowMs: Long,
        lastShownMs: Long,
        isGoldAdSuppressed: Boolean = false
    ): Boolean {
        if (!canRequestAds || isGoldAdSuppressed || !hasAdReady || isRadioPlaying) return false
        if (actionsSinceLast < INTERSTITIAL_MIN_ACTIONS) return false
        if (lastShownMs > 0L && (nowMs - lastShownMs) < INTERSTITIAL_MIN_INTERVAL_MS) return false
        return true
    }

    /**
     * Optionally presents an interstitial ad on non-critical transitions if consented,
     * frequency limits are met, user is not Gold ad-free, and live radio playback will not be interrupted.
     */
    fun recordActionAndMaybeShowInterstitial(
        activity: Activity,
        isRadioPlaying: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        actionsSinceLastInterstitial += 1
        val ad = interstitialAd
        val state = _uiState.value
        if (!shouldShowInterstitial(
                canRequestAds = state.canRequestAds,
                hasAdReady = ad != null,
                isRadioPlaying = isRadioPlaying,
                actionsSinceLast = actionsSinceLastInterstitial,
                nowMs = nowMs,
                lastShownMs = lastInterstitialShownAtMs,
                isGoldAdSuppressed = state.isGoldAdSuppressed
            )
        ) {
            if (canServeAppAds() && ad == null) {
                preloadInterstitialIfPermitted(activity)
            }
            return false
        }

        if (activity.isFinishing || activity.isDestroyed || ad == null) return false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                preloadInterstitialIfPermitted(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                Log.d(TAG, "Interstitial failed to show (code=${error.code})")
            }
        }
        actionsSinceLastInterstitial = 0
        lastInterstitialShownAtMs = nowMs
        interstitialAd = null
        ad.show(activity)
        return true
    }

    /**
     * Loads a single NativeAd when consent and configuration allow; returns cleanly via callbacks
     * with zero UI blocking when unavailable.
     */
    fun loadNativeAd(
        context: Context,
        onLoaded: (NativeAd) -> Unit,
        onFailed: (Int) -> Unit = {}
    ) {
        val unitId = resolveNativeUnitId()
        if (unitId == null || !canServeAppAds()) {
            onFailed(-1)
            return
        }
        val adLoader = AdLoader.Builder(context.applicationContext, unitId)
            .forNativeAd { nativeAd -> onLoaded(nativeAd) }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    onFailed(error.code)
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().build())
            .build()
        adLoader.loadAd(AdRequest.Builder().build())
    }

    /** Test-only helper to inspect or override state cleanly in unit tests. */
    internal fun resetForTest(customConfig: AdMobConfig? = null, state: AdsUiState? = null) {
        initStarted.set(false)
        sdkInitialized.set(false)
        interstitialAd = null
        isInterstitialLoading = false
        actionsSinceLastInterstitial = 0
        lastInterstitialShownAtMs = 0L
        config = customConfig ?: AdMobConfig.fromBuildConfig()
        _uiState.value = state ?: AdsUiState(
            isAdsConfigured = config.hasUsableAppId,
            isDebugAds = config.isDebugBuild
        )
    }
}
