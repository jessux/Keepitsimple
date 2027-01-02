package com.keepitsimple

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Version Google Play : achat unique « complet » (Google Tasks, tâches récurrentes, widget). */
object Pro {
    private const val PRODUCT = "complet"
    private const val PRIVACY = "https://keepitsimple-psi.vercel.app/privacy.html"

    private val main = Handler(Looper.getMainLooper())
    private var billing: BillingClient? = null
    private var product: ProductDetails? = null
    private var onChange: () -> Unit = {}

    private fun prefs(c: Context) = c.getSharedPreferences("play", Context.MODE_PRIVATE)
    fun unlocked(c: Context) = prefs(c).getBoolean(PRODUCT, false)

    private fun unlock(c: Context, v: Boolean) {
        if (unlocked(c) == v) return
        prefs(c).edit().putBoolean(PRODUCT, v).apply()
        main.post { onChange() }
    }

    /** À chaque affichage de l'écran principal : connexion à Google Play, puis relecture des achats. */
    fun start(c: Context, onChange: () -> Unit) {
        this.onChange = onChange
        val app = c.applicationContext
        billing?.let { if (it.isReady) refresh(app); return }
        val client = BillingClient.newBuilder(app).enableAutoServiceReconnection()
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .setListener { r, list ->
                if (r.responseCode == BillingResponseCode.OK && list != null) grant(app, list)
                else if (r.responseCode == BillingResponseCode.ITEM_ALREADY_OWNED) refresh(app)
            }.build()
        billing = client
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) { if (r.responseCode == BillingResponseCode.OK) refresh(app) }
            override fun onBillingServiceDisconnected() {} // reconnexion automatique
        })
    }

    /** L'achat suit le compte Google : retrouvé après réinstallation, retiré après remboursement. */
    private fun refresh(c: Context) {
        val client = billing ?: return
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()) { r, list ->
            if (r.responseCode == BillingResponseCode.OK && !grant(c, list)) unlock(c, false)
        }
        if (product == null) loadProduct {}
    }

    /** Un seul produit en vente. Google rembourse un achat non confirmé sous 3 jours. */
    private fun grant(c: Context, list: List<Purchase>): Boolean {
        val paid = list.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        paid.filterNot { it.isAcknowledged }.forEach {
            billing?.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(it.purchaseToken).build()) {}
        }
        if (paid.isNotEmpty()) unlock(c, true)
        return paid.isNotEmpty()
    }

    private fun loadProduct(then: () -> Unit) {
        val wanted = QueryProductDetailsParams.Product.newBuilder().setProductId(PRODUCT).setProductType(ProductType.INAPP).build()
        billing?.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(wanted)).build()) { _, found ->
            main.post { product = found.productDetailsList.firstOrNull() ?: product; then() }
        }
    }

    /** Présente la version complète ; [intro] rappelle ce qui vient d'être demandé. */
    fun offer(a: Activity, intro: String? = null, onClose: () -> Unit = {}) {
        val owned = unlocked(a)
        val features = "• Synchronisation avec Google Tasks, dans les deux sens\n• Tâches récurrentes (« tous les lundis à 20h »)\n• Widget micro sur l'écran d'accueil"
        val price = product?.oneTimePurchaseOfferDetails?.formattedPrice
        MaterialAlertDialogBuilder(a)
            .setTitle(if (owned) "Version complète débloquée" else "KIS, version complète")
            .setMessage(listOfNotNull(intro, features, if (owned) null else "Un seul paiement, sans abonnement ni pub.").joinToString("\n\n"))
            .setNeutralButton("Confidentialité") { _, _ ->
                runCatching { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))) }
            }
            .setNegativeButton("Fermer", null)
            .apply { if (!owned) setPositiveButton("Débloquer" + (price?.let { " · $it" } ?: "")) { _, _ -> buy(a) } }
            .setOnDismissListener { onClose() }
            .show()
    }

    private fun buy(a: Activity) {
        val p = product ?: return loadProduct {
            if (product != null) buy(a) else Toast.makeText(a, "Google Play indisponible, réessayez plus tard", Toast.LENGTH_LONG).show()
        }
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(p).build()
        billing?.launchBillingFlow(a, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item)).build())
    }
}
