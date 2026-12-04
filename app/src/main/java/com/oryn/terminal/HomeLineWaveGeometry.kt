package com.oryn.terminal

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val HOME_LINE_WAVE_HALF_SPAN = .26f

private fun lineWaveAngle(x: Float, phaseDegrees: Float): Double =
    (x - .22) * 2.0 * PI - phaseDegrees * PI / 180.0

/** A crest crosses the entire banner over one period, rather than rocking in place. */
internal fun homeLineWaveCenter(x: Float, phaseDegrees: Float): Float =
    (.49 + .195 * cos(lineWaveAngle(x, phaseDegrees))).toFloat()

/** Neighboring strands bend together, following the slope of the travelling swell. */
internal fun homeLineWaveBend(x: Float, phaseDegrees: Float): Float {
    val edge = (minOf(x, 1f - x) * 8f).coerceIn(0f, 1f)
    return edge * sin(lineWaveAngle(x, phaseDegrees)).toFloat()
}

internal fun homeLineWaveLineCount(width: Float, spacing: Float): Int =
    if (width <= 0f || spacing <= 0f) 0 else ((width / spacing).toInt() + 1).coerceIn(1, 140)
