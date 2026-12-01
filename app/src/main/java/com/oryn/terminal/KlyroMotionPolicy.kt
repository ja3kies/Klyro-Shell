package com.oryn.terminal

internal fun klyroSystemMotionEnabled(
    windowScale: Float,
    transitionScale: Float,
    animatorScale: Float
): Boolean = windowScale > 0f && transitionScale > 0f && animatorScale > 0f
