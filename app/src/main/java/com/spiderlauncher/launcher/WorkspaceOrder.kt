package com.spiderlauncher.launcher

/** Pure ordering helper so workspace reordering can be unit-tested. */
object WorkspaceOrder {
    fun move(items: List<String>, from: Int, to: Int): List<String> {
        if (from !in items.indices || to !in items.indices || from == to) return items
        return items.toMutableList().apply {
            val item = removeAt(from)
            add(to, item)
        }
    }
}
