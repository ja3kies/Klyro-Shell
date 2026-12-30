package com.oryn.terminal.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

internal data class TerminalTrackerItem(
    val id: Long,
    val title: String,
    val workspace: String,
    val running: Boolean,
    val active: Boolean,
)

/** Glanceable home widget that tracks terminal sessions at a glance. */
@Composable
internal fun KlyroTerminalTrackerWidget(
    items: List<TerminalTrackerItem>,
    runningCount: Int,
    endedCount: Int,
    workspaceName: String,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKlyroColors.current
    val total = runningCount + endedCount
    val pulse = rememberInfiniteTransition(label = "terminal-tracker-pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse-alpha"
    )
    val hasRunning = runningCount > 0

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.sheet,
        contentColor = colors.foreground,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(
            modifier = Modifier.padding(KlyroUiMetrics.spaceMd),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.tile, RoundedCornerShape(KlyroUiMetrics.controlCorner)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.hugeicons_terminal),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(KlyroUiMetrics.glyphMedium)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_terminal_tracker_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (hasRunning) {
                            stringResource(R.string.home_terminal_tracker_live)
                        } else {
                            stringResource(R.string.home_terminal_tracker_idle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                }
                StatusPill(
                    label = if (hasRunning) {
                        stringResource(R.string.home_terminal_tracker_running_count, runningCount)
                    } else {
                        stringResource(R.string.home_terminal_tracker_total_count, total)
                    },
                    active = hasRunning,
                    pulseAlpha = if (hasRunning) pulseAlpha else 1f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                TrackerMetric(
                    modifier = Modifier.weight(1f),
                    value = runningCount.toString(),
                    label = stringResource(R.string.home_terminal_tracker_metric_running)
                )
                TrackerMetric(
                    modifier = Modifier.weight(1f),
                    value = endedCount.toString(),
                    label = stringResource(R.string.home_terminal_tracker_metric_ended)
                )
                TrackerMetric(
                    modifier = Modifier.weight(1f),
                    value = workspaceName,
                    label = stringResource(R.string.home_terminal_tracker_metric_workspace),
                    valueMaxLines = 1
                )
            }

            if (items.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_terminal_tracker_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.tile, RoundedCornerShape(KlyroUiMetrics.controlCorner))
                        .padding(horizontal = KlyroUiMetrics.spaceMd, vertical = KlyroUiMetrics.spaceSm)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                    items.take(3).forEach { item ->
                        TrackerSessionRow(
                            item = item,
                            pulseAlpha = if (item.running) pulseAlpha else 1f,
                            onClick = { onOpenSession(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, active: Boolean, pulseAlpha: Float) {
    val colors = LocalKlyroColors.current
    Row(
        modifier = Modifier
            .background(
                if (active) colors.accent.copy(alpha = 0.14f) else colors.tile,
                RoundedCornerShape(999.dp)
            )
            .padding(horizontal = KlyroUiMetrics.spaceSm, vertical = KlyroUiMetrics.spaceXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(if (active) pulseAlpha else 0.45f)
                .background(if (active) colors.accent else colors.muted, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) colors.accent else colors.muted,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TrackerMetric(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    valueMaxLines: Int = 1,
) {
    val colors = LocalKlyroColors.current
    Column(
        modifier = modifier
            .background(colors.tile, RoundedCornerShape(KlyroUiMetrics.controlCorner))
            .padding(horizontal = KlyroUiMetrics.spaceSm, vertical = KlyroUiMetrics.spaceSm),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = valueMaxLines,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrackerSessionRow(
    item: TerminalTrackerItem,
    pulseAlpha: Float,
    onClick: () -> Unit,
) {
    val colors = LocalKlyroColors.current
    val action = stringResource(if (item.running) R.string.home_resume_session else R.string.home_view_saved_output)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KlyroUiMetrics.minTouch)
            .background(colors.tile, RoundedCornerShape(KlyroUiMetrics.controlCorner))
            .clickable(role = Role.Button, onClickLabel = action, onClick = onClick)
            .padding(horizontal = KlyroUiMetrics.spaceSm, vertical = KlyroUiMetrics.spaceSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(if (item.running) pulseAlpha else 0.45f)
                .background(if (item.running) colors.accent else colors.muted, CircleShape)
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = item.workspace,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (item.running) stringResource(R.string.home_terminal_tracker_state_live)
            else stringResource(R.string.home_terminal_tracker_state_ended),
            style = MaterialTheme.typography.labelSmall,
            color = if (item.running) colors.accent else colors.muted
        )
        Spacer(Modifier.width(2.dp))
        Icon(
            painterResource(R.drawable.hugeicons_chevron_right),
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
        )
    }
}
