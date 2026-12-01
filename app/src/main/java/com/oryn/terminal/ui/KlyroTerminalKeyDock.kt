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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    val shape = RoundedCornerShape(22.dp)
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("terminal-key-dock"),
        shape = shape,
        color = colors.chrome.copy(alpha = progress),
        border = BorderStroke(1.dp, colors.foreground.copy(alpha = .12f))
    ) {
        Column(Modifier.fillMaxWidth().padding(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Keys", "Pins").forEachIndexed { index, label ->
                        val selected = selectedPage == index
                        Surface(
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                .clip(RoundedCornerShape(14.dp))
                                .selectable(selected = selected, role = Role.Tab,
                                    onClick = { onSelectPage(index) })
                                .testTag("terminal-dock-page-" + index),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) lerp(colors.key, colors.accent, .20f)
                                else colors.terminal.copy(alpha = if (glassEnabled) .42f else 1f)
                        ) {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelLarge,
                                    color = colors.foreground)
                            }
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
                    color = if (expanded) colors.key.copy(alpha = if (glassEnabled) .85f else 1f)
                        else lerp(colors.key, colors.accent, .20f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_klyro_keyboard_keys),
                            contentDescription = null,
                            tint = if (expanded) colors.foreground else colors.accent,
                            modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                    }
                }
            }
            // Commit the PTY geometry once, not on every animation frame.
            // Only the chrome tone animates; removing keys frees real viewport space.
            if (expanded) {
                Spacer(Modifier.height(4.dp))
                Column(Modifier.graphicsLayer {
                    alpha = reveal.value
                    translationY = (1f - reveal.value) * 8.dp.toPx()
                }) { content() }
            }
        }
    }
}
