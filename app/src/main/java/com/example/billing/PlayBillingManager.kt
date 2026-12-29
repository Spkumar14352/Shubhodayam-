package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Production Google Play Billing Library (7.1.1) integration for Shubhodayam Gold.
 *
 * Security & policy invariants:
 * - No simulated checkout or client-only Gold unlock.
 * - Real purchase flow is enabled strictly when Play [ProductDetails] AND backend verification are available.
 * - Purchases are acknowledged ONLY AFTER server-side verification succeeds.
 * - Never logs raw purchase tokens or billing secrets.
 */
class PlayBillingManager(
    context: Context,
    private val entitlementManager: EntitlementManager = EntitlementManager
) : PurchasesUpdatedListener {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var productDetails: ProductDetails? = null
    private var isConnecting = false

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryGoldProductDetails()
            return
        }
        if (isConnecting) return
        if (!entitlementManager.isBackendConfigured()) {
            entitlementManager.updateAvailability(BillingAvailabilityState.UNAVAILABLE_BACKEND)
            return
        }
        isConnecting = true
        entitlementManager.updateAvailability(BillingAvailabilityState.CONNECTING)
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    isConnecting = false
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        queryGoldProductDetails()
                        reconcileExistingPurchases(isUserInitiatedRestore = false)
                    } else {
                        Log.w(TAG, "Play Billing unavailable (code=${result.responseCode})")
                        entitlementManager.updateAvailability(BillingAvailabilityState.UNAVAILABLE_PLAY_STORE)
                    }
                }

                override fun onBillingServiceDisconnected() {
                    isConnecting = false
                    Log.w(TAG, "Play Billing disconnected")
                }
            })
        } catch (_: Exception) {
            isConnecting = false
            entitlementManager.updateAvailability(BillingAvailabilityState.UNAVAILABLE_PLAY_STORE)
        }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    private fun queryGoldProductDetails() {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(BillingConstants.PRODUCT_ID_GOLD)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                entitlementManager.updateOffers(emptyList())
                entitlementManager.updateAvailability(BillingAvailabilityState.UNAVAILABLE_PLAY_STORE)
                return@queryProductDetailsAsync
            }
            val matched = detailsList.firstOrNull { it.productId == BillingConstants.PRODUCT_ID_GOLD }
            if (matched == null) {
                productDetails = null
                entitlementManager.updateOffers(emptyList())
                entitlementManager.updateAvailability(BillingAvailabilityState.PRODUCT_NOT_CONFIGURED)
                return@queryProductDetailsAsync
            }
            productDetails = matched
            val mappedOffers = mapOffers(matched)
            entitlementManager.updateOffers(mappedOffers)
            entitlementManager.updateAvailability(
                if (mappedOffers.isNotEmpty() && entitlementManager.isBackendConfigured()) {
                    BillingAvailabilityState.READY
                } else if (!entitlementManager.isBackendConfigured()) {
                    BillingAvailabilityState.UNAVAILABLE_BACKEND
                } else {
                    BillingAvailabilityState.PRODUCT_NOT_CONFIGURED
                }
            )
        }
    }

    fun launchPurchase(activity: Activity, offer: SubscriptionPlanOffer) {
        if (!entitlementManager.isBackendConfigured()) {
            entitlementManager.updateActionState(
                BillingActionState.Error(
                    code = "backend_unavailable",
                    messageEn = "Subscription verification is currently unavailable. Please try again later.",
                    messageTe = "సబ్‌స్క్రిప్షన్ ధృవీకరణ ప్రస్తుతం అందుబాటులో లేదు. దయచేసి తర్వాత మళ్లీ ప్రయత్నించండి."
                )
            )
            return
        }
        val details = productDetails
        if (!billingClient.isReady || details == null || offer.offerToken.isBlank()) {
            entitlementManager.updateActionState(
                BillingActionState.Error(
                    code = "product_unavailable",
                    messageEn = "Google Play plans are not available right now.",
                    messageTe = "Google Play ప్లాన్‌లు ప్రస్తుతం అందుబాటులో లేవు."
                )
            )
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        entitlementManager.updateActionState(BillingActionState.InProgress("launching_play_billing"))
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            entitlementManager.updateActionState(mapBillingFailure(result.responseCode))
        }
    }

    fun restorePurchases() {
        if (!entitlementManager.isBackendConfigured()) {
            entitlementManager.updateActionState(
                BillingActionState.Error(
                    code = "backend_unavailable",
                    messageEn = "Subscription verification service is unavailable. Please try again later.",
                    messageTe = "సబ్‌స్క్రిప్షన్ ధృవీకరణ సేవ అందుబాటులో లేదు. దయచేసి తర్వాత ప్రయత్నించండి."
                )
            )
            return
        }
        if (!billingClient.isReady) {
            startConnection()
            entitlementManager.updateActionState(
                BillingActionState.Error(
                    code = "play_store_unavailable",
                    messageEn = "Google Play Store is not connected right now.",
                    messageTe = "Google Play స్టోర్ ప్రస్తుతం కనెక్ట్ కాలేదు."
                )
            )
            return
        }
        entitlementManager.updateActionState(BillingActionState.InProgress("restoring"))
        reconcileExistingPurchases(isUserInitiatedRestore = true)
    }

    private fun reconcileExistingPurchases(isUserInitiatedRestore: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                if (isUserInitiatedRestore) {
                    entitlementManager.updateActionState(mapBillingFailure(result.responseCode))
                }
                return@queryPurchasesAsync
            }
            val matching = purchases.filter {
                it.products.contains(BillingConstants.PRODUCT_ID_GOLD)
            }
            if (matching.isEmpty()) {
                if (isUserInitiatedRestore) {
                    scope.launch {
                        entitlementManager.refreshFromServer()
                        entitlementManager.updateActionState(
                            BillingActionState.Restored(entitlementManager.entitlement.value, 0)
                        )
                    }
                }
                return@queryPurchasesAsync
            }
            scope.launch {
                var verifiedCount = 0
                matching.forEach { purchase ->
                    val ok = processPurchase(purchase, isRestore = isUserInitiatedRestore)
                    if (ok) verifiedCount += 1
                }
                if (isUserInitiatedRestore) {
                    entitlementManager.updateActionState(
                        BillingActionState.Restored(entitlementManager.entitlement.value, verifiedCount)
                    )
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val list = purchases.orEmpty().filter {
                    it.products.contains(BillingConstants.PRODUCT_ID_GOLD)
                }
                if (list.isEmpty()) {
                    entitlementManager.updateActionState(BillingActionState.Idle)
                    return
                }
                scope.launch {
                    list.forEach { processPurchase(it, isRestore = false) }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                entitlementManager.updateActionState(BillingActionState.Canceled)
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                reconcileExistingPurchases(isUserInitiatedRestore = true)
            }
            else -> {
                entitlementManager.updateActionState(mapBillingFailure(result.responseCode))
            }
        }
    }

    private suspend fun processPurchase(purchase: Purchase, isRestore: Boolean): Boolean {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                entitlementManager.markPendingPurchase()
                return false
            }
            Purchase.PurchaseState.PURCHASED -> {
                entitlementManager.updateActionState(BillingActionState.InProgress("verifying"))
                val verification = entitlementManager.verifyPurchaseWithServer(
                    productId = BillingConstants.PRODUCT_ID_GOLD,
                    purchaseToken = purchase.purchaseToken,
                    basePlanId = null,
                    isRestore = isRestore
                )
                return when (verification) {
                    is ServerBillingResult.Success -> {
                        if (!purchase.isAcknowledged && verification.shouldAcknowledge) {
                            acknowledgeVerifiedPurchase(purchase.purchaseToken)
                        }
                        if (!isRestore) {
                            entitlementManager.updateActionState(
                                BillingActionState.Verified(verification.snapshot)
                            )
                        }
                        FeatureAccessPolicy.isGoldUnlocked(verification.snapshot)
                    }
                    is ServerBillingResult.Failure -> {
                        entitlementManager.updateActionState(
                            BillingActionState.Error(
                                code = verification.errorCode,
                                messageEn = if (verification.isConflict) {
                                    "This subscription is linked to another account. Please sign in with the original account."
                                } else {
                                    "Unable to verify your purchase right now. Gold access stays paused until verification completes."
                                },
                                messageTe = if (verification.isConflict) {
                                    "ఈ సబ్‌స్క్రిప్షన్ మరొక ఖాతాకు లింక్ చేయబడింది. దయచేసి అసలు ఖాతాతో సైన్ ఇన్ చేయండి."
                                } else {
                                    "మీ కొనుగోలును ప్రస్తుతం ధృవీకరించలేకపోయాము. ధృవీకరణ పూర్తయ్యే వరకు గోల్డ్ యాక్సెస్ నిలిపివేయబడుతుంది."
                                }
                            )
                        )
                        false
                    }
                }
            }
            else -> {
                entitlementManager.updateActionState(BillingActionState.Idle)
                return false
            }
        }
    }

    private fun acknowledgeVerifiedPurchase(purchaseToken: String) {
        val ackParams = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        billingClient.acknowledgePurchase(ackParams) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "Purchase acknowledge retry needed (code=${result.responseCode})")
            }
        }
    }

    companion object {
        private const val TAG = "PlayBillingManager"

        private fun mapOffers(details: ProductDetails): List<SubscriptionPlanOffer> {
            val rawOffers = details.subscriptionOfferDetails.orEmpty()
            return rawOffers
                .filter { it.basePlanId == BillingConstants.BASE_PLAN_MONTHLY || it.basePlanId == BillingConstants.BASE_PLAN_YEARLY }
                .distinctBy { it.basePlanId }
                .mapNotNull { offer ->
                    val pricing = offer.pricingPhases.pricingPhaseList.lastOrNull() ?: return@mapNotNull null
                    SubscriptionPlanOffer(
                        productId = details.productId,
                        basePlanId = offer.basePlanId,
                        offerToken = offer.offerToken,
                        formattedPrice = pricing.formattedPrice,
                        billingPeriodIso = pricing.billingPeriod,
                        title = details.name,
                        isAvailable = true
                    )
                }
                .sortedBy { if (it.basePlanId == BillingConstants.BASE_PLAN_MONTHLY) 0 else 1 }
        }

        internal fun mapBillingFailure(responseCode: Int): BillingActionState.Error =
            when (responseCode) {
                BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
                BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> BillingActionState.Error(
                    code = "billing_unavailable",
                    messageEn = "Google Play Billing is unavailable on this device right now.",
                    messageTe = "ఈ పరికరంలో Google Play బిల్లింగ్ ప్రస్తుతం అందుబాటులో లేదు."
                )
                BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> BillingActionState.Error(
                    code = "item_unavailable",
                    messageEn = "This subscription plan is not currently available on Google Play.",
                    messageTe = "ఈ సబ్‌స్క్రిప్షన్ ప్లాన్ ప్రస్తుతం Google Playలో అందుబాటులో లేదు."
                )
                BillingClient.BillingResponseCode.NETWORK_ERROR -> BillingActionState.Error(
                    code = "network_error",
                    messageEn = "Network error while connecting to Google Play. Please try again.",
                    messageTe = "Google Playకు కనెక్ట్ అయ్యేటప్పుడు నెట్‌వర్క్ లోపం. దయచేసి మళ్లీ ప్రయత్నించండి."
                )
                else -> BillingActionState.Error(
                    code = "billing_error_$responseCode",
                    messageEn = "Unable to complete the Play Store request (code $responseCode).",
                    messageTe = "Play స్టోర్ అభ్యర్థనను పూర్తి చేయలేకపోయాము (కోడ్ $responseCode)."
                )
            }
    }
}
