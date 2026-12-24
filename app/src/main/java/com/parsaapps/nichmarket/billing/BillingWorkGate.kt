package com.parsaapps.nichmarket.billing

/** Main-thread queue. SDKs may allow only one asynchronous operation at a time. */
internal class BillingWorkGate {
    enum class Kind { INVENTORY, CHECKOUT }
    data class Ticket(val serial: Long, val kind: Kind)

    private var serial = 0L
    private var checkoutRequested = false
    private var inventoryRequested = false
    var active: Ticket? = null
        private set
    val hasPending: Boolean get() = checkoutRequested || inventoryRequested

    fun requestCheckout(): Boolean {
        if (checkoutRequested || active?.kind == Kind.CHECKOUT) return false
        checkoutRequested = true
        return true
    }

    fun requestInventory() {
        inventoryRequested = true
    }

    fun next(): Ticket? {
        if (active != null) return null
        val kind = when {
            checkoutRequested -> {
                checkoutRequested = false
                Kind.CHECKOUT
            }
            inventoryRequested -> {
                inventoryRequested = false
                Kind.INVENTORY
            }
            else -> return null
        }
        return Ticket(++serial, kind).also { active = it }
    }

    fun owns(ticket: Ticket) = active == ticket

    fun finish(ticket: Ticket): Boolean {
        if (!owns(ticket)) return false
        active = null
        return true
    }

    fun clear() {
        // Never reuse serial numbers: timed-out SDK callbacks are stale.
        active = null
        checkoutRequested = false
        inventoryRequested = false
    }
}
