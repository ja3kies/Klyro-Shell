package com.oryn.terminal.ui

internal enum class TerminalFrameMotif(val id: String) {
    OFF("off"),
    CIRCLES("circles"),
    SNOW("snow"),
    ZIGZAGS("zigzags"),
    MAZE("maze");

    fun shouldAnimate(started: Boolean, paneVisible: Boolean, motionEnabled: Boolean): Boolean =
        this != OFF && started && paneVisible && motionEnabled

    fun pitchDp(widthDp: Float): Float = maxOf(
        when (this) {
            OFF, CIRCLES -> 96f
            SNOW -> 102f
            ZIGZAGS -> 108f
            MAZE -> 118f
        },
        widthDp / 8f
    )

    fun useDockBlur(glassEnabled: Boolean, sdk: Int): Boolean = glassEnabled && this != OFF && sdk >= 31

    companion object {
        fun fromStorage(id: String?): TerminalFrameMotif = entries.firstOrNull { it.id == id } ?: OFF
    }
}

internal fun terminalFrameTile(coordinate: Float, pitch: Float): Int =
    kotlin.math.floor(coordinate / pitch).toInt()
