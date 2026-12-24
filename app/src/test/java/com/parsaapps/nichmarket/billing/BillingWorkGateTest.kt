package com.parsaapps.nichmarket.billing

import org.junit.Assert.*
import org.junit.Test

class BillingWorkGateTest {
    @Test fun checkoutWaitsForInventoryThenRunsBeforeDeferredRefresh() {
        val gate = BillingWorkGate()
        gate.requestInventory()
        val first = gate.next()!!
        assertEquals(BillingWorkGate.Kind.INVENTORY, first.kind)
        assertTrue(gate.requestCheckout())
        assertFalse(gate.requestCheckout())
        gate.requestInventory()
        assertNull(gate.next())
        assertTrue(gate.finish(first))
        val purchase = gate.next()!!
        assertEquals(BillingWorkGate.Kind.CHECKOUT, purchase.kind)
        assertNull(gate.next())
        assertFalse(gate.requestCheckout())
        assertTrue(gate.finish(purchase))
        assertEquals(BillingWorkGate.Kind.INVENTORY, gate.next()!!.kind)
    }

    @Test fun foregroundRefreshDoesNotOverlapCheckout() {
        val gate = BillingWorkGate()
        assertTrue(gate.requestCheckout())
        val checkout = gate.next()!!
        repeat(5) { gate.requestInventory(); assertNull(gate.next()) }
        assertTrue(gate.finish(checkout))
        val restore = gate.next()!!
        assertEquals(BillingWorkGate.Kind.INVENTORY, restore.kind)
        assertTrue(gate.finish(restore))
        assertNull(gate.next())
    }

    @Test fun lateSdkCallbackCannotReleaseNewOperation() {
        val gate = BillingWorkGate()
        gate.requestInventory()
        val expired = gate.next()!!
        gate.clear()
        gate.requestCheckout()
        val current = gate.next()!!
        assertFalse(gate.owns(expired))
        assertFalse(gate.finish(expired))
        assertTrue(gate.owns(current))
        assertTrue(gate.finish(current))
    }

    @Test fun purchaseQueuedBeforeSetupCanTakePriority() {
        val gate = BillingWorkGate()
        gate.requestInventory()
        assertTrue(gate.requestCheckout())
        assertEquals(BillingWorkGate.Kind.CHECKOUT, gate.next()!!.kind)
    }

    @Test fun lostCheckoutCallbackReleasesGateOnlyForInventoryRecovery() {
        val gate = BillingWorkGate()
        gate.requestCheckout()
        val checkout = gate.next()!!
        gate.requestInventory()
        assertTrue(gate.finish(checkout))
        val recovery = gate.next()!!
        assertEquals(BillingWorkGate.Kind.INVENTORY, recovery.kind)
        assertFalse(gate.finish(checkout))
        assertTrue(gate.finish(recovery))
        assertNull(gate.next())
    }
}
