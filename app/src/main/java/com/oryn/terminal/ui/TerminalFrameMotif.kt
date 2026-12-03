package com.oryn.terminal.ui

internal enum class TerminalFrameMotif(val id: String) {
    OFF("off"),
    CIRCLES("circles"),
    SNOW("snow"),
    ZIGZAGS("zigzags"),
    MAZE("maze");

    fun shouldAnimate(started: Boolean, paneVisible: Boolean, motionEnabled: Boolean): Boolean =
        this != OFF && started && paneVisible && motionEnabled

    companion object {
        fun fromStorage(id: String?): TerminalFrameMotif = entries.firstOrNull { it.id == id } ?: OFF
    }
}
