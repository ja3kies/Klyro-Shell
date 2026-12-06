package com.oryn.terminal.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.oryn.terminal.ui.motion.klyroPressScale
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.IconButton

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.focusable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroCounts
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import kotlin.math.sin

/** A workspace groups live PTYs but does not claim to restore dead processes. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun KlyroWorkspaceSheet(
    entries: List<KlyroWorkspaceCatalog.Entry>,
    selectedId: String,
    tabs: List<Pair<Long, String>>,
    finishedTabIds: Set<Long> = emptySet(),
    tabWorkspaces: Map<Long, String>,
    activeTabId: Long?,
    onSelectProject: (String) -> Unit,
    onCreateProject: (String) -> Boolean,
    onRenameProject: (String, String) -> Boolean,
    onDeleteProject: (String) -> Boolean,
    onAssignCurrentTab: (Long, String) -> Boolean,
    onSwitchTab: (Long) -> Unit,
    onRenameTab: (Long, String) -> Unit = { _, _ -> },
    @Suppress("UNUSED_PARAMETER") onCloseTab: (Long) -> Unit = {},
    onReorderWorkspaceSessions: (String, List<Long>) -> Boolean = { _, _ -> false },
    onCloseWorkspaceSessions: (String, List<Long>) -> Boolean = { _, _ -> false },
    onDismiss: () -> Unit
) {
    val c = LocalKlyroColors.current
    var renameSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorText by rememberSaveable { mutableStateOf("") }
    var editorError by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var assignmentSucceeded by remember(selectedId, activeTabId) { mutableStateOf<Boolean?>(null) }
    // An explicit Save/Cancel ends editing; external dismissal cannot discard the draft.
    val selected = entries.firstOrNull { it.id == selectedId } ?: entries.firstOrNull()
    if (selected == null) {
        KlyroModalTheme {
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = c.sheet,
                title = { Text("Workspaces unavailable") },
                text = { Text("The workspace list is empty. Reopen this page after the workspace catalog loads.") },
                confirmButton = {
                    TextButton(onClick = onDismiss,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Close") }
                }
            )
        }
        return
    }
    val projectTabs = tabs.filter {
        (tabWorkspaces[it.first] ?: KlyroWorkspaceCatalog.GENERAL) == selected.id
    }
    val projectTabIds = projectTabs.map { it.first }
    val projectTabsById = projectTabs.toMap()
    var sessionMode by rememberSaveable(selected.id) { mutableStateOf(WorkspaceSessionMode.Browse) }
    var sessionModeWorkspace by rememberSaveable(selected.id) { mutableStateOf<String?>(null) }
    var orderAtEditStart by rememberSaveable(selected.id) { mutableStateOf(longArrayOf()) }
    var draftOrder by rememberSaveable(selected.id) { mutableStateOf(longArrayOf()) }
    var closeSelection by rememberSaveable(selected.id) { mutableStateOf(longArrayOf()) }
    var closeReview by rememberSaveable(selected.id) { mutableStateOf<LongArray?>(null) }
    var reviewHadLiveSessions by rememberSaveable(selected.id) { mutableStateOf(false) }
    var reviewHadFinishedSessions by rememberSaveable(selected.id) { mutableStateOf(false) }
    var sessionError by rememberSaveable(selected.id) { mutableStateOf<String?>(null) }
    val isEditingSessions = sessionModeWorkspace == selected.id && sessionMode == WorkspaceSessionMode.Reorder
    val isSelectingToClose = sessionModeWorkspace == selected.id && sessionMode == WorkspaceSessionMode.Close
    val sessionModeActive = isEditingSessions || isSelectingToClose
    val canChangeSessionMode = editorId == null && deletingId == null
    val orderChangedExternally = isEditingSessions && orderAtEditStart.toList() != projectTabIds
    val orderedTabs = if (isEditingSessions && !orderChangedExternally) {
        draftOrder.asIterable().mapNotNull { id -> projectTabsById[id]?.let { id to it } }
    } else projectTabs
    val renameTarget = renameSessionId?.takeIf { isEditingSessions && it in projectTabIds }
    LaunchedEffect(renameTarget, renameSessionId) {
        if (renameTarget == null) renameSessionId = null
    }
    val selectedToClose = projectTabIds.filter { it in closeSelection }
    var drag by remember(selected.id) { mutableStateOf<WorkspaceSessionDrag?>(null) }
    var scrollBounds by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current
    val sessionGapPx = with(density) { KlyroUiMetrics.spaceMd.toPx() }
    val edgeZonePx = with(density) { 44.dp.toPx() }
    val view = LocalView.current
    fun clearSessionMode() {
        sessionMode = WorkspaceSessionMode.Browse
        sessionModeWorkspace = null
        orderAtEditStart = longArrayOf()
        draftOrder = longArrayOf()
        closeSelection = longArrayOf()
        closeReview = null
        renameSessionId = null
        sessionError = null
        drag = null
    }
    fun saveSessionOrder() {
        if (orderChangedExternally || drag != null) return
        if (draftOrder.contentEquals(orderAtEditStart) ||
            onReorderWorkspaceSessions(selected.id, draftOrder.toList())
        ) {
            clearSessionMode()
        } else {
            sessionError = "Could not save this order. Review the sessions and try again."
        }
    }
    fun moveSession(id: Long, target: Int): Boolean {
        if (orderChangedExternally) return false
        val newOrder = KlyroWorkspaceOrder.move(draftOrder, id, target)
        if (newOrder === draftOrder) return false
        draftOrder = newOrder
        sessionError = null
        return true
    }
    fun moveDraggedSession(pointerDelta: Float, scrollDelta: Float = 0f) {
        val active = drag ?: return
        val distance = (active.distance + pointerDelta + scrollDelta).coerceIn(
            -(active.startIndex + .5f) * active.pitch,
            (draftOrder.lastIndex - active.startIndex + .5f) * active.pitch
        )
        drag = active.copy(distance = distance, pointerY = active.pointerY + pointerDelta)
        if (moveSession(active.id, KlyroWorkspaceOrder.dragTarget(active.startIndex, distance,
                active.pitch, draftOrder.size))) {
            // A tick acknowledges a new slot, not grabbing the handle or moving within one slot.
            // Deliberately use the platform setting and do not request any visual feedback.
            val tick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            else HapticFeedbackConstants.CLOCK_TICK
            view.performHapticFeedback(tick)
        }
    }
    val motionEnabled = rememberHomeMotionEnabled()
    // Restore the staggered launcher-style card motion from 1b4cca2c, not the
    // earlier synchronized oscillation. One shared clock runs only while visible in Edit.
    val editPhase = if (projectTabs.isNotEmpty() && isEditingSessions && !orderChangedExternally &&
        motionEnabled && renameSessionId == null && canChangeSessionMode
    ) {
        rememberInfiniteTransition(label = "Session editing").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "Edit phase"
        )
    } else null
    // Measured overflow, not row count, controls scrolling.
    val workspaceScroll = rememberScrollState()
    LaunchedEffect(drag?.id, orderChangedExternally) {
        if (orderChangedExternally) {
            drag = null
            return@LaunchedEffect
        }
        while (drag != null) {
            withFrameNanos { }
            val active = drag ?: break
            if (scrollBounds.height <= edgeZonePx * 2f) continue
            val top = (scrollBounds.top + edgeZonePx - active.pointerY).coerceIn(0f, edgeZonePx)
            val bottom = (active.pointerY - scrollBounds.bottom + edgeZonePx).coerceIn(0f, edgeZonePx)
            val speed = (bottom - top) * .17f
            if (speed != 0f) {
                val consumed = workspaceScroll.scrollBy(speed)
                if (drag?.id == active.id && consumed != 0f) moveDraggedSession(0f, consumed)
            }
        }
    }
    val editorFocus = remember { FocusRequester() }
    val editorBringIntoView = remember { BringIntoViewRequester() }
    val sessionCounts = remember(tabs, tabWorkspaces) {
        tabs.groupingBy { tabWorkspaces[it.first] ?: KlyroWorkspaceCatalog.GENERAL }.eachCount()
    }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(selectedId) { workspaceScroll.scrollTo(0) }
    LaunchedEffect(editorId) {
        if (editorId != null) {
            withFrameNanos { }
            editorFocus.requestFocus()
            keyboard?.show()
            editorBringIntoView.bringIntoView()
        }
    }
    fun editProject(id: String, title: String) {
        editorId = id
        editorText = title
        editorError = null
    }

    KlyroModalTheme {
        KlyroSheet(onDismissRequest = onDismiss,
            dismissEnabled = editorId == null && deletingId == null &&
                !sessionModeActive && renameSessionId == null) {
            Column(
                Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth)
                    .fillMaxWidth().heightIn(max = KlyroUiMetrics.sheetContentMax)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = KlyroUiMetrics.sheetGutter)
                    .padding(bottom = KlyroUiMetrics.spaceXl),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KlyroSheetTitle("Workspaces", modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { editProject("", "") },
                        enabled = editorId == null && entries.size < KlyroWorkspaceCatalog.MAX_PROJECTS &&
                            !sessionModeActive,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                            val tint = if (editorId == null && !sessionModeActive &&
                                entries.size < KlyroWorkspaceCatalog.MAX_PROJECTS)
                                c.accent else c.muted
                            Icon(painterResource(R.drawable.hugeicons_plus_sign),
                                contentDescription = null, tint = tint,
                                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                            Text("New", color = tint)
                        }
                    }
                }
                // Fixed heading/New action; all varying content scrolls independently.
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
                        .onGloballyPositioned { scrollBounds = it.boundsInRoot() }
                        .verticalScroll(workspaceScroll),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                ) {
                if (entries.size >= KlyroWorkspaceCatalog.MAX_PROJECTS) {
                    Text(
                        "Workspace limit reached. Remove an unused workspace to add another.",
                        color = c.muted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)) {
                entries.forEach { entry ->
                    val count = sessionCounts[entry.id] ?: 0
                    val active = entry.id == selected.id
                    val customWorkspace = entry.id != KlyroWorkspaceCatalog.GENERAL
                    val canEdit = customWorkspace && editorId == null && deletingId == null && !sessionModeActive
                    val cardColor by animateColorAsState(if (active) androidx.compose.ui.graphics.lerp(c.tile, c.accent, .11f) else c.tile,
                        if (motionEnabled) tween(200) else snap(), label = "workspace-selection")
                    val pressSource = remember(entry.id) { MutableInteractionSource() }
                    val pressed by pressSource.collectIsPressedAsState()
                    Surface(
                        color = cardColor,
                        border = if (active) BorderStroke(KlyroUiMetrics.selectedBorder,
                            c.accent.copy(alpha = .68f)) else null,
                        shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = KlyroUiMetrics.workspaceRow),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f)
                                    .heightIn(min = KlyroUiMetrics.workspaceRow)
                                    .combinedClickable(enabled = !sessionModeActive, interactionSource = pressSource,
                                        indication = androidx.compose.foundation.LocalIndication.current,
                                        role = Role.RadioButton,
                                        onClickLabel = "Select workspace " + entry.displayName,
                                        onLongClickLabel = if (canEdit) "Edit " + entry.displayName else null,
                                        onLongClick = if (canEdit) {
                                            { editProject(entry.id, entry.name) }
                                        } else null,
                                        onClick = { onSelectProject(entry.id) }
                                    ).semantics { this.selected = active }.klyroPressScale(pressed),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(KlyroUiMetrics.minTouch),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painterResource(R.drawable.hugeicons_folder_01),
                                        contentDescription = null,
                                        tint = if (active) c.accent else c.muted,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        entry.displayName, modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.foreground,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (entry.projectPath != null) {
                                            pluralStringResource(R.plurals.workspace_project_sessions, count, count)
                                        } else if (count == 1) "1 session" else count.toString() + " sessions",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.muted
                                    )
                                }
                            }
                            // Protected product behavior: direct Edit and Delete actions
                            // for every custom workspace; General cannot be modified.
                            if (entry.id != KlyroWorkspaceCatalog.GENERAL) {
                                IconButton(
                                    onClick = { editProject(entry.id, entry.name) },
                                    enabled = canEdit,
                                    modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                ) {
                                    Icon(painterResource(R.drawable.hugeicons_pen_01),
                                        contentDescription = "Edit " + entry.displayName,
                                        tint = c.foreground,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                                }
                                IconButton(
                                    onClick = { deletingId = entry.id },
                                    enabled = canEdit,
                                    modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                ) {
                                    Icon(painterResource(R.drawable.hugeicons_trash),
                                        contentDescription = "Delete " + entry.displayName,
                                        tint = c.danger,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                                }
                            }
                        }
                    }
                }
                }

                if (editorId != null) {
                    val editing = !editorId.isNullOrEmpty()
                    val editTarget = entries.firstOrNull { it.id == editorId }
                    val canSave = editorText.trim().isNotEmpty() && KlyroWorkspaceCatalog.cleanName(editorText).isNotEmpty() &&
                        (!editing || (editTarget != null &&
                            KlyroWorkspaceCatalog.cleanName(editorText) != editTarget.name))
                    fun saveWorkspaceEdit() {
                        if (!canSave || editorId == null) return
                        val saved = if (editing) {
                            editTarget != null && onRenameProject(editTarget.id, editorText)
                        } else onCreateProject(editorText)
                        if (saved) {
                            keyboard?.hide()
                            editorId = null
                            editorError = null
                        } else {
                            val requested = KlyroWorkspaceCatalog.cleanName(editorText)
                            editorError = if (entries.any {
                                    it.id != editTarget?.id && KlyroWorkspaceCatalog.cleanName(it.name) == requested
                                }) "A workspace with this name already exists."
                            else "Workspace could not be saved. Try again."
                        }
                    }
                    Surface(color = c.tile,
                        shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner)) {
                        Column(
                            Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceMd),
                            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                        ) {
                            KlyroInlineNotice("Save or Cancel this edit before closing Workspaces.")
                            Text(if (editing) "Rename workspace" else "New workspace",
                                fontWeight = FontWeight.SemiBold, color = c.foreground)
                            OutlinedTextField(
                                value = editorText,
                                onValueChange = {
                                    editorText = KlyroWorkspaceCatalog.limitDraftName(it)
                                    editorError = null
                                },
                                label = { Text("Workspace name") },
                                placeholder = { Text("projects/Oryn") },
                                singleLine = true,
                                isError = editorError != null,
                                supportingText = {
                                    Column {
                                        Text(stringResource(R.string.workspace_folder_hint))
                                        Text(KlyroCounts.remainingCharacters(
                                            KlyroWorkspaceCatalog.MAX_NAME_CHARS -
                                                editorText.codePointCount(0, editorText.length)
                                        ))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(editorBringIntoView).focusRequester(editorFocus),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { if (canSave) saveWorkspaceEdit() }),
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                            )
                            if (editing && editTarget == null) {
                                Text("Workspace no longer exists. Cancel this edit.",
                                    color = c.danger,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            if (editorError != null) Text(editorError!!,
                                color = c.danger, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    keyboard?.hide()
                                    editorId = null
                                    editorError = null
                                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
                                Button(
                                    enabled = canSave,
                                    onClick = { saveWorkspaceEdit() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.accent, contentColor = c.onAccent
                                    ), shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                ) { Text("Save") }
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sessions", fontWeight = FontWeight.SemiBold,
                        color = c.foreground, style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f).semantics { heading() })
                    if (!sessionModeActive) {
                        TextButton(
                            onClick = {
                                orderAtEditStart = projectTabIds.toLongArray()
                                draftOrder = projectTabIds.toLongArray()
                                sessionModeWorkspace = selected.id
                                sessionMode = WorkspaceSessionMode.Reorder
                            },
                            enabled = projectTabIds.isNotEmpty() && canChangeSessionMode,
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) { Text(stringResource(R.string.workspace_session_edit)) }
                        TextButton(
                            onClick = {
                                closeSelection = longArrayOf()
                                closeReview = null
                                sessionModeWorkspace = selected.id
                                sessionMode = WorkspaceSessionMode.Close
                            },
                            enabled = projectTabIds.isNotEmpty() && canChangeSessionMode,
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) { Text("Close", color = if (projectTabIds.isNotEmpty() && canChangeSessionMode)
                            c.danger else c.muted) }
                    } else {
                        TextButton(
                            onClick = { clearSessionMode() },
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) { Text(stringResource(R.string.workspace_session_cancel)) }
                        if (isEditingSessions) {
                            TextButton(
                                onClick = { saveSessionOrder() },
                                enabled = !orderChangedExternally && drag == null,
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                            ) { Text(stringResource(R.string.workspace_session_done)) }
                        }
                    }
                }
                if (isEditingSessions && orderChangedExternally) {
                    KlyroInlineNotice("The session list changed. Cancel and reopen Edit to start again.", isError = true)
                } else if (isEditingSessions) {
                    Text("Hold a handle, then drag to reorder. Done saves the order.", color = c.muted,
                        style = MaterialTheme.typography.bodySmall)
                }
                if (isSelectingToClose && projectTabIds.isNotEmpty()) {
                    val allSelected = selectedToClose.size == projectTabIds.size
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedToClose.size} selected", color = c.muted,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                        TextButton(
                            onClick = {
                                closeSelection = if (allSelected) longArrayOf() else projectTabIds.toLongArray()
                                sessionError = null
                            },
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) { Text(if (allSelected) "Deselect all" else "Select all") }
                    }
                }
                if (orderedTabs.isEmpty()) {
                    Text("No sessions yet.",
                        modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceSm),
                        color = c.muted, style = MaterialTheme.typography.bodySmall)
                } else {
                    orderedTabs.forEachIndexed { index, (id, name) ->
                        key(id) {
                            val current = id == activeTabId
                            val sessionName = name.ifBlank { "Session" }
                            val checked = id in selectedToClose
                            val dragging = drag?.id == id
                            var rowHeightPx by remember { mutableStateOf(0) }
                            var handleTopPx by remember { mutableStateOf(0f) }
                            val canDrag = !orderChangedExternally && orderedTabs.size > 1
                            val rowAction = when {
                                isSelectingToClose -> Modifier.toggleable(
                                    value = checked, role = Role.Checkbox,
                                    onValueChange = { select ->
                                        closeSelection = if (select) (selectedToClose + id).toLongArray()
                                            else (selectedToClose - id).toLongArray()
                                        sessionError = null
                                    }
                                )
                                !sessionModeActive && !current -> Modifier.clickable(
                                    enabled = canChangeSessionMode, role = Role.Button,
                                    onClickLabel = "Switch to " + sessionName,
                                    onClick = { onSwitchTab(id); onDismiss() }
                                )
                                else -> Modifier
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                    .onSizeChanged { rowHeightPx = it.height }
                                    .zIndex(if (dragging) 1f else 0f)
                                    .graphicsLayer {
                                        val active = drag?.takeIf { it.id == id }
                                        val phase = editPhase?.value
                                        if (active != null) {
                                            rotationZ = 0f
                                            translationY = active.distance - (index - active.startIndex) * active.pitch
                                        } else if (phase == null) {
                                            rotationZ = 0f
                                            translationY = 0f
                                        } else {
                                            val offset = (id % 17) / 17.0
                                            rotationZ = (0.65 * sin(2 * Math.PI * (phase * 5 + offset))).toFloat()
                                            translationY = (sin(2 * Math.PI * (phase * 7 + offset * 2))).toFloat().dp.toPx()
                                        }
                                    },
                                color = if (dragging) c.sheet else c.tile,
                                border = if (dragging) BorderStroke(1.dp, c.accent.copy(alpha = .52f)) else null,
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                            ) {
                                Row(
                                    modifier = rowAction.padding(start = KlyroUiMetrics.spaceMd, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSelectingToClose) {
                                        Checkbox(checked = checked, onCheckedChange = null)
                                    } else {
                                        Icon(
                                            painterResource(R.drawable.hugeicons_terminal),
                                            contentDescription = null, tint = if (current) c.accent else c.muted,
                                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                        )
                                    }
                                    Text(sessionName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = c.foreground,
                                        modifier = Modifier.weight(1f).padding(horizontal = KlyroUiMetrics.spaceSm))
                                    if (current && !isEditingSessions) {
                                        Text("Current", color = c.accent,
                                            style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    if (isEditingSessions) {
                                        val reorderLabel = stringResource(R.string.workspace_session_reorder, sessionName)
                                        val positionLabel = stringResource(
                                            R.string.workspace_session_position, index + 1, orderedTabs.size
                                        )
                                        val moveUpLabel = stringResource(R.string.workspace_session_move_up)
                                        val moveDownLabel = stringResource(R.string.workspace_session_move_down)
                                        IconButton(
                                            onClick = { renameSessionId = id },
                                            enabled = !orderChangedExternally,
                                            modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                        ) {
                                            Icon(painterResource(R.drawable.hugeicons_pen_01),
                                                contentDescription = stringResource(R.string.workspace_session_rename, sessionName),
                                                modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                                        }
                                        Box(
                                            modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                                .onGloballyPositioned { handleTopPx = it.positionInRoot().y }
                                                .then(if (canDrag) Modifier.pointerInput(id, selected.id, sessionGapPx) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = { touch ->
                                                            val from = draftOrder.indexOf(id)
                                                            if (from >= 0 && rowHeightPx > 0) {
                                                                drag = WorkspaceSessionDrag(id, from,
                                                                    rowHeightPx + sessionGapPx,
                                                                    handleTopPx + touch.y, draftOrder)
                                                            }
                                                        },
                                                        onDragEnd = { if (drag?.id == id) drag = null },
                                                        onDragCancel = {
                                                            val active = drag
                                                            if (active?.id == id) {
                                                                if (active.initialOrder.size == draftOrder.size)
                                                                    draftOrder = active.initialOrder
                                                                drag = null
                                                            }
                                                        },
                                                        onDrag = { change, amount ->
                                                            if (drag?.id == id) {
                                                                change.consume()
                                                                moveDraggedSession(amount.y)
                                                            }
                                                        }
                                                    )
                                                } else Modifier)
                                                .focusable(enabled = canDrag)
                                                .semantics {
                                                    contentDescription = reorderLabel
                                                    stateDescription = positionLabel
                                                    customActions = if (!canDrag) emptyList() else buildList {
                                                        if (index > 0) add(CustomAccessibilityAction(moveUpLabel) {
                                                            drag == null && moveSession(id, draftOrder.indexOf(id) - 1)
                                                        })
                                                        if (index < orderedTabs.lastIndex) add(CustomAccessibilityAction(moveDownLabel) {
                                                            drag == null && moveSession(id, draftOrder.indexOf(id) + 1)
                                                        })
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(painterResource(R.drawable.hugeicons_drag_drop_vertical),
                                                contentDescription = null,
                                                tint = if (dragging) c.accent else c.muted.copy(alpha = if (canDrag) 1f else .45f),
                                                modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                sessionError?.let { KlyroInlineNotice(it, isError = true) }
                if (isSelectingToClose) {
                    Button(
                        onClick = {
                            closeReview = selectedToClose.toLongArray()
                            reviewHadLiveSessions = selectedToClose.any { it !in finishedTabIds }
                            reviewHadFinishedSessions = selectedToClose.any { it in finishedTabIds }
                        },
                        enabled = selectedToClose.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Close selected") }
                }
                assignmentSucceeded?.let { succeeded ->
                    if (succeeded) {
                        KlyroInlineNotice("Current terminal moved to ${selected.displayName}.")
                    } else {
                        KlyroInlineNotice("Session or workspace changed. Try again.", isError = true)
                    }
                }
                val expectedTabId = activeTabId
                if (!sessionModeActive && expectedTabId != null &&
                    (tabWorkspaces[expectedTabId] ?: KlyroWorkspaceCatalog.GENERAL) != selected.id
                ) {
                    TextButton(
                        onClick = {
                            assignmentSucceeded = onAssignCurrentTab(expectedTabId, selected.id)
                        },
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Move current session here") }
                }
                }
            }
        }

        renameTarget?.let { id ->
            projectTabsById[id]?.let { name ->
                KlyroRenameSessionDialog(
                    name = name,
                    onSave = { value ->
                        if (id in projectTabIds) onRenameTab(id, value)
                        renameSessionId = null
                    },
                    onDismiss = { renameSessionId = null }
                )
            }
        }
        closeReview?.takeIf { isSelectingToClose }?.let { reviewed ->
            val canConfirm = reviewed.isNotEmpty() && reviewed.all { it in projectTabIds }
            val count = reviewed.size
            AlertDialog(
                onDismissRequest = { closeReview = null },
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = c.sheet,
                title = { Text(if (count == 1) "Close 1 session?" else "Close $count sessions?") },
                text = {
                    Text(when {
                        !canConfirm -> "The selection changed. Go back and review the sessions again."
                        reviewHadLiveSessions && reviewHadFinishedSessions ->
                            "Running shells and child commands will stop. Retained output from finished sessions will be discarded. Other sessions remain open."
                        reviewHadLiveSessions ->
                            "This stops the selected shells and any running child commands. Other sessions remain open."
                        else ->
                            "The selected shells have already exited. Closing removes retained output. Other sessions remain open."
                    })
                },
                confirmButton = {
                    TextButton(
                        enabled = canConfirm,
                        onClick = {
                            if (canConfirm && onCloseWorkspaceSessions(selected.id, reviewed.toList())) {
                                clearSessionMode()
                            } else {
                                closeReview = null
                                sessionError = "Could not close the selection. Review the sessions and try again."
                            }
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Confirm close", color = c.danger) }
                },
                dismissButton = {
                    TextButton(onClick = { closeReview = null },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Keep sessions") }
                }
            )
        }

        deletingId?.let { id ->
            var deleteFailed by remember(id) { mutableStateOf(false) }
            val target = entries.firstOrNull {
                it.id == id && it.id != KlyroWorkspaceCatalog.GENERAL
            }
            val name = target?.displayName ?: "workspace"
            AlertDialog(
                onDismissRequest = { deletingId = null },
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = c.sheet,
                title = { Text("Delete " + name + "?") },
                text = {
                    Text(if (target == null) "Workspace no longer available. Cancel this action."
                        else if (deleteFailed) "Workspace update failed. Check it is still listed before retrying."
                        else "Its sessions return to General. Workspace-only pinned commands are removed. No shell or files are deleted.",
                        modifier = if (deleteFailed) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            else Modifier)
                },
                confirmButton = {
                    TextButton(
                        enabled = target != null,
                        onClick = {
                            if (target != null) {
                                if (onDeleteProject(id)) deletingId = null else deleteFailed = true
                            }
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Text("Delete", color = c.danger)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingId = null },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
                }
            )
        }
    }
}

private data class WorkspaceSessionDrag(
    val id: Long,
    val startIndex: Int,
    val pitch: Float,
    val pointerY: Float,
    val initialOrder: LongArray,
    val distance: Float = 0f
)

private enum class WorkspaceSessionMode { Browse, Reorder, Close }
