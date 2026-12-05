package com.oryn.terminal

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** One continuous wave of vertical filaments; both ends melt into the current chrome. */
internal fun Modifier.homeLineWave(
    background: Color,
    accent: Color,
    secondaryInk: Color,
    phase: State<Float>?
): Modifier = drawWithCache {
    val halfSpan = size.height * HOME_LINE_WAVE_HALF_SPAN
    val length = halfSpan * 2f
    val lines = homeLineWaveLineCount(size.width, 6.5.dp.toPx())
    val stroke = Stroke(width = 1.15.dp.toPx())
    val maxBend = minOf(18.dp.toPx(), size.width * .044f)
    val strand = Path()
    val secondary = lerp(accent, secondaryInk, .64f)
    val midtone = lerp(accent, secondary, .32f)
    // Reuse one shader and one strand path. The phase only invalidates drawing.
    val ink = if (length > 0f) Brush.verticalGradient(
        0f to accent.copy(alpha = 0f),
        .12f to accent.copy(alpha = .09f),
        .40f to accent.copy(alpha = .72f),
        .58f to midtone.copy(alpha = .67f),
        .69f to secondary.copy(alpha = .56f),
        .9f to secondary.copy(alpha = .11f),
        1f to secondary.copy(alpha = 0f),
        startY = 0f,
        endY = length
    ) else null
    onDrawBehind {
        drawRect(background)
        if (ink != null) {
            val angle = phase?.value ?: 0f
            for (index in 0 until lines) {
                val x = (index + .5f) / lines
                val top = size.height * homeLineWaveCenter(x, angle) - halfSpan
                val left = x * size.width
                translate(top = top) {
                    val bend = homeLineWaveBend(x, angle) * maxBend
                    strand.reset()
                    strand.moveTo(left, 0f)
                    strand.cubicTo(left + bend, length * .22f, left - bend, length * .74f,
                        left, length)
                    drawPath(strand, ink, style = stroke)
                }
            }
        }
    }
}
