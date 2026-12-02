package com.oryn.terminal.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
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
    singleRowKeyCount: Int? = null,
    pageCount: Int = 2,
    pageProgress: () -> Float = { selectedPage.toFloat() },
    content: @Composable () -> Unit
) {
    val colors = LocalKlyroColors.current
    val shape = RoundedCornerShape(12.dp)
    val progress by animateFloatAsState(
        targetValue = if (!glassEnabled) 1f else if (expanded) .90f else .80f,
        animationSpec = if (motionEnabled) tween(180) else snap(),
        label = "terminalDockTone"
    )
    // Retain the mounted page for the exit animation, but commit PTY geometry
    // only once per completed transition. A reversal continues from its current value.
    var pagesMounted by remember { mutableStateOf(expanded) }
    val reveal = remember { Animatable(if (expanded) 1f else 0f) }
    LaunchedEffect(expanded, motionEnabled) {
        if (expanded) pagesMounted = true
        val target = if (expanded) 1f else 0f
        if (motionEnabled) {
            reveal.animateTo(target, tween(if (expanded) 240 else 180, easing = FastOutSlowInEasing))
        } else reveal.snapTo(target)
        if (!expanded) pagesMounted = false
    }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val keyWidth = KlyroUiMetrics.minTouch.value * maxOf(1f, LocalDensity.current.fontScale / 1.15f)
        val keyCount = singleRowKeyCount ?: if (wideRow) 14 else 7
        val requiredKeys = (keyCount * keyWidth + (if (compact) 0 else 3 * (keyCount - 1))).dp
        val requiredWithRail = requiredKeys + KlyroUiMetrics.minTouch * (if (singleRowKeyCount != null) 2 else 1) + 4.dp
        // Use the available width before spending a whole row on chrome.
        val preferred = (maxWidth - 8.dp).coerceAtLeast(0.dp)
        val dockWidth = maxOf(preferred, requiredWithRail).coerceAtMost(maxWidth)
        val sideRail = dockWidth >= requiredWithRail
        Surface(
            modifier = Modifier.width(dockWidth)
                .padding(vertical = 2.dp)
                .testTag("terminal-key-dock"),
            shape = shape,
            color = colors.chrome.copy(alpha = progress),
            border = null
        ) {
            val collapseControl: @Composable () -> Unit = {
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
            }
            val pageControl: @Composable () -> Unit = {
                KlyroDockPageTrack(selectedPage, pageCount, pageProgress) {
                    onSelectPage((selectedPage + 1) % pageCount.coerceAtLeast(1))
                }
            }
            val pages: @Composable () -> Unit = {
                // Commit terminal geometry once; swipe only moves the pager.
                val closingGuard = if (expanded) Modifier else Modifier
                    .clearAndSetSemantics { }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                Box(Modifier.clipToBounds().then(closingGuard)) {
                Column(Modifier.graphicsLayer {
                    alpha = reveal.value
                    translationY = (1f - reveal.value) * 12.dp.toPx()
                }) {
                    CompositionLocalProvider(LocalTerminalDockMotion provides motionEnabled,
                        LocalTerminalDockFlat provides compact) { content() }
                }
                }
            }
            if (pagesMounted && sideRail && singleRowKeyCount != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                    .testTag("terminal-dock-adaptive-row"), verticalAlignment = Alignment.CenterVertically) {
                    collapseControl()
                    Box(Modifier.weight(1f)) { pages() }
                    pageControl()
                }
            } else if (pagesMounted && sideRail) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                    .testTag("terminal-dock-side-rail"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.Center) {
                        collapseControl()
                        pageControl()
                    }
                    Box(Modifier.weight(1f)) { pages() }
                }
            } else {
                // Narrow screens and large fonts retain full-sized controls.
                Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        collapseControl()
                        Spacer(Modifier.weight(1f))
                        pageControl()
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.size(KlyroUiMetrics.minTouch))
                    }
                    if (pagesMounted) pages()
                }
            }
        }
    }
}

/** A continuous position track, drawn from the actual pager offset, never a timer. */
@Composable
private fun KlyroDockPageTrack(selectedPage: Int, pageCount: Int, pageProgress: () -> Float, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    IconButton(onClick = onClick,
        modifier = Modifier.size(KlyroUiMetrics.minTouch)
            .testTag("terminal-dock-page-track")
            .semantics {
                contentDescription = if (pageCount == 2) {
                    if (selectedPage == 0) "Show extra keys and pinned commands" else "Show main terminal keys"
                } else "Next shortcut page"
                stateDescription = "Page " + (selectedPage + 1) + " of " + pageCount
            }) {
        Box(Modifier.size(width = 32.dp, height = 4.dp).drawBehind {
            val thumb = (size.width / pageCount.coerceAtLeast(1)).coerceAtLeast(4.dp.toPx())
            val radius = CornerRadius(size.height / 2f)
            val position = (pageProgress() / (pageCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
            val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - position else position
            drawRoundRect(colors.muted.copy(alpha = .32f), cornerRadius = radius)
            drawRoundRect(colors.foreground, topLeft = Offset((size.width - thumb) * fraction, 0f),
                size = Size(thumb, size.height), cornerRadius = radius)
        })
    }
}
