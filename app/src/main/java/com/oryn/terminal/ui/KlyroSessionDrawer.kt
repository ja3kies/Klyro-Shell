package com.oryn.terminal.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

internal data class KlyroDrawerSession(
    val id: Long, val title: String, val workspace: String,
    val activity: String, val activityTag: String?, val unread: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KlyroSessionDrawerHandle(onOpen: () -> Unit) {
    val colors = LocalKlyroColors.current
    val currentOpen by rememberUpdatedState(onOpen)
    Box(
        Modifier.size(KlyroUiMetrics.minTouch)
            .testTag("terminal-session-drawer-handle")
            // Only this in-app handle listens for opening swipes. Never reserve
            // Android's system Back edge or intercept gestures over TerminalView.
            .pointerInput(Unit) {
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = { if (distance > 24.dp.toPx()) currentOpen() },
                    onHorizontalDrag = { change, amount -> change.consume(); distance += amount })
            }
            .combinedClickable(role = Role.Button, onClickLabel = "Open sessions",
                onClick = onOpen, onLongClick = onOpen)
            .semantics { contentDescription = "Open sessions; swipe right or tap" },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.hugeicons_grid2x2), null,
            tint = colors.foreground, modifier = Modifier.size(20.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroSessionDrawerContent(
    drawerState: DrawerState,
    sessions: List<KlyroDrawerSession>,
    activeId: Long?,
    canCreate: Boolean,
    onSelect: (Long) -> Unit,
    onManage: (Long) -> Unit,
    onNew: () -> Unit
) {
    val colors = LocalKlyroColors.current
    ModalDrawerSheet(drawerState = drawerState, modifier = Modifier.widthIn(max = 300.dp),
        drawerContainerColor = colors.sheet, drawerContentColor = colors.foreground,
        windowInsets = WindowInsets(0, 0, 0, 0)) {
        Column(Modifier.fillMaxHeight().padding(12.dp).testTag("terminal-session-drawer")) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Sessions", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("${sessions.size}/8", color = colors.muted, style = MaterialTheme.typography.labelMedium)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).selectableGroup()) {
                sessions.forEach { entry ->
                    val active = entry.id == activeId
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) colors.accent.copy(alpha = .14f) else colors.sheet)
                        .combinedClickable(role = Role.Tab, onClickLabel = "Select session",
                            onLongClickLabel = "Manage session", onClick = { onSelect(entry.id) },
                            onLongClick = { onManage(entry.id) })
                        .semantics {
                            selected = active
                            stateDescription = entry.activity + if (entry.unread && !active) ", unread output" else ""
                            customActions = listOf(CustomAccessibilityAction("Manage session") {
                                onManage(entry.id); true
                            })
                        }.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KlyroRainlineActivity(entry.activityTag, motionEnabled = false)
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.workspace + " · " + entry.activity,
                                color = colors.muted, style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Button(onClick = onNew, enabled = canCreate, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)) {
                Icon(painterResource(R.drawable.hugeicons_plus_sign), null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New session")
            }
        }
    }
}
