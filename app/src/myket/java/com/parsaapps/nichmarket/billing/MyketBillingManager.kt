package com.parsaapps.nichmarket.billing

import android.app.Activity
import android.content.Context
import com.parsaapps.nichmarket.BuildConfig
import com.parsaapps.nichmarket.data.QuestionRepository
import com.parsaapps.nichmarket.data.UserStore
import ir.myket.billingclient.IabHelper
import ir.myket.billingclient.util.IabResult
import ir.myket.billingclient.util.Purchase

/** Uses the official Myket IabHelper (ir.myket:billing:2.2); no Bazaar SDK. */
internal class MyketBillingManager(
    private val appContext: Context,
    private val repository: QuestionRepository,
    userStore: UserStore
) : SerializedStoreBillingManager(
    repository, userStore, "مایکت",
    BuildConfig.IAB_PUBLIC_KEY.isNotBlank() && !BuildConfig.IAB_PUBLIC_KEY.startsWith("REPLACE")
) {
    private var helper: IabHelper? = null

    override fun connect(onReady: (Boolean) -> Unit, onDisconnected: () -> Unit) {
        // The SDK can report setup success even if the market is not installed.
        // Do not mistake that special case for a usable billing connection.
        if (runCatching { appContext.packageManager.getApplicationInfo("ir.mservices.market", 0) }.isFailure) {
            onReady(false)
            return
        }
        val h = IabHelper(appContext, BuildConfig.IAB_PUBLIC_KEY)
        helper = h
        h.startSetup { result: IabResult ->
            if (helper === h) onReady(result.isSuccess)
        }
    }

    override fun disconnect() {
        val old = helper
        helper = null
        runCatching { old?.dispose() }
    }

    private fun validPurchase(purchase: Purchase, sku: String): Boolean =
        purchase.sku == sku &&
            purchase.packageName == appContext.packageName &&
            purchase.purchaseState == 0 &&
            sku in repository.allSkus

    override fun queryOwned(onDone: (Set<String>?) -> Unit) {
        val h = helper ?: return onDone(null)
        // Only ownership is needed. Skip price/detail requests, which can fail
        // independently of an otherwise valid owned non-consumable receipt.
        h.queryInventoryAsync(false, repository.allSkus) { result, inventory ->
            if (helper === h) {
                val owned = if (result.isSuccess && inventory != null) {
                    repository.allSkus.filter { sku ->
                        inventory.getPurchase(sku)?.let { validPurchase(it, sku) } == true
                    }.toSet()
                } else null
                onDone(owned)
            }
        }
    }

    override fun launchCheckout(activity: Activity, sku: String, payload: String,
                                onDone: (CheckoutResult) -> Unit) {
        val h = helper ?: return onDone(CheckoutResult.Rejected("اتصال به مایکت آماده نیست."))
        h.launchPurchaseFlow(activity, sku, { result: IabResult, purchase: Purchase? ->
            if (helper === h) {
                val outcome = when {
                    result.response == IabHelper.BILLING_RESPONSE_RESULT_USER_CANCELED ||
                        result.response == IabHelper.IABHELPER_USER_CANCELLED -> CheckoutResult.Cancelled
                    result.response == IabHelper.BILLING_RESPONSE_RESULT_ITEM_ALREADY_OWNED ->
                        CheckoutResult.AlreadyOwned
                    !result.isSuccess || purchase == null ->
                        CheckoutResult.Rejected("خرید از مایکت انجام نشد (${result.response}). دوباره تلاش کنید.")
                    !validPurchase(purchase, sku) || purchase.developerPayload != payload ->
                        CheckoutResult.Rejected("خطا در تأیید صحت خرید.")
                    else -> CheckoutResult.Confirmed
                }
                onDone(outcome)
            }
        }, payload)
    }
}

fun createStoreBillingManager(context: Context, repository: QuestionRepository, userStore: UserStore): StoreBillingManager =
    MyketBillingManager(context, repository, userStore)
