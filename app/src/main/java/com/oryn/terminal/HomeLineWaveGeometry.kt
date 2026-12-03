package com.oryn.terminal

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val HOME_LINE_WAVE_HALF_SPAN = .26f

internal fun homeLineWaveCenter(x: Float, phaseDegrees: Float): Float {
    val angle = phaseDegrees * PI / 180.0
    val shift = .36 * sin(angle)
    val amplitude = .195 + .024 * sin(angle)
    return (.49 + amplitude * cos((x - .22) * 2.0 * PI + shift)).toFloat()
}

internal fun homeLineWaveLineCount(width: Float, spacing: Float): Int =
    if (width <= 0f || spacing <= 0f) 0 else ((width / spacing).toInt() + 1).coerceIn(1, 140)
