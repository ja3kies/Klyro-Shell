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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal val LocalTerminalDockMotion = staticCompositionLocalOf { false }
internal val LocalTerminalDockFlat = staticCompositionLocalOf { false }

@Composable
internal fun KlyroTerminalKeyRow(
    keyCount: Int,
    content: @Composable RowScope.() -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    val minKeyWidth = (48f * maxOf(1f, fontScale / 1.15f)).dp
    val gap = if (LocalTerminalDockFlat.current) 0.dp else 3.dp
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
    compact: Boolean = true,
    wideRow: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = LocalKlyroColors.current
    val shape = RoundedCornerShape(12.dp)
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
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    // Prefer the approved compact width, but fit all seven 48dp targets when space permits.
    val preferred = minOf(maxWidth * (if (compact) .91f else .97f),
        if (wideRow) 760.dp else if (compact) 350.dp else 420.dp)
    val keyWidth = KlyroUiMetrics.minTouch.value * maxOf(1f, LocalDensity.current.fontScale / 1.15f)
    val required = (if (wideRow) 14 else 7) * keyWidth +
        (if (compact) 0 else if (wideRow) 39 else 18) + 6
    val dockWidth = maxOf(preferred, required.dp).coerceAtMost(maxWidth)
    Surface(
        modifier = Modifier.width(dockWidth)
            .padding(vertical = 3.dp)
            .testTag("terminal-key-dock"),
        shape = shape,
        color = colors.chrome.copy(alpha = progress),
        border = if (glassEnabled) BorderStroke(.5.dp, colors.foreground.copy(alpha = .14f)) else null
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 1.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggle,
                    modifier = Modifier.size(KlyroUiMetrics.minTouch)
                        .testTag("terminal-dock-toggle")
                        .semantics {
                            contentDescription = if (expanded) "Collapse terminal keys" else "Expand terminal keys"
                            stateDescription = if (expanded) "Expanded" else "Collapsed"
                        }
                ) {
                    KlyroKeyboardMorph(expanded, motionEnabled,
                        tint = if (expanded) colors.muted else colors.accent)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                        listOf("Main terminal keys", "Extra keys and pinned commands").forEachIndexed { index, label ->
                            val selected = selectedPage == index
                            val markerWidth by animateDpAsState(
                                targetValue = if (selected) 18.dp else 5.dp,
                                animationSpec = if (motionEnabled) spring(dampingRatio = .86f, stiffness = 650f) else snap(),
                                label = "terminalDockPage"
                            )
                            Box(
                                Modifier.size(KlyroUiMetrics.minTouch)
                                    .selectable(selected = selected, role = Role.Tab,
                                        onClick = { onSelectPage(index) })
                                    .semantics { contentDescription = label }
                                    .testTag("terminal-dock-page-" + index),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(Modifier.size(markerWidth, 5.dp).background(
                                    if (selected) colors.foreground else colors.muted.copy(alpha = .55f),
                                    RoundedCornerShape(50)))
                            }
                        }
                    }
                }
                // Balance the keyboard control without adding a redundant action.
                Spacer(Modifier.size(KlyroUiMetrics.minTouch))
            }
            // Commit the PTY geometry once, not on every animation frame.
            // Only the chrome tone animates; removing keys frees real viewport space.
            if (expanded) {
                Spacer(Modifier.height(1.dp))
                Column(Modifier.graphicsLayer {
                    alpha = reveal.value
                    translationY = (1f - reveal.value) * 8.dp.toPx()
                }) {
                    CompositionLocalProvider(LocalTerminalDockMotion provides motionEnabled,
                        LocalTerminalDockFlat provides compact) { content() }
                }
            }
        }
    }
}
}
