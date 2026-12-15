package com.oryn.terminal

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal const val HOME_MASCOT_ESCAPE_MS = 1_900

/** Decorative only. The original portrait owns the touch target and never moves. */
@Composable
internal fun HomeMascotEscape(
    diameter: Dp, screenWidth: Dp, palette: KlyroMascotPalette,
    progress: () -> Float, modifier: Modifier = Modifier
) {
    val tint = remember(palette) { ColorFilter.colorMatrix(palette.bodyMatrix()) }
    Box(modifier.size(diameter).graphicsLayer {
        val p = progress()
        val edge = (screenWidth.toPx() + size.width) / 2f + 32.dp.toPx()
        val push = 8.dp.toPx()
        translationX = when {
            p < .10f -> -push * p / .10f
            p < .46f -> {
                val t = FastOutLinearInEasing.transform((p - .10f) / .36f)
                -push + (edge + push) * t
            }
            p < .56f -> edge
            p < .94f -> -edge * (1f - LinearOutSlowInEasing.transform((p - .56f) / .38f))
            else -> 0f
        }
        // Reposition on the opposite edge only while the whole figure is offscreen.
        alpha = if (p >= .46f && p < .56f) 0f else 1f
        val stride = sin(p * 18f * PI).toFloat()
        translationY = if (p >= .10f && p < .94f) -abs(stride) * 3.dp.toPx() else 0f
        rotationZ = when {
            p < .10f -> -4f * p / .10f
            p < .46f -> 5f
            p < .56f -> 0f
            p < .94f -> 5f * (1f - (p - .56f) / .38f)
            else -> 0f
        }
    }.testTag("home-mascot-runner")) {
        Canvas(Modifier.matchParentSize()) {
            val p = progress()
            val reach = minOf(p / .10f, (1f - p) / .06f).coerceIn(0f, 1f)
            if (reach == 0f) return@Canvas
            val stride = if (p >= .10f && p < .94f) sin(p * 18f * PI).toFloat() else 0f
            for (leg in 0..1) {
                val side = if (leg == 0) -1f else 1f
                val hip = Offset(size.width * (.5f + side * .09f), size.height * .76f)
                val shin = hip + Offset(size.width * stride * side * .13f * reach,
                    size.height * (.20f - maxOf(0f, stride * side) * .07f) * reach)
                drawLine(palette.rest, hip, shin, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawLine(palette.rest, shin, shin + Offset(5.dp.toPx() * reach, 0f),
                    strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        val scale = Modifier.matchParentSize().graphicsLayer { scaleX = 1.275f; scaleY = 1.275f }
        Image(painterResource(R.drawable.ic_klyro_ribbon_tint_mask), null, scale, colorFilter = tint)
        Image(painterResource(R.drawable.ic_klyro_ribbon_rest), null, scale,
            colorFilter = ColorFilter.tint(palette.rest))
    }
}
