package com.oryn.terminal.ui

import kotlin.math.roundToInt

internal object KlyroWorkspaceOrder {
    fun move(order: LongArray, id: Long, target: Int): LongArray {
        val from = order.indexOf(id)
        if (from < 0 || target !in order.indices || target == from) return order
        val copy = order.copyOf()
        if (target > from) order.copyInto(copy, from, from + 1, target + 1)
        else order.copyInto(copy, target + 1, target, from)
        copy[target] = id
        return copy
    }

    fun dragTarget(start: Int, distance: Float, pitch: Float, size: Int): Int =
        (start + (distance / pitch).roundToInt()).coerceIn(0, size - 1)
}
