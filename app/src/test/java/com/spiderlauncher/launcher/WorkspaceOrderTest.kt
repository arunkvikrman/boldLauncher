package com.spiderlauncher.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceOrderTest {
    @Test fun movesItemToNewIndex() {
        assertEquals(listOf("b", "c", "a"), WorkspaceOrder.move(listOf("a", "b", "c"), 0, 2))
    }

    @Test fun invalidMoveLeavesListUnchanged() {
        val original = listOf("a", "b")
        assertEquals(original, WorkspaceOrder.move(original, -1, 1))
        assertEquals(original, WorkspaceOrder.move(original, 0, 8))
    }
}
