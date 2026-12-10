package com.pulsedeck.app.pro

import android.app.Activity
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.pulsedeck.app.BuildConfig
import com.pulsedeck.app.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.proStore by preferencesDataStore(name = "pro")

/**
 * The one-time "PulseDeck Pro" unlock through Google Play Billing. The owned state is cached locally so
 * Pro works offline and on launch before Play answers; Play stays the source of truth on every connect.
 *
 * Play Console setup: create an in-app product with id [PRODUCT_ID].
 */
@Singleton
class ProManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val cachedKey = booleanPreferencesKey("owned")
    private val debugKey = booleanPreferencesKey("debug_unlock")

    private val owned = MutableStateFlow(false)
    private val debugUnlock = MutableStateFlow(false)

    /** True when Pro is bought (or unlocked for testing in a debug build). */
    val isPro: StateFlow<Boolean> = combine(owned, debugUnlock) { o, d -> o || (BuildConfig.DEBUG && d) }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _product = MutableStateFlow<ProductDetails?>(null)
    /** Localized price from Play, or null until Play answers (or when Play isn't available). */
    val price: StateFlow<String?> = _product.map { it?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val debugUnlocked: StateFlow<Boolean> = debugUnlock.asStateFlow()

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener { result, purchases -> onPurchases(result, purchases) }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch {
            context.proStore.data.collect { prefs ->
                if (prefs[cachedKey] == true) owned.value = true
                debugUnlock.value = prefs[debugKey] ?: false
            }
        }
        connect()
    }

    fun connect() {
        if (client.isReady) {
            refresh()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }

            override fun onBillingServiceDisconnected() = Unit // auto-reconnection is on
        })
    }

    private fun refresh() {
        val productParams = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(PRODUCT_ID)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build(),
            ),
        ).build()
        client.queryProductDetailsAsync(productParams) { _, result ->
            _product.value = result.productDetailsList.firstOrNull()
        }
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val has = purchases.any { PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
                setOwned(has)
                purchases.forEach(::acknowledgeIfNeeded)
            }
        }
    }

    fun buy(activity: Activity) {
        val details = _product.value
        if (details == null) {
            _message.value = "Pro isn't available right now. Check that you're signed in to Google Play and try again."
            connect()
            return
        }
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()),
        ).build()
        client.launchBillingFlow(activity, params)
    }

    fun restore() {
        _message.value = "Checking Google Play…"
        connect()
        scope.launch {
            kotlinx.coroutines.delay(2_000)
            _message.value = if (owned.value) "Pro restored. Thanks for your support." else "No Pro purchase found on this Google account."
        }
    }

    fun setDebugUnlock(on: Boolean) {
        if (!BuildConfig.DEBUG) return
        scope.launch { context.proStore.edit { it[debugKey] = on } }
    }

    private fun onPurchases(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach { p ->
                when (p.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> if (PRODUCT_ID in p.products) {
                        setOwned(true)
                        acknowledgeIfNeeded(p)
                        _message.value = "Pro unlocked. Thanks for supporting PulseDeck."
                    }
                    Purchase.PurchaseState.PENDING -> _message.value = "Payment pending. Pro unlocks as soon as it goes through."
                    else -> Unit
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                setOwned(true)
                _message.value = "You already own Pro. It's unlocked."
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _message.value = "The purchase didn't go through. Please try again."
        }
    }

    // Play refunds purchases that aren't acknowledged within 3 days.
    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED || purchase.isAcknowledged) return
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) { }
    }

    private fun setOwned(value: Boolean) {
        owned.value = value
        scope.launch { context.proStore.edit { it[cachedKey] = value } }
    }

    companion object {
        const val PRODUCT_ID = "pulsedeck_pro"
    }
}
