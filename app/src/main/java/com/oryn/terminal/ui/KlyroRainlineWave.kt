package com.oryn.terminal.ui

import kotlin.math.PI
import kotlin.math.cos

/** Periodic height, with the same position and velocity at both ends of a cycle. */
internal object KlyroRainlineWave {
    const val barCount = 5

    fun runningHeight(phase: Float, bar: Int): Float {
        val angle = 2.0 * PI * (phase.toDouble() - bar * 0.14)
        val crest = (1.0 + cos(angle)) * 0.5
        return (3.4 + 8.6 * crest * crest).toFloat()
    }

    fun staticRunningHeight(bar: Int): Float = 11f - 3f * kotlin.math.abs(bar - 2)
}
