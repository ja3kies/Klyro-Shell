package com.oryn.terminal.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class KlyroWorkspaceOrderTest {
    @Test fun reorderKeepsOtherIdsInSequenceAndLeavesOriginalDraftUntouched() {
        val draft = longArrayOf(71, 48, 23, 55)
        assertArrayEquals(longArrayOf(48, 23, 55, 71), KlyroWorkspaceOrder.move(draft, 71, 3))
        assertArrayEquals(longArrayOf(55, 71, 48, 23), KlyroWorkspaceOrder.move(draft, 55, 0))
        assertArrayEquals(longArrayOf(71, 48, 23, 55), draft)
        assertSame(draft, KlyroWorkspaceOrder.move(draft, 99, 1))
        assertSame(draft, KlyroWorkspaceOrder.move(draft, 71, -1))
    }

    @Test fun dragUsesNearestSlotAndClampsAtEitherEnd() {
        assertEquals(1, KlyroWorkspaceOrder.dragTarget(1, 28f, 60f, 4))
        assertEquals(2, KlyroWorkspaceOrder.dragTarget(1, 32f, 60f, 4))
        assertEquals(0, KlyroWorkspaceOrder.dragTarget(1, -32f, 60f, 4))
        assertEquals(0, KlyroWorkspaceOrder.dragTarget(1, -900f, 60f, 4))
        assertEquals(3, KlyroWorkspaceOrder.dragTarget(1, 900f, 60f, 4))
    }
}
