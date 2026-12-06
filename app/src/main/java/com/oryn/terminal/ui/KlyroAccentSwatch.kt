package com.oryn.terminal.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oryn.terminal.rememberHomeMotionEnabled
import kotlin.math.cos
import kotlin.math.sin

/** Selection ink is a theme role, never a property of the selected color. */
internal fun accentSelectionBorder(dark: Boolean): Color = if (dark) Color.White else Color.Black

/** Same shared-clock and alternating tilt mechanism as Workspace session editing. */
@Composable
internal fun rememberAccentEditPhase(enabled: Boolean): State<Float>? =
    if (enabled && rememberHomeMotionEnabled()) {
        rememberInfiniteTransition(label = "Accent editing").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "Accent edit phase"
        )
    } else null

internal fun accentEditTilt(phase: Float?, alternate: Boolean): Float =
    if (phase == null) 0f else (4.5 * sin(2 * Math.PI * phase * 5 + if (alternate) Math.PI else 0.0)).toFloat()

/**
 * Independent Compose adaptation of Calcula's palette-swatch interaction:
 * a rounded diamond settles into a rounded square, with a 2 dp contrast outline.
 * Only the painted surface rotates; the accessible 48dp target never moves.
 */
@Composable
internal fun KlyroAccentSwatch(
    accent: Color,
    active: Boolean,
    description: String,
    editing: Boolean = false,
    editPhase: State<Float>? = null,
    alternateEditPhase: Boolean = false,
    onClick: () -> Unit
) {
    val motion = rememberHomeMotionEnabled()
    val colors = LocalKlyroColors.current
    val border = accentSelectionBorder(colors.dark)
    val selection by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (motion) tween(300, easing = FastOutSlowInEasing) else snap(),
        label = "accent-swatch-selection"
    )
    Box(
        modifier = Modifier.size(KlyroUiMetrics.minTouch)
            .clickable(
                role = if (editing) Role.Button else Role.RadioButton,
                onClickLabel = if (editing) description else "Select $description"
            ) { onClick() }
            .semantics { if (!editing) selected = active; contentDescription = description }
            .testTag("accent-$description"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(KlyroUiMetrics.accentSwatch)
                .graphicsLayer {
                    val tilt = accentEditTilt(editPhase?.value?.takeIf { motion && editing }, alternateEditPhase)
                    rotationZ = 45f * (1f - selection) + tilt
                    translationY = .8.dp.toPx() * (tilt / 4.5f)
                }
                .drawWithCache {
                    val p = selection.coerceIn(0f, 1f)
                    // An almost circular unselected glyph hid its rotation. Show the corners in edit mode.
                    val radius = size.minDimension * (if (editing) .32f - .02f * p else .5f - .2f * p)
                    val stroke = 2.dp.toPx() * p
                    val gap = 1.dp.toPx() * p
                    val outer = gap + stroke
                    val outlineCenter = gap + stroke / 2f
                    val angle = -45f * (1f - p) * Math.PI / 180.0
                    val half = Offset(
                        (size.width * cos(angle) - size.height * sin(angle)).toFloat() * .5f,
                        (size.width * sin(angle) + size.height * cos(angle)).toFloat() * .5f
                    )
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val brush = Brush.linearGradient(
                        listOf(accent, lerp(accent, Color.White, .08f)),
                        start = center - half, end = center + half
                    )
                    onDrawBehind {
                        if (stroke > .01f) {
                            // Neutral spacing separates even an accent identical to the ring.
                            drawRoundRect(
                                color = colors.sheet,
                                topLeft = Offset(-outer, -outer),
                                size = Size(size.width + 2f * outer, size.height + 2f * outer),
                                cornerRadius = CornerRadius(radius + outer)
                            )
                            drawRoundRect(
                                color = border,
                                topLeft = Offset(-outlineCenter, -outlineCenter),
                                size = Size(size.width + 2f * outlineCenter, size.height + 2f * outlineCenter),
                                cornerRadius = CornerRadius(radius + outlineCenter),
                                style = Stroke(width = stroke)
                            )
                        }
                        drawRoundRect(brush, cornerRadius = CornerRadius(radius))
                    }
                }
        )
    }
}
