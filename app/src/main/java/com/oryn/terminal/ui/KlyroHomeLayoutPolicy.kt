package com.oryn.terminal.ui

internal object KlyroHomeLayoutPolicy {
    // Tall windows give the animated artwork more of the page, rather than
    // inserting blank space below the same short stack of actions.
    fun coverHeightDp(screenHeightDp: Int): Float =
        if (screenHeightDp < 640) {
            (screenHeightDp * .26f).coerceIn(112f, 166f)
        } else {
            (166f + (screenHeightDp - 640) * .66f).coerceAtMost(296f)
        }

    fun stackDestinations(widthDp: Float, screenHeightDp: Int, fontScale: Float): Boolean =
        widthDp < 300f || fontScale >= 1.3f || screenHeightDp >= 720
}
