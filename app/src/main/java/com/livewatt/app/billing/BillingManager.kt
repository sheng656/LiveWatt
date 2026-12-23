package com.livewatt.app.billing

import android.app.Activity
import android.content.Context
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
import com.livewatt.app.data.prefs.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages the one-time non-consumable lifetime Pro entitlement via Google Play Billing v7.
 */
class BillingManager(
    context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val scope: CoroutineScope
) : PurchasesUpdatedListener {

    private var productDetails: ProductDetails? = null
    private var reconnectAttempt = 0

    private val _formattedPrice = MutableStateFlow<String?>(null)
    val formattedPrice: StateFlow<String?> = _formattedPrice.asStateFlow()

    private val _statusMessage = MutableStateFlow<BillingStatus>(BillingStatus.Idle)
    val statusMessage: StateFlow<BillingStatus> = _statusMessage.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryExistingPurchases()
            return
        }

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    reconnectAttempt = 0
                    queryProductDetails()
                    queryExistingPurchases()
                }
            }

            override fun onBillingServiceDisconnected() {
                if (reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                    val delayMs = (1000L shl reconnectAttempt).coerceAtMost(30_000L)
                    reconnectAttempt++
                    scope.launch {
                        delay(delayMs)
                        startConnection()
                    }
                }
            }
        })
    }

    private fun queryProductDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_PRO_LIFETIME)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = detailsList.firstOrNull { it.productId == PRODUCT_ID_PRO_LIFETIME }
                productDetails = details
                _formattedPrice.value = details?.oneTimePurchaseOfferDetails?.formattedPrice
            }
        }
    }

    fun queryExistingPurchases(showRestoreFeedback: Boolean = false) {
        if (!billingClient.isReady) {
            if (showRestoreFeedback) {
                _statusMessage.value = BillingStatus.StoreUnavailable
            }
            startConnection()
            return
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val proPurchase = purchases.firstOrNull { purchase ->
                    purchase.products.contains(PRODUCT_ID_PRO_LIFETIME) &&
                        purchase.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                if (proPurchase != null) {
                    handlePurchased(proPurchase)
                    if (showRestoreFeedback) {
                        _statusMessage.value = BillingStatus.Restored
                    }
                } else if (showRestoreFeedback) {
                    _statusMessage.value = BillingStatus.NothingToRestore
                }
            } else if (showRestoreFeedback) {
                _statusMessage.value = BillingStatus.StoreUnavailable
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity) {
        val details = productDetails
        if (!billingClient.isReady || details == null) {
            _statusMessage.value = BillingStatus.StoreUnavailable
            startConnection()
            return
        }

        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            )
            .build()

        billingClient.launchBillingFlow(activity, params)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                        purchase.products.contains(PRODUCT_ID_PRO_LIFETIME)
                    ) {
                        handlePurchased(purchase)
                    } else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                        _statusMessage.value = BillingStatus.Pending
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _statusMessage.value = BillingStatus.Idle
            }
            else -> {
                _statusMessage.value = BillingStatus.StoreUnavailable
            }
        }
    }

    private fun handlePurchased(purchase: Purchase) {
        scope.launch {
            preferencesRepository.setProUnlocked(true)
        }
        _statusMessage.value = BillingStatus.Purchased

        // Play automatically refunds unacknowledged purchases after 3 days
        if (!purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(ackParams) { /* Retry automatically via queryExistingPurchases */ }
        }
    }

    fun clearStatus() {
        _statusMessage.value = BillingStatus.Idle
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    sealed class BillingStatus {
        data object Idle : BillingStatus()
        data object Pending : BillingStatus()
        data object Purchased : BillingStatus()
        data object Restored : BillingStatus()
        data object NothingToRestore : BillingStatus()
        data object StoreUnavailable : BillingStatus()
    }

    companion object {
        const val PRODUCT_ID_PRO_LIFETIME = "livewatt_pro_lifetime"
        private const val MAX_RECONNECT_ATTEMPTS = 5
    }
}
