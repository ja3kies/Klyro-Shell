package com.oryn.terminal.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

internal val LocalTerminalDockMotion = staticCompositionLocalOf { false }

@Composable
internal fun KlyroTerminalKeyRow(
    keyCount: Int,
    content: @Composable RowScope.() -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    val minKeyWidth = (48f * maxOf(1f, fontScale / 1.15f)).dp
    val gap = 3.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val requiredWidth = minKeyWidth * keyCount + gap * (keyCount - 1)
        if (maxWidth < requiredWidth) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).width(requiredWidth),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}

/**
 * Glass-like tonal surface, not a live backdrop blur: never capture terminal
 * pixels or add a per-frame GPU blur over private shell output.
 */
@Composable
internal fun KlyroTerminalKeyDock(
    expanded: Boolean,
    selectedPage: Int,
    motionEnabled: Boolean,
    onToggle: () -> Unit,
    onSelectPage: (Int) -> Unit,
    glassEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = LocalKlyroColors.current
    val shape = RoundedCornerShape(19.dp)
    val progress by animateFloatAsState(
        targetValue = if (!glassEnabled) 1f else if (expanded) .90f else .80f,
        animationSpec = if (motionEnabled) tween(180) else snap(),
        label = "terminalDockTone"
    )
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(expanded, motionEnabled) {
        if (expanded && motionEnabled) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(180))
        } else reveal.snapTo(1f)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp)
            .testTag("terminal-key-dock"),
        shape = shape,
        color = colors.chrome.copy(alpha = progress),
        border = BorderStroke(0.5.dp, colors.foreground.copy(alpha = if (glassEnabled) .14f else .05f))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val selection by animateFloatAsState(
                    targetValue = selectedPage.coerceIn(0, 1).toFloat(),
                    animationSpec = if (motionEnabled) spring(dampingRatio = .86f, stiffness = 650f) else snap(),
                    label = "terminalDockSegment"
                )
                val trackColor = colors.terminal.copy(alpha = if (glassEnabled) .65f else 1f)
                val selectedColor = lerp(colors.key, colors.accent, .20f)
                Row(
                    Modifier.weight(1f, fill = false).width(152.dp)
                        .selectableGroup()
                        .drawBehind {
                            // A 32dp visual track inside a 48dp touch region.
                            val h = maxOf(32.dp.toPx(), size.height - 16.dp.toPx()).coerceAtMost(size.height)
                            val y = (size.height - h) / 2f
                            val inset = 3.dp.toPx()
                            drawRoundRect(trackColor, Offset(0f, y), Size(size.width, h),
                                CornerRadius(h / 2))
                            val w = (size.width / 2f - inset * 2).coerceAtLeast(0f)
                            val logicalPosition = selection.coerceIn(0f, 1f)
                            val visualPosition = if (layoutDirection == LayoutDirection.Rtl) 1f - logicalPosition else logicalPosition
                            drawRoundRect(selectedColor,
                                Offset(inset + size.width / 2f * visualPosition, y + inset),
                                Size(w, (h - inset * 2).coerceAtLeast(0f)),
                                CornerRadius((h - inset * 2) / 2))
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Keys", "Pins").forEachIndexed { index, label ->
                        val selected = selectedPage == index
                        val ink by animateColorAsState(
                            targetValue = if (selected) colors.foreground else colors.muted,
                            animationSpec = if (motionEnabled) tween(150) else snap(),
                            label = "terminalDockLabel"
                        )
                        Box(
                            modifier = Modifier.weight(1f)
                                .heightIn(min = KlyroUiMetrics.minTouch)
                                .clip(RoundedCornerShape(24.dp))
                                .selectable(selected = selected, role = Role.Tab,
                                    onClick = { onSelectPage(index) })
                                .testTag("terminal-dock-page-" + index),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = ink)
                        }
                    }
                }
                Surface(
                    onClick = onToggle,
                    modifier = Modifier.size(KlyroUiMetrics.minTouch)
                        .testTag("terminal-dock-toggle")
                        .semantics {
                            contentDescription = if (expanded) "Collapse terminal keys" else "Expand terminal keys"
                            stateDescription = if (expanded) "Expanded" else "Collapsed"
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.size(34.dp).background(
                            if (expanded) colors.key.copy(alpha = if (glassEnabled) .85f else 1f)
                            else lerp(colors.key, colors.accent, .20f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_klyro_keyboard_keys),
                            contentDescription = null,
                            tint = if (expanded) colors.foreground else colors.accent,
                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                        }
                    }
                }
            }
            // Commit the PTY geometry once, not on every animation frame.
            // Only the chrome tone animates; removing keys frees real viewport space.
            if (expanded) {
                Spacer(Modifier.height(1.dp))
                Column(Modifier.graphicsLayer {
                    alpha = reveal.value
                    translationY = (1f - reveal.value) * 8.dp.toPx()
                }) {
                    CompositionLocalProvider(LocalTerminalDockMotion provides motionEnabled) { content() }
                }
            }
        }
    }
}
