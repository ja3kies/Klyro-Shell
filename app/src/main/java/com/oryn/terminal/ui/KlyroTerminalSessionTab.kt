package com.oryn.terminal.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One terminal session tab: selection is the click; management is a separate action. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KlyroTerminalSessionTab(
    title: String,
    workspaceName: String,
    active: Boolean,
    activityTag: String?,
    activityAnnouncement: String,
    showUnreadOutput: Boolean,
    modifier: Modifier = Modifier,
    motionEnabled: Boolean = false,
    rainlinePhase: State<Float>? = null,
    onSelect: () -> Unit,
    onManage: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val safeTitle = title.ifBlank { "Session" }
    val contentInk = colors.foreground
    val pill = RoundedCornerShape(24.dp)
    val showRainline = active || activityTag == "JOB" || activityTag == "DONE"
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (motionEnabled && pressed) .96f else 1f,
        animationSpec = if (motionEnabled && !pressed) spring(dampingRatio = .85f, stiffness = 650f) else snap(),
        label = "sessionTabPress")
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = KlyroUiMetrics.minTouch)
            .clip(pill)
            .combinedClickable(
                interactionSource = interactions,
                indication = null,
                onClickLabel = "Select session",
                onLongClickLabel = "Manage session",
                onClick = onSelect,
                onLongClick = onManage
            )
            .semantics {
                role = Role.Tab
                selected = active
                contentDescription = "$safeTitle, workspace $workspaceName"
                stateDescription = buildString {
                    append(if (active) "Selected terminal" else "Open terminal")
                    append(", ")
                    append(activityAnnouncement)
                    if (showUnreadOutput && !active) append(", New terminal output")
                }
                customActions = listOf(
                    CustomAccessibilityAction("Manage session") {
                        onManage()
                        true
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.heightIn(min = 40.dp).widthIn(min = 96.dp, max = 164.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
            color = when {
                pressed -> colors.key
                active -> colors.accent.copy(alpha = .14f)
                else -> colors.chrome
            },
            contentColor = contentInk,
            border = when {
                focused.value -> BorderStroke(2.dp, colors.foreground)
                active -> BorderStroke(1.dp, colors.accent.copy(alpha = .46f))
                else -> null
            },
            shape = pill
        ) {
            Row(
                modifier = Modifier.padding(horizontal = KlyroUiMetrics.spaceMd,
                    vertical = KlyroUiMetrics.spaceSm),
                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showUnreadOutput && !active) {
                    Box(
                        Modifier.size(7.dp).background(colors.accent, CircleShape)
                    )
                }
                Text(
                    safeTitle, modifier = Modifier.weight(1f, fill = false),
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (showRainline) {
                    KlyroRainlineActivity(activityTag, if (activityTag == "JOB") rainlinePhase else null)
                }
            }
        }
    }
}

/** One draw-phase clock for all tabs. No frame work without a sampled foreground job. */
@Composable
internal fun rememberKlyroRainlinePhase(enabled: Boolean): State<Float>? {
    if (!enabled) return null
    val transition = rememberInfiniteTransition(label = "rainline")
    return transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(1180, easing = LinearEasing), RepeatMode.Restart),
        label = "rainlinePhase")
}

@Composable
private fun KlyroRainlineActivity(activityTag: String?, phase: State<Float>?) {
    val colors = LocalKlyroColors.current
    Canvas(Modifier.size(width = 23.dp, height = 16.dp)) {
        val cycle = phase?.value
        val ink = when (activityTag) {
            "JOB" -> colors.accent
            "OUT" -> colors.readyInk
            else -> colors.muted
        }
        repeat(KlyroRainlineWave.barCount) { index ->
            val length = when (activityTag) {
                "JOB" -> if (cycle == null) KlyroRainlineWave.staticRunningHeight(index)
                         else KlyroRainlineWave.runningHeight(cycle, index)
                "OUT" -> if (index == 2) 6f else 3f
                "DONE" -> 3f
                else -> 2f
            }.dp.toPx()
            val x = size.width * (index + 1) / (KlyroRainlineWave.barCount + 1)
            val center = size.height / 2f
            drawLine(ink, Offset(x, center - length / 2f), Offset(x, center + length / 2f),
                strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
