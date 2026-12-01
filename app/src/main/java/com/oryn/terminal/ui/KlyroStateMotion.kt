package com.oryn.terminal.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.oryn.terminal.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** One semantics owner; the graphic is only a projection of the saved preference. */
@Composable
internal fun KlyroAnimatedSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    motionEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalKlyroColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (motionEnabled) spring(dampingRatio = .84f, stiffness = 650f) else snap(),
        label = "switchPosition"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed) 1.10f else 1f,
        animationSpec = if (motionEnabled) spring(dampingRatio = .82f, stiffness = 750f) else snap(),
        label = "switchPress"
    )
    val track by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.key,
        animationSpec = if (motionEnabled) tween(180) else snap(),
        label = "switchTrack"
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
            .toggleable(value = checked, role = Role.Switch,
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.foreground, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = colors.muted, style = MaterialTheme.typography.bodySmall)
        }
        Canvas(Modifier.size(width = 48.dp, height = 28.dp)) {
            val p = progress.coerceIn(0f, 1f)
            val direction = if (layoutDirection == LayoutDirection.Rtl) 1f - p else p
            val radius = 10.dp.toPx()
            val center = Offset(14.dp.toPx() + (size.width - 28.dp.toPx()) * direction, size.height / 2)
            drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
            if (!checked) {
                val stroke = 1.dp.toPx()
                drawRoundRect(colors.muted.copy(alpha = .7f),
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius((size.height - stroke) / 2),
                    style = Stroke(stroke))
            }
            drawCircle(Color.Black.copy(alpha = .12f), radius * thumbScale,
                center + Offset(0f, 1.dp.toPx()))
            drawCircle(lerp(colors.foreground, colors.onAccent, p),
                radius * thumbScale, center)
        }
    }
}

/** Keep the authentic keyboard silhouette at full size in both states. */
@Composable
internal fun KlyroKeyboardMorph(expanded: Boolean, motionEnabled: Boolean, tint: Color, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = if (motionEnabled) spring(dampingRatio = .86f, stiffness = 650f) else snap(),
        label = "keyboardMorph"
    )
    val ink by animateColorAsState(targetValue = tint,
        animationSpec = if (motionEnabled) tween(150) else snap(), label = "keyboardInk")
    Box(modifier.size(34.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().background(
            LocalKlyroColors.current.accent.copy(alpha = .14f * (1f - progress.coerceIn(0f, 1f))),
            RoundedCornerShape(10.dp)))
        Icon(painterResource(R.drawable.hugeicons_keyboard),
            contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
    }
}
