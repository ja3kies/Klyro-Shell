package com.oryn.terminal.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import com.oryn.terminal.R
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
    moreContent: @Composable (dismiss: () -> Unit) -> Unit = {},
    content: @Composable () -> Unit
) {
    val colors = LocalKlyroColors.current
    val shape = RoundedCornerShape(12.dp)
    var showMore by remember { mutableStateOf(false) }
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
    val required = (if (wideRow) 14 else 7) * KlyroUiMetrics.minTouch.value +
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
                // Leave the central area empty instead of introducing a nonfunctional handle.
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { onSelectPage(if (selectedPage == 1) 0 else 1) },
                    modifier = Modifier.size(KlyroUiMetrics.minTouch)
                        .testTag("terminal-dock-pins")
                        .semantics { selected = selectedPage == 1 }
                ) {
                    Icon(painterResource(R.drawable.ic_klyro_dock_pin),
                        contentDescription = if (selectedPage == 1) "Show terminal keys" else "Show pinned commands",
                        tint = if (selectedPage == 1) colors.accent else colors.muted,
                        modifier = Modifier.size(20.dp))
                }
                Box {
                    IconButton(onClick = { showMore = true },
                        modifier = Modifier.size(KlyroUiMetrics.minTouch).testTag("terminal-dock-more")) {
                        Icon(painterResource(R.drawable.hugeicons_more_vertical),
                            contentDescription = "More shortcuts", tint = colors.muted,
                            modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false },
                        containerColor = colors.sheet) {
                        moreContent { showMore = false }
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
                    CompositionLocalProvider(LocalTerminalDockMotion provides motionEnabled,
                        LocalTerminalDockFlat provides compact) { content() }
                }
            }
        }
    }
}
}
