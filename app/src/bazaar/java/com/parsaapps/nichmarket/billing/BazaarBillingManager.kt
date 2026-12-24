package com.parsaapps.nichmarket.billing

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultRegistryOwner
import com.parsaapps.nichmarket.BuildConfig
import com.parsaapps.nichmarket.data.QuestionRepository
import com.parsaapps.nichmarket.data.UserStore
import ir.cafebazaar.poolakey.Connection
import ir.cafebazaar.poolakey.Payment
import ir.cafebazaar.poolakey.config.PaymentConfiguration
import ir.cafebazaar.poolakey.config.SecurityCheck
import ir.cafebazaar.poolakey.entity.PurchaseState as BazaarPurchaseState
import ir.cafebazaar.poolakey.request.PurchaseRequest

/** Official Poolakey; the same operation queue prevents early or duplicate checkouts. */
internal class BazaarBillingManager(
    private val context: Context,
    private val repository: QuestionRepository,
    userStore: UserStore
) : SerializedStoreBillingManager(
    repository, userStore, "کافه‌بازار", BuildConfig.IAB_PUBLIC_KEY.isNotBlank()
) {
    private var payment: Payment? = null
    private var connection: Connection? = null

    override fun connect(onReady: (Boolean) -> Unit, onDisconnected: () -> Unit) {
        val client = Payment(context, PaymentConfiguration(SecurityCheck.Enable(BuildConfig.IAB_PUBLIC_KEY)))
        payment = client
        val newConnection = client.connect {
            connectionSucceed { if (payment === client) onReady(true) }
            connectionFailed { if (payment === client) onReady(false) }
            disconnected { if (payment === client) onDisconnected() }
        }
        if (payment === client) connection = newConnection
        else runCatching { newConnection.disconnect() }
    }

    override fun disconnect() {
        val old = connection
        payment = null
        connection = null
        runCatching { old?.disconnect() }
    }

    override fun queryOwned(onDone: (Set<String>?) -> Unit) {
        val client = payment ?: return onDone(null)
        client.getPurchasedProducts {
            querySucceed { purchases ->
                if (payment === client) onDone(purchases.filter {
                    it.packageName == context.packageName &&
                        it.purchaseState == BazaarPurchaseState.PURCHASED &&
                        it.productId in repository.allSkus
                }.map { it.productId }.toSet())
            }
            queryFailed { if (payment === client) onDone(null) }
        }
    }

    override fun launchCheckout(activity: Activity, sku: String, payload: String,
                                onDone: (CheckoutResult) -> Unit) {
        val client = payment ?: return onDone(CheckoutResult.Rejected("اتصال به کافه‌بازار آماده نیست."))
        val registry = (activity as? ActivityResultRegistryOwner)?.activityResultRegistry
            ?: return onDone(CheckoutResult.Rejected("صفحه خرید کافه‌بازار در دسترس نیست."))
        client.purchaseProduct(registry, PurchaseRequest(productId = sku, payload = payload)) {
            purchaseSucceed { purchase ->
                if (payment === client) {
                    onDone(if (purchase.productId == sku && purchase.payload == payload &&
                        purchase.packageName == context.packageName &&
                        purchase.purchaseState == BazaarPurchaseState.PURCHASED) CheckoutResult.Confirmed
                    else CheckoutResult.Rejected("خطا در تأیید صحت خرید."))
                }
            }
            purchaseCanceled { if (payment === client) onDone(CheckoutResult.Cancelled) }
            purchaseFailed { if (payment === client) onDone(CheckoutResult.Rejected("خرید از کافه‌بازار ناموفق بود؛ خریدها را بازیابی یا دوباره تلاش کنید.")) }
            failedToBeginFlow { if (payment === client) onDone(CheckoutResult.Rejected("باز کردن صفحه خرید کافه‌بازار ناموفق بود.")) }
        }
    }
}

fun createStoreBillingManager(context: Context, repository: QuestionRepository, userStore: UserStore): StoreBillingManager =
    BazaarBillingManager(context, repository, userStore)
