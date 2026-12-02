package com.oryn.terminal.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

/** Optional session drawer. Kept optional to avoid horizontal-scroll conflicts in compact mode. */
@Composable
internal fun KlyroSessionDrawer(
    open: Boolean,
    tabs: List<Pair<Long, String>>,
    activeTabId: Long?,
    finishedTabIds: Set<Long>,
    unreadTabIds: Set<Long>,
    onSelectTab: (Long) -> Unit,
    onNewTerminal: () -> Unit,
    onDismiss: () -> Unit,
    canCreateSession: Boolean = tabs.size < 8
) {
    if (!open) return
    val colors = LocalKlyroColors.current
    BackHandler(enabled = true) { onDismiss() }
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .32f))) {
        Box(
            Modifier.fillMaxSize()
                .clickable(role = Role.Button, onClickLabel = "Dismiss session drawer", onClick = onDismiss)
                .semantics { contentDescription = "Dismiss session drawer" }
        )
        Surface(
            modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight()
                .widthIn(max = 360.dp).fillMaxWidth(.88f),
            color = colors.sheet,
            contentColor = colors.foreground
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(KlyroUiMetrics.spaceMd),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    KlyroSheetTitle("Sessions", Modifier.weight(1f))
                    TextButton(onClick = onDismiss,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text("Close")
                    }
                }
                Text("Switch session", color = colors.muted, style = MaterialTheme.typography.bodySmall)
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                        .clickable(enabled = canCreateSession, role = Role.Button, onClickLabel = "New terminal", onClick = {
                            onNewTerminal()
                            onDismiss()
                        }),
                    color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                ) {
                    Row(Modifier.padding(KlyroUiMetrics.spaceMd), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.hugeicons_plus_sign), null, modifier = Modifier.size(20.dp))
                        Text("New terminal", Modifier.padding(start = KlyroUiMetrics.spaceSm),
                            color = if (canCreateSession) colors.foreground else colors.muted)
                    }
                }
                tabs.forEach { (id, name) ->
                    val active = id == activeTabId
                    val finished = id in finishedTabIds
                    val unread = id in unreadTabIds && !active
                    Surface(
                        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                            .clickable(role = Role.Tab, onClickLabel = "Switch to session", onClick = {
                                onSelectTab(id); onDismiss()
                            })
                            .semantics {
                                selected = active
                                contentDescription = name.ifBlank { "Session" }
                                stateDescription = buildString {
                                    append(if (active) "Selected" else "Open")
                                    append(if (finished) ", ended; output retained" else ", running")
                                    if (unread) append(", new output")
                                }
                            },
                        color = if (active) colors.accent.copy(alpha = .17f) else colors.tile,
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                    ) {
                        Row(Modifier.padding(KlyroUiMetrics.spaceMd), verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.hugeicons_terminal), null, modifier = Modifier.size(20.dp))
                            Column(Modifier.weight(1f).padding(start = KlyroUiMetrics.spaceSm)) {
                                Text(name.ifBlank { "Session" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (finished) "Ended · output retained" else if (unread) "New output" else "Running",
                                    color = colors.muted, style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun KlyroSessionDrawerHandle(onOpen: () -> Unit) {
    val colors = LocalKlyroColors.current
    val currentOpen by rememberUpdatedState(onOpen)
    val direction = LocalLayoutDirection.current
    val sign = if (direction == LayoutDirection.Ltr) 1f else -1f
    Box(
        Modifier.size(KlyroUiMetrics.minTouch)
            .testTag("terminal-session-drawer-handle")
            // Only this in-app handle listens for opening swipes. Never reserve
            // Android's system Back edge or intercept gestures over TerminalView.
            .pointerInput(direction) {
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = { if (distance * sign > 24.dp.toPx()) currentOpen() },
                    onHorizontalDrag = { change, amount -> change.consume(); distance += amount })
            }
            .clickable(role = Role.Button, onClickLabel = "Open sessions", onClick = onOpen)
            .semantics { contentDescription = "Open session drawer" },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.hugeicons_grid2x2), null,
            tint = colors.foreground, modifier = Modifier.size(20.dp))
    }
}
