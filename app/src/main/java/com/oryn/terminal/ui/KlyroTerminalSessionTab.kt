package com.oryn.terminal.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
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
    onSelect: () -> Unit,
    onManage: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val safeTitle = title.ifBlank { "Session" }
    val contentInk = colors.foreground
    val pill = RoundedCornerShape(24.dp)
    val statusText = when (activityTag) {
        "JOB" -> "Running"
        "DONE" -> "Ended"
        "OUT" -> "Output"
        else -> when (activityAnnouncement) {
            "Shell foreground" -> if (active) "Ready" else null
            "Checking" -> if (active) "Checking" else null
            else -> if (active) "Unknown" else null
        }
    }
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f,
        animationSpec = if (motionEnabled) spring(dampingRatio = .85f, stiffness = 650f) else snap(),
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
            modifier = Modifier.heightIn(min = 44.dp).widthIn(min = 98.dp, max = 156.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
            color = if (active) colors.accent.copy(alpha = .14f) else colors.chrome,
            contentColor = contentInk,
            border = if (focused.value) BorderStroke(2.dp, colors.foreground) else null,
            shape = pill
        ) {
            Row(
                modifier = Modifier.drawBehind {
                    if (active) drawLine(colors.accent, Offset(12.dp.toPx(), size.height - 2.dp.toPx()),
                        Offset(size.width - 12.dp.toPx(), size.height - 2.dp.toPx()),
                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showUnreadOutput && !active) {
                    Box(
                        Modifier.size(7.dp).background(colors.accent, CircleShape)
                    )
                }
                Column(Modifier.weight(1f, fill = false)) {
                    Text(safeTitle, fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (statusText != null) {
                        Text(statusText, fontSize = 10.sp, color = colors.muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (activityTag != null) KlyroRainlineActivity(activityTag, motionEnabled)
            }
        }
    }
}

/** Real process/output state, not a decorative or invented progress meter. */
@Composable
internal fun KlyroRainlineActivity(activityTag: String?, motionEnabled: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalKlyroColors.current
    val phase = if (activityTag == "JOB" && motionEnabled) {
        val transition = rememberInfiniteTransition(label = "rainline")
        transition.animateFloat(0f, 1f,
            infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "rainlinePhase")
    } else null
    Canvas(modifier.size(width = 18.dp, height = 22.dp)) {
        repeat(3) { index ->
            val t = ((phase?.value ?: 0f) + index / 3f) % 1f
            val wave = if (activityTag == "JOB" && motionEnabled) 1f - kotlin.math.abs(2f * t - 1f) else 0f
            val length = (if (activityTag == "JOB") 8f + 6f * wave else if (activityTag == "DONE") 5f else 4f).dp.toPx()
            val x = size.width * (index + 1) / 4f
            val center = size.height / 2f + if (activityTag == "JOB" && motionEnabled) (t - .5f) * 5.dp.toPx() else 0f
            val ink = when (activityTag) {
                "JOB" -> colors.accent
                "DONE" -> colors.muted
                "OUT" -> colors.readyInk
                else -> colors.muted.copy(alpha = .65f)
            }
            drawLine(ink, Offset(x, center - length / 2f), Offset(x, center + length / 2f),
                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
