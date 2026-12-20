package com.ekumbilab.conectar.billing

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Uma opção de compra: o plano base (mensal ou anual) com o preço local da Play Store. */
data class Offer(val basePlanId: String, val price: String, val offerToken: String, val details: ProductDetails)

/**
 * Assinatura Pro pela Google Play.
 * Na Play Console: produto de assinatura "conectar_pro" com dois planos base, "mensal" e "anual".
 */
class BillingManager(context: Context, private val planState: PlanState) : PurchasesUpdatedListener {

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    private val _offers = MutableStateFlow<List<Offer>>(emptyList())
    val offers: StateFlow<List<Offer>> = _offers.asStateFlow()

    private val _status = MutableStateFlow(Status.A_LIGAR)
    val status: StateFlow<Status> = _status.asStateFlow()

    enum class Status { A_LIGAR, PRONTO, INDISPONIVEL, COMPRA_PENDENTE, ERRO_COMPRA }

    fun connect() {
        if (client.isReady) {
            refresh()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _status.value = Status.PRONTO
                    refresh()
                } else {
                    _status.value = Status.INDISPONIVEL
                }
            }

            override fun onBillingServiceDisconnected() {
                _status.value = Status.A_LIGAR
            }
        })
    }

    /** Lê os preços e confirma se já existe uma assinatura ativa (também serve para "Restaurar"). */
    fun refresh() {
        if (!client.isReady) return connect()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _offers.value = details.productDetailsList.flatMap { pd ->
                    pd.subscriptionOfferDetails.orEmpty()
                        .filter { it.offerId == null } // só os planos base, sem ofertas promocionais
                        .map { o ->
                            Offer(
                                basePlanId = o.basePlanId,
                                price = o.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice.orEmpty(),
                                offerToken = o.offerToken,
                                details = pd,
                            )
                        }
                }.sortedBy { if (it.basePlanId == BASE_MENSAL) 0 else 1 }
            }
        }
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) handlePurchases(purchases)
        }
    }

    fun buy(activity: Activity, offer: Offer) {
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(offer.details)
                        .setOfferToken(offer.offerToken)
                        .build()
                )
            ).build()
        client.launchBillingFlow(activity, params)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> handlePurchases(purchases.orEmpty())
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _status.value = Status.ERRO_COMPRA
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        val pro = purchases.filter { PRODUCT_ID in it.products }
        val active = pro.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        if (pro.any { it.purchaseState == Purchase.PurchaseState.PENDING }) _status.value = Status.COMPRA_PENDENTE
        planState.setPurchased(active)
        // A Google devolve o dinheiro se a compra não for confirmada em 3 dias.
        pro.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged }.forEach { p ->
            client.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
            ) { }
        }
        // TODO(antes da produção): confirmar o token da compra no servidor (Play Developer API).
    }

    fun manageUrl(packageName: String): String =
        "https://play.google.com/store/account/subscriptions?sku=$PRODUCT_ID&package=$packageName"

    companion object {
        const val PRODUCT_ID = "conectar_pro"
        const val BASE_MENSAL = "mensal"
        const val BASE_ANUAL = "anual"
    }
}
