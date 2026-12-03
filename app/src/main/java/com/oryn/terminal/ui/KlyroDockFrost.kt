package com.oryn.terminal.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * Frosted finish for the optional dock. It never samples terminal pixels and
 * the text and icons are drawn after the material, not blurred with it.
 */
internal fun Modifier.klyroDockFrost(colors: KlyroColors): Modifier = drawWithCache {
    val light = Color.White
    val lip = light.copy(alpha = if (colors.dark) .26f else .86f)
    val wash = colors.accent.copy(alpha = if (colors.dark) .16f else .12f)
        .compositeOver(colors.chrome)
    val under = colors.terminal.copy(alpha = .46f).compositeOver(colors.chrome)
    val top = light.copy(alpha = if (colors.dark) .10f else .52f).compositeOver(wash)
    val glaze = Brush.verticalGradient(0f to top, .44f to wash, 1f to under)
    val sheen = Brush.radialGradient(
        colors = listOf(light.copy(alpha = if (colors.dark) .12f else .36f), Color.Transparent),
        center = Offset(size.width * .19f, 0f),
        radius = (size.width * .58f).coerceAtLeast(1f)
    )
    val seam = Brush.verticalGradient(
        0f to lip, .56f to colors.foreground.copy(alpha = if (colors.dark) .07f else .10f),
        1f to colors.foreground.copy(alpha = if (colors.dark) .19f else .16f)
    )
    val corner = 12.dp.toPx()
    val edge = 1.dp.toPx()
    val cornerRadius = CornerRadius(corner)
    // A cached sparse grain gives the pane a matte, not glossy, reflection.
    val random = Random(31)
    val speckleCount = (size.width * size.height / 220f).toInt().coerceIn(40, 1000)
    val points = List(speckleCount) {
        Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
    }
    onDrawBehind {
        drawRoundRect(glaze, cornerRadius = cornerRadius)
        drawRoundRect(sheen, cornerRadius = cornerRadius)
        drawPoints(points, PointMode.Points, colors.foreground.copy(alpha = .09f),
            strokeWidth = .55.dp.toPx().coerceAtLeast(1f))
        if (size.width > edge && size.height > edge) {
            drawRoundRect(
                brush = seam, topLeft = Offset(edge / 2f, edge / 2f),
                size = Size(size.width - edge, size.height - edge),
                cornerRadius = CornerRadius((corner - edge / 2f).coerceAtLeast(0f)),
                style = Stroke(edge)
            )
        }
    }
}
