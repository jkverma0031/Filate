package com.chiezy.filemanager.data.billing

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.widget.Toast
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
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.SubscriptionPlan
import com.chiezy.filemanager.tools.model.AppTool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages real Google Play Billing subscriptions, one-time theme purchases, and one-time tool purchases,
 * with a graceful debug-only fallback when Play Console products are not yet published.
 */
object BillingManager : PurchasesUpdatedListener {

    private const val MAX_PRODUCT_QUERY_BATCH = 20
    private const val LIFETIME_PRODUCT_ID = "unlock_all_lifetime"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val SUB_PRODUCT_IDS = mapOf(
        SubscriptionPlan.WEEKLY to "pro_weekly",
        SubscriptionPlan.MONTHLY to "pro_monthly",
        SubscriptionPlan.YEARLY to "pro_yearly"
    )

    val THEME_PRODUCT_IDS: Map<DesignerTheme, String> = DesignerTheme.entries
        .filter { !it.isFree }
        .associateWith { theme -> "theme_${theme.id.lowercase(Locale.ROOT)}" }

    val TOOL_PRODUCT_IDS: Map<AppTool, String> = AppTool.entries
        .filter { !it.isFreeByDefault }
        .associateWith { tool -> tool.playProductId ?: "tool_${tool.id.lowercase(Locale.ROOT)}" }

    private var billingClient: BillingClient? = null
    private var appContext: Context? = null

    private val _subProducts = MutableStateFlow<Map<SubscriptionPlan, ProductDetails>>(emptyMap())
    val subProducts: StateFlow<Map<SubscriptionPlan, ProductDetails>> = _subProducts.asStateFlow()

    private val _themeProducts = MutableStateFlow<Map<DesignerTheme, ProductDetails>>(emptyMap())
    val themeProducts: StateFlow<Map<DesignerTheme, ProductDetails>> = _themeProducts.asStateFlow()

    private val _toolProducts = MutableStateFlow<Map<AppTool, ProductDetails>>(emptyMap())
    val toolProducts: StateFlow<Map<AppTool, ProductDetails>> = _toolProducts.asStateFlow()

    private val _lifetimeProduct = MutableStateFlow<ProductDetails?>(null)
    val lifetimeProduct: StateFlow<ProductDetails?> = _lifetimeProduct.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun chunkProductIds(productIds: List<String>, maxBatchSize: Int = MAX_PRODUCT_QUERY_BATCH): List<List<String>> {
        require(maxBatchSize > 0) { "maxBatchSize must be positive" }
        if (productIds.isEmpty()) return emptyList()
        return productIds.chunked(maxBatchSize)
    }

    fun initialize(context: Context) {
        if (billingClient != null) return
        val ctx = context.applicationContext
        appContext = ctx

        val client = BillingClient.newBuilder(ctx)
            .setListener(this)
            .enableAutoServiceReconnection()
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build()
            )
            .build()

        billingClient = client
        connectAndQuery(client)
    }

    private fun connectAndQuery(client: BillingClient) {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _isConnected.value = true
                    queryAllProducts(client)
                    queryAndSyncPurchases(client)
                } else {
                    _isConnected.value = false
                }
            }

            override fun onBillingServiceDisconnected() {
                _isConnected.value = false
            }
        })
    }

    private fun queryAllProducts(client: BillingClient) {
        // Query Subscription products
        val subList = SUB_PRODUCT_IDS.values.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val subParams = QueryProductDetailsParams.newBuilder().setProductList(subList).build()
        client.queryProductDetailsAsync(subParams) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val map = mutableMapOf<SubscriptionPlan, ProductDetails>()
                detailsResult.productDetailsList.forEach { pd ->
                    SUB_PRODUCT_IDS.entries.firstOrNull { it.value == pd.productId }?.key?.let { plan ->
                        map[plan] = pd
                    }
                }
                _subProducts.value = map
            }
        }

        // Query Theme, Tool, and Lifetime INAPP products in <= 20-item Play Billing batches
        queryInAppProductsChunked(client, THEME_PRODUCT_IDS, _themeProducts)
        queryInAppProductsChunked(client, TOOL_PRODUCT_IDS, _toolProducts)
        val lifetimeParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(LIFETIME_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            )
            .build()
        client.queryProductDetailsAsync(lifetimeParams) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _lifetimeProduct.value = detailsResult.productDetailsList.firstOrNull {
                    it.productId == LIFETIME_PRODUCT_ID
                }
            }
        }
    }

    private fun <K> queryInAppProductsChunked(
        client: BillingClient,
        idMap: Map<K, String>,
        targetFlow: MutableStateFlow<Map<K, ProductDetails>>
    ) {
        if (idMap.isEmpty()) return
        val reverseMap = idMap.entries.associate { (key, pid) -> pid to key }
        chunkProductIds(idMap.values.distinct(), MAX_PRODUCT_QUERY_BATCH).forEach { chunkIds ->
            val products = chunkIds.map { id ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(id)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
            val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
            client.queryProductDetailsAsync(params) { result, detailsResult ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val chunkMap = buildMap<K, ProductDetails> {
                        detailsResult.productDetailsList.forEach { pd ->
                            reverseMap[pd.productId]?.let { key -> put(key, pd) }
                        }
                    }
                    if (chunkMap.isNotEmpty()) {
                        targetFlow.update { current -> current + chunkMap }
                    }
                }
            }
        }
    }

    fun queryAndSyncPurchases(client: BillingClient? = billingClient, onComplete: (() -> Unit)? = null) {
        val bc = client ?: run {
            onComplete?.invoke()
            return
        }
        val ctx = appContext ?: run {
            onComplete?.invoke()
            return
        }
        val prefs = ThemePreferences.getInstance(ctx)
        val remaining = AtomicInteger(2)
        val finishStep = {
            if (remaining.decrementAndGet() == 0) {
                onComplete?.invoke()
            }
        }

        // Check active subscriptions
        bc.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                scope.launch {
                    try {
                        val activeSub = purchases.firstOrNull { isVerifiedPurchase(ctx, it) }
                        if (activeSub != null) {
                            acknowledgeIfNeeded(bc, activeSub)
                            val plan = activeSub.products.firstNotNullOfOrNull { pid ->
                                SUB_PRODUCT_IDS.entries.firstOrNull { it.value == pid }?.key
                            } ?: SubscriptionPlan.MONTHLY
                            prefs.syncSubscriptionFromPlay(plan)
                        } else {
                            prefs.syncSubscriptionFromPlay(null)
                        }
                    } finally {
                        finishStep()
                    }
                }
            } else {
                finishStep()
            }
        }

        // Check purchased themes & individual tools
        bc.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                scope.launch {
                    try {
                        purchases.filter { isVerifiedPurchase(ctx, it) }.forEach { purchase ->
                            acknowledgeIfNeeded(bc, purchase)
                            purchase.products.forEach { pid ->
                                if (pid == LIFETIME_PRODUCT_ID) {
                                    prefs.unlockLifetime()
                                }
                                THEME_PRODUCT_IDS.entries.firstOrNull { it.value == pid }?.key?.let { theme ->
                                    prefs.purchaseTheme(theme)
                                }
                                TOOL_PRODUCT_IDS.entries.firstOrNull { it.value == pid }?.key?.let { tool ->
                                    prefs.purchaseTool(tool.id)
                                }
                            }
                        }
                    } finally {
                        finishStep()
                    }
                }
            } else {
                finishStep()
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        val ctx = appContext ?: return
        val bc = billingClient ?: return
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            scope.launch {
                val prefs = ThemePreferences.getInstance(ctx)
                purchases.filter { isVerifiedPurchase(ctx, it) }.forEach { purchase ->
                    acknowledgeIfNeeded(bc, purchase)
                    purchase.products.forEach { pid ->
                        if (pid == LIFETIME_PRODUCT_ID) {
                            prefs.unlockLifetime()
                        }
                        SUB_PRODUCT_IDS.entries.firstOrNull { it.value == pid }?.key?.let { plan ->
                            prefs.syncSubscriptionFromPlay(plan)
                        }
                        THEME_PRODUCT_IDS.entries.firstOrNull { it.value == pid }?.key?.let { theme ->
                            prefs.purchaseTheme(theme)
                        }
                        TOOL_PRODUCT_IDS.entries.firstOrNull { it.value == pid }?.key?.let { tool ->
                            prefs.purchaseTool(tool.id)
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(ctx, "Purchase successful!", Toast.LENGTH_SHORT).show()
                }
            }
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            queryAndSyncPurchases(bc)
        }
    }

    private fun isVerifiedPurchase(context: Context, purchase: Purchase): Boolean {
        return purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
            purchase.purchaseToken.isNotBlank() &&
            purchase.signature.isNotBlank() &&
            purchase.packageName == context.packageName
    }

    private fun acknowledgeIfNeeded(client: BillingClient, purchase: Purchase) {
        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.acknowledgePurchase(params) { }
        }
    }

    fun launchSubscriptionPurchase(activity: Activity, plan: SubscriptionPlan) {
        val bc = billingClient
        val pd = _subProducts.value[plan]

        if (bc != null && _isConnected.value && pd != null) {
            val offerToken = pd.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken != null) {
                val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(pd)
                    .setOfferToken(offerToken)
                    .build()
                val flowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productDetailsParams))
                    .build()
                val res = bc.launchBillingFlow(activity, flowParams)
                if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                    return
                }
            }
        }

        val isDebuggable = (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            scope.launch {
                ThemePreferences.getInstance(activity).activateSubscription(plan, withTrial = true)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        activity,
                        "Filate Pro Activated (${plan.title} Plan) (Debug)!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            Toast.makeText(activity, "Google Play Billing unavailable. Please try again.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchLifetimePurchase(activity: Activity) {
        val bc = billingClient
        val pd = _lifetimeProduct.value

        if (bc != null && _isConnected.value && pd != null) {
            val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(pd)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productDetailsParams))
                .build()
            bc.launchBillingFlow(activity, flowParams)
            return
        }

        val isDebuggable = (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            scope.launch {
                ThemePreferences.getInstance(activity).unlockLifetime()
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        activity,
                        "Filate Lifetime Unlocked (Debug)!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            Toast.makeText(activity, "Google Play Billing unavailable. Please try again.", Toast.LENGTH_SHORT).show()
        }
    }

    fun getFormattedToolPrice(tool: AppTool): String {
        val pd = _toolProducts.value[tool]
        return pd?.oneTimePurchaseOfferDetails?.formattedPrice ?: "₹${tool.priceInr}"
    }

    fun launchThemePurchase(activity: Activity, theme: DesignerTheme) {
        val bc = billingClient
        val pd = _themeProducts.value[theme]

        if (bc != null && _isConnected.value && pd != null) {
            val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(pd)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productDetailsParams))
                .build()
            bc.launchBillingFlow(activity, flowParams)
            return
        }

        val isDebuggable = (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            scope.launch {
                ThemePreferences.getInstance(activity).purchaseTheme(theme)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        activity,
                        "Play Console ID '${THEME_PRODUCT_IDS[theme]}' not published yet — unlocked ${theme.displayName} (Debug)!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            Toast.makeText(activity, "Google Play Billing unavailable. Please try again.", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchToolPurchase(activity: Activity, tool: AppTool) {
        if (tool.isFreeByDefault) return
        val bc = billingClient
        val pd = _toolProducts.value[tool]

        if (bc != null && _isConnected.value && pd != null) {
            val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(pd)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productDetailsParams))
                .build()
            bc.launchBillingFlow(activity, flowParams)
            return
        }

        val isDebuggable = (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            scope.launch {
                ThemePreferences.getInstance(activity).purchaseTool(tool.id)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        activity,
                        "Play Console ID '${TOOL_PRODUCT_IDS[tool]}' not published yet — unlocked ${tool.displayName} (Debug)!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            Toast.makeText(activity, "Google Play Billing unavailable. Please try again.", Toast.LENGTH_SHORT).show()
        }
    }

    fun restorePurchases(context: Context) {
        val bc = billingClient
        if (bc != null && _isConnected.value) {
            queryAndSyncPurchases(bc) {
                scope.launch(Dispatchers.Main) {
                    Toast.makeText(context, "Purchases synced with Google Play", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(context, "Connecting to Google Play...", Toast.LENGTH_SHORT).show()
            initialize(context)
        }
    }
}
