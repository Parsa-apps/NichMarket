package com.parsaapps.nichmarket.billing

import android.app.Activity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.parsaapps.nichmarket.data.QuestionRepository
import com.parsaapps.nichmarket.data.UserStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.UUID

/**
 * All SDK operations are serialized on Main. Myket's IabHelper prohibits an
 * inventory query while checkout is active; early taps and foreground returns
 * must wait, not fail a valid purchase or start another checkout.
 */
internal abstract class SerializedStoreBillingManager(
    private val repository: QuestionRepository,
    private val userStore: UserStore,
    private val storeName: String,
    private val publicKeyConfigured: Boolean
) : StoreBillingManager {
    protected sealed interface CheckoutResult {
        data object Confirmed : CheckoutResult
        data object Cancelled : CheckoutResult
        data object AlreadyOwned : CheckoutResult
        data class Rejected(val message: String) : CheckoutResult
    }

    protected abstract fun connect(onReady: (Boolean) -> Unit, onDisconnected: () -> Unit)
    protected abstract fun disconnect()
    /** Callback receives only verified, completed purchases for the app. */
    protected abstract fun queryOwned(onDone: (Set<String>?) -> Unit)
    protected abstract fun launchCheckout(activity: Activity, sku: String, payload: String,
                                          onDone: (CheckoutResult) -> Unit)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val gate = BillingWorkGate()
    private val _ready = MutableStateFlow(false)
    override val billingReady: StateFlow<Boolean> = _ready
    private val _state = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    override val purchaseState: StateFlow<PurchaseState> = _state

    private var generation = 0L
    private var connecting = false
    private var setupTimeout: Job? = null
    private var inventoryTimeout: Job? = null
    private var recoveryTimeout: Job? = null
    private val setupWaiters = mutableListOf<(Boolean) -> Unit>()
    private val inventoryWaiters = mutableListOf<(Boolean) -> Unit>()
    private var activeInventoryWaiters = emptyList<(Boolean) -> Unit>()
    private data class QueuedPurchase(val activity: WeakReference<Activity>, val sku: String)
    private var queuedPurchase: QueuedPurchase? = null
    private var activeSku: String? = null
    private var recoverySku: String? = null
    private var checkoutResultReceived = false
    private var awaitForegroundRecovery = false
    private var lastForeground: WeakReference<Activity>? = null

    override fun start(onReady: ((Boolean) -> Unit)?) {
        if (_ready.value) { onReady?.invoke(true); return }
        if (!publicKeyConfigured) {
            onReady?.invoke(false)
            failPendingConnection()
            return
        }
        if (onReady != null) setupWaiters.add(onReady)
        if (connecting) return
        connecting = true
        val epoch = ++generation
        setupTimeout = scope.launch { delay(20_000); finishSetup(epoch, false) }
        try {
            connect(
                onReady = { success -> scope.launch { finishSetup(epoch, success) } },
                onDisconnected = { scope.launch { handleDisconnect(epoch) } }
            )
        } catch (_: Exception) {
            finishSetup(epoch, false)
        }
    }

    private fun finishSetup(epoch: Long, success: Boolean) {
        if (generation != epoch || !connecting) return
        connecting = false
        setupTimeout?.cancel()
        setupTimeout = null
        _ready.value = success
        val waiters = setupWaiters.toList()
        setupWaiters.clear()
        if (!success) {
            retireConnection()
            failPendingConnection()
            waiters.forEach { runCatching { it(false) } }
            return
        }
        // At initial setup, restore existing non-consumables. A queued user
        // purchase gets priority, and waits for this restore if already started.
        gate.requestInventory()
        waiters.forEach { runCatching { it(true) } }
        pump()
    }

    private fun failPendingConnection() {
        gate.clear()
        queuedPurchase = null
        activeSku = null
        recoverySku = null
        awaitForegroundRecovery = false
        val waiters = activeInventoryWaiters + inventoryWaiters.toList()
        activeInventoryWaiters = emptyList()
        inventoryWaiters.clear()
        if (_state.value is PurchaseState.Buying) {
            _state.value = PurchaseState.Error("اتصال به ${storeName} برقرار نشد. فروشگاه را به‌روز کنید و دوباره تلاش کنید.")
        }
        waiters.forEach { runCatching { it(false) } }
    }

    /** Invalidate old SDK callbacks before disposing a connection. */
    private fun retireConnection() {
        ++generation
        connecting = false
        _ready.value = false
        setupTimeout?.cancel(); setupTimeout = null
        inventoryTimeout?.cancel(); inventoryTimeout = null
        recoveryTimeout?.cancel(); recoveryTimeout = null
        runCatching { disconnect() }
    }

    private fun handleDisconnect(epoch: Long) {
        if (epoch != generation) return
        if (connecting) {
            finishSetup(epoch, false)
            return
        }
        val ticket = gate.active
        val interruptedSku = activeSku
        retireConnection()
        if (ticket != null) gate.finish(ticket)
        activeSku = null
        checkoutResultReceived = false
        val waiters = activeInventoryWaiters
        activeInventoryWaiters = emptyList()
        if (interruptedSku != null) {
            // Don't open another checkout. When the Activity returns, reconnect
            // and recover from the store's verified inventory.
            recoverySku = interruptedSku
            awaitForegroundRecovery = true
            gate.requestInventory()
            // If disconnect arrives just after onResume, do not strand the
            // screen waiting for a second foreground event.
            recoveryTimeout = scope.launch {
                delay(3_000)
                val screen = lastForeground?.get()
                if (awaitForegroundRecovery && screen != null && canLaunch(screen)) {
                    awaitForegroundRecovery = false
                    pump()
                }
            }
        }
        waiters.forEach { runCatching { it(false) } }
        // During checkout the store UI may still be open. Do not query until
        // foreground return. For an inventory disconnect, report failure.
        if (interruptedSku == null) {
            failPendingConnection()
        }
    }

    override fun refreshPurchases(onDone: ((Boolean) -> Unit)?) {
        if (onDone != null) inventoryWaiters.add(onDone)
        gate.requestInventory()
        pump()
    }

    override fun onForeground(activity: Activity) {
        lastForeground = WeakReference(activity)
        if (awaitForegroundRecovery) { recoveryTimeout?.cancel(); recoveryTimeout = null }
        awaitForegroundRecovery = false
        gate.requestInventory()
        val checkout = gate.active?.takeIf { it.kind == BillingWorkGate.Kind.CHECKOUT }
        if (checkout != null && !checkoutResultReceived) {
            // Ordinarily the SDK ResultReceiver/callback runs around onResume.
            // If it never arrives, allow it a grace period, then reconnect and
            // query owned products rather than rerunning the purchase.
            recoveryTimeout?.cancel()
            val foreground = WeakReference(activity)
            recoveryTimeout = scope.launch {
                delay(3_000)
                val screen = foreground.get()
                if (gate.owns(checkout) && !checkoutResultReceived &&
                    screen != null && canLaunch(screen)) {
                    recoverySku = activeSku
                    activeSku = null
                    gate.finish(checkout)
                    retireConnection()
                    gate.requestInventory()
                    pump()
                }
            }
        }
        pump()
    }

    override fun purchase(activity: Activity, sku: String) {
        if (_state.value is PurchaseState.Buying) return
        if (sku !in repository.allSkus) {
            _state.value = PurchaseState.Error("شناسه بسته معتبر نیست.")
            return
        }
        if (!publicKeyConfigured) {
            _state.value = PurchaseState.Error("پرداخت ${storeName} هنوز تنظیم نشده است.")
            return
        }
        if (!canLaunch(activity)) {
            _state.value = PurchaseState.Error("ابتدا به صفحه بسته برگردید و دوباره خرید را بزنید.")
            return
        }
        if (!gate.requestCheckout()) return
        queuedPurchase = QueuedPurchase(WeakReference(activity), sku)
        _state.value = PurchaseState.Buying
        pump()
    }

    private fun canLaunch(activity: Activity): Boolean =
        !activity.isFinishing && !activity.isDestroyed &&
            (activity as? LifecycleOwner)?.lifecycle?.currentState
                ?.isAtLeast(Lifecycle.State.RESUMED) != false

    private fun pump() {
        if (gate.active != null || !gate.hasPending) return
        if (awaitForegroundRecovery) return
        if (!_ready.value) {
            start()
            return
        }
        val ticket = gate.next() ?: return
        when (ticket.kind) {
            BillingWorkGate.Kind.INVENTORY -> beginInventory(ticket)
            BillingWorkGate.Kind.CHECKOUT -> beginCheckout(ticket)
        }
    }

    private fun beginInventory(ticket: BillingWorkGate.Ticket) {
        activeInventoryWaiters = inventoryWaiters.toList()
        inventoryWaiters.clear()
        inventoryTimeout = scope.launch {
            delay(20_000)
            if (!gate.owns(ticket)) return@launch
            // A timed-out IabHelper can remain busy. Don't reuse it.
            finishInventory(ticket, false, reset = true)
        }
        try {
            queryOwned { owned ->
                scope.launch {
                    if (!gate.owns(ticket)) return@launch
                    if (owned == null) {
                        finishInventory(ticket, false, reset = true)
                        return@launch
                    }
                    try {
                        val verified = owned.intersect(repository.allSkus.toSet())
                        userStore.addPurchases(verified)
                        if (!gate.owns(ticket)) return@launch
                        val awaiting = recoverySku
                        recoverySku = null
                        if (awaiting != null) {
                            _state.value = if (awaiting in verified) PurchaseState.Success(awaiting)
                            else PurchaseState.Error("خرید در فهرست تأییدشده ${storeName} پیدا نشد؛ از گزینه بازیابی خریدها دوباره بررسی کنید.")
                        }
                        finishInventory(ticket, true)
                    } catch (_: Exception) { finishInventory(ticket, false) }
                }
            }
        } catch (_: Exception) { finishInventory(ticket, false, reset = true) }
    }

    private fun finishInventory(ticket: BillingWorkGate.Ticket, success: Boolean, reset: Boolean = false) {
        if (!gate.finish(ticket)) return
        inventoryTimeout?.cancel(); inventoryTimeout = null
        if (reset) retireConnection()
        val callbacks = activeInventoryWaiters
        activeInventoryWaiters = emptyList()
        if (!success && recoverySku != null) {
            recoverySku = null
            _state.value = PurchaseState.Error("تأیید خرید انجام نشد؛ لطفاً از گزینه بازیابی خریدها استفاده کنید.")
        }
        callbacks.forEach { runCatching { it(success) } }
        pump()
    }

    private fun beginCheckout(ticket: BillingWorkGate.Ticket) {
        val request = queuedPurchase
        queuedPurchase = null
        val activity = request?.activity?.get()
        if (request == null || activity == null || !canLaunch(activity)) {
            gate.finish(ticket)
            _state.value = PurchaseState.Error("صفحه خرید بسته شد؛ دوباره خرید را بزنید.")
            pump()
            return
        }
        activeSku = request.sku
        checkoutResultReceived = false
        val payload = UUID.randomUUID().toString()
        try {
            launchCheckout(activity, request.sku, payload) { result ->
                scope.launch {
                    if (!gate.owns(ticket) || checkoutResultReceived) return@launch
                    checkoutResultReceived = true
                    recoveryTimeout?.cancel(); recoveryTimeout = null
                    when (result) {
                        CheckoutResult.Confirmed -> {
                            try {
                                userStore.addPurchase(request.sku)
                                finishCheckout(ticket, PurchaseState.Success(request.sku))
                            } catch (_: Exception) {
                                recoverCheckout(ticket, request.sku)
                            }
                        }
                        CheckoutResult.Cancelled -> finishCheckout(ticket, PurchaseState.Cancelled)
                        CheckoutResult.AlreadyOwned -> recoverCheckout(ticket, request.sku)
                        is CheckoutResult.Rejected -> finishCheckout(ticket, PurchaseState.Error(result.message))
                    }
                }
            }
        } catch (_: Exception) {
            // The SDK may have become busy before throwing. Reset its connection,
            // then report the failure without automatically starting a new purchase.
            if (gate.owns(ticket)) {
                retireConnection()
                finishCheckout(ticket, PurchaseState.Error("شروع خرید ${storeName} ناموفق بود. دوباره تلاش کنید."))
            }
        }
    }

    private fun finishCheckout(ticket: BillingWorkGate.Ticket, state: PurchaseState) {
        if (!gate.finish(ticket)) return
        activeSku = null
        checkoutResultReceived = false
        recoveryTimeout?.cancel(); recoveryTimeout = null
        _state.value = state
        pump()
    }

    private fun recoverCheckout(ticket: BillingWorkGate.Ticket, sku: String) {
        if (!gate.finish(ticket)) return
        activeSku = null
        checkoutResultReceived = false
        recoverySku = sku
        gate.requestInventory()
        pump()
    }

    override fun resetState() {
        if (_state.value !is PurchaseState.Buying) _state.value = PurchaseState.Idle
    }

    override fun dispose() {
        retireConnection()
        gate.clear()
        queuedPurchase = null
        activeSku = null
        recoverySku = null
        checkoutResultReceived = false
        awaitForegroundRecovery = false
        lastForeground = null
        val waiters = setupWaiters.toList() + inventoryWaiters.toList() + activeInventoryWaiters
        setupWaiters.clear()
        inventoryWaiters.clear()
        activeInventoryWaiters = emptyList()
        _state.value = PurchaseState.Idle
        waiters.forEach { runCatching { it(false) } }
    }
}
