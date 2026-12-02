package com.oryn.terminal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.oryn.terminal.ui.motion.klyroPressScale
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.IconButton

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroCounts
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.oryn.terminal.workspace.KlyroWorkspaceDirectory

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
    onAssignCurrentTab: (String) -> Unit,
    onSwitchTab: (Long) -> Unit,
    onRenameTab: (Long, String) -> Unit = { _, _ -> },
    onCloseTab: (Long) -> Unit = {},
    onSetStartDirectory: ((String, String) -> Boolean)? = null,
    onOpenTerminal: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val c = LocalKlyroColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var editingDirectory by rememberSaveable { mutableStateOf(false) }
    var renameSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var closeSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var sessionMenuId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorText by rememberSaveable { mutableStateOf("") }
    var editorError by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastAssignedWorkspaceId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(tabs) {
        if (renameSessionId != null && tabs.none { it.first == renameSessionId }) renameSessionId = null
        if (closeSessionId != null && tabs.none { it.first == closeSessionId }) closeSessionId = null
        if (sessionMenuId != null && tabs.none { it.first == sessionMenuId }) sessionMenuId = null
    }
    // Menus can outlive their backing workspace after a deletion.
    LaunchedEffect(entries, menuId) {
        if (menuId != null && entries.none { it.id == menuId }) menuId = null
    }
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
    val motionEnabled = rememberHomeMotionEnabled()
    // Measured overflow, not row count, controls scrolling.
    val workspaceScroll = rememberScrollState()
    val editorFocus = remember { FocusRequester() }
    val editorBringIntoView = remember { BringIntoViewRequester() }
    val sessionCounts = remember(tabs, tabWorkspaces) {
        tabs.groupingBy { tabWorkspaces[it.first] ?: KlyroWorkspaceCatalog.GENERAL }.eachCount()
    }
    LaunchedEffect(selectedId) { workspaceScroll.scrollTo(0) }
    fun editProject(id: String, title: String) {
        editingDirectory = false
        editorId = id
        editorText = title
        editorError = null
        menuId = null
    }

    KlyroModalTheme {
        KlyroSheet(onDismissRequest = onDismiss,
            dismissEnabled = editorId == null && deletingId == null && menuId == null &&
                sessionMenuId == null && renameSessionId == null && closeSessionId == null) {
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
                        enabled = editorId == null && entries.size < KlyroWorkspaceCatalog.MAX_PROJECTS,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                            val tint = if (editorId == null &&
                                entries.size < KlyroWorkspaceCatalog.MAX_PROJECTS)
                                c.accent else c.muted
                            Icon(painterResource(R.drawable.hugeicons_plus_sign),
                                contentDescription = null, tint = tint,
                                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                            Text("New", color = tint)
                        }
                    }
                }
                if (editorId == null && (onOpenTerminal != null || onSetStartDirectory != null)) {
                    Text(
                        if (selected.startDirectory.isEmpty()) "Start in Home" else "Start in ~/${selected.startDirectory}",
                        style = MaterialTheme.typography.bodySmall, color = c.muted,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onOpenTerminal != null) {
                            Button(onClick = { onOpenTerminal(); onDismiss() }) { Text("Open terminal here") }
                        }
                        if (selected.startDirectory.isNotEmpty()) {
                            TextButton(onClick = {
                                val command = "cd -- \"\$HOME\"/" + KlyroRoutineCatalog.quote(selected.startDirectory)
                                copyKlyroText(context, "Klyro workspace command", command, "Folder command copied")
                            }) { Text("Copy cd command") }
                        }
                    }
                }
                // Fixed heading/New action; all varying content scrolls independently.
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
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
                                    .clickable(interactionSource = pressSource,
                                        indication = androidx.compose.foundation.LocalIndication.current,
                                        role = Role.RadioButton,
                                        onClickLabel = "Select workspace " + entry.name) {
                                        onSelectProject(entry.id)
                                    }.semantics { this.selected = active }.klyroPressScale(pressed),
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
                                        entry.name, modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.foreground,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (count == 1) "1 session" else count.toString() + " sessions",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.muted
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier.size(KlyroUiMetrics.minTouch),
                                contentAlignment = Alignment.Center
                            ) {
                                if (entry.id != KlyroWorkspaceCatalog.GENERAL) {
                                    TextButton(onClick = { menuId = entry.id },
                                        modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                            .semantics {
                                                contentDescription = "Options for " + entry.name
                                            },
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                    ) {
                                        Icon(painterResource(R.drawable.hugeicons_more_vertical),
                                            contentDescription = null, tint = c.foreground,
                                            modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                                    }
                                    DropdownMenu(
                                        expanded = menuId == entry.id,
                                        onDismissRequest = { menuId = null },
                                        containerColor = c.sheet,
                                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                    ) {
                                        KlyroMenuItem("Rename", R.drawable.hugeicons_pen_01) {
                                            editProject(entry.id, entry.name)
                                        }
                                        if (onSetStartDirectory != null) {
                                            KlyroMenuItem("Start folder", R.drawable.hugeicons_folder_01) {
                                                editProject(entry.id, KlyroWorkspaceDirectory.editorText(entry.startDirectory))
                                                editingDirectory = true
                                            }
                                        }
                                        KlyroMenuItem(
                                            "Delete", R.drawable.hugeicons_trash,
                                            onClick = { menuId = null; deletingId = entry.id },
                                            destructive = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }

                if (editorId != null) {
                    val keyboard = LocalSoftwareKeyboardController.current
                    val editing = !editorId.isNullOrEmpty()
                    val editTarget = entries.firstOrNull { it.id == editorId }
                    val canSaveName = editorText.trim().isNotEmpty() && KlyroWorkspaceCatalog.cleanName(editorText).isNotEmpty() &&
                        (!editing || (editTarget != null &&
                            KlyroWorkspaceCatalog.cleanName(editorText) != editTarget.name))
                    val canSave = if (editingDirectory) editTarget != null else canSaveName
                    fun saveWorkspaceEdit() {
                        if (!canSave || editorId == null) return
                        val saved = if (editingDirectory) {
                            editTarget != null && onSetStartDirectory?.invoke(editTarget.id, editorText) == true
                        } else if (editing) {
                            editTarget != null && onRenameProject(editTarget.id, editorText)
                        } else onCreateProject(editorText)
                        if (saved) {
                            keyboard?.hide()
                            editorId = null
                            editorError = null
                        } else {
                            val requested = KlyroWorkspaceCatalog.cleanName(editorText)
                            editorError = if (editingDirectory && KlyroWorkspaceDirectory.relativePath(editorText) == null)
                                "Enter a folder under Home without parent directory steps."
                            else if (!editingDirectory && entries.any {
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
                            Text(if (editingDirectory) "Start folder" else if (editing) "Rename workspace" else "New workspace",
                                fontWeight = FontWeight.SemiBold, color = c.foreground)
                            OutlinedTextField(
                                value = editorText,
                                onValueChange = {
                                    if (!editingDirectory) editorText = KlyroWorkspaceCatalog.limitDraftName(it)
                                    else if (it.length <= KlyroWorkspaceDirectory.MAX_CHARS) editorText = it
                                    editorError = null
                                },
                                label = { Text(if (editingDirectory) "Folder under ~" else "Workspace name") },
                                singleLine = true,
                                isError = editorError != null,
                                supportingText = {
                                    Text(if (editingDirectory) "Example: projects/my-app. Leave blank for Home."
                                        else KlyroCounts.remainingCharacters(
                                        KlyroWorkspaceCatalog.MAX_NAME_CHARS -
                                            editorText.codePointCount(0, editorText.length)
                                    ))
                                },
                                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(editorBringIntoView).focusRequester(editorFocus),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { if (canSave) saveWorkspaceEdit() }),
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                            )
                            LaunchedEffect(editorId) {
                                editorFocus.requestFocus()
                                keyboard?.show()
                                editorBringIntoView.bringIntoView()
                            }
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
                }
                if (projectTabs.isEmpty()) {
                    Text("No sessions yet.",
                        modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceSm),
                        color = c.muted, style = MaterialTheme.typography.bodySmall)
                } else {
                    projectTabs.forEach { (id, name) ->
                        val current = id == activeTabId
                        Surface(
                            modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                .clickable(
                                    enabled = !current,
                                    role = Role.Button,
                                    onClickLabel = "Switch to " + name
                                ) {
                                    onSwitchTab(id)
                                    onDismiss()
                                },
                            color = c.tile,
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = KlyroUiMetrics.spaceMd, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                            ) {
                                Icon(
                                    painterResource(R.drawable.hugeicons_terminal),
                                    contentDescription = null,
                                    tint = if (current) c.accent else c.muted,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                )
                                Text(name.ifBlank { "Session" },
                                    modifier = Modifier.weight(1f), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, color = c.foreground)
                                if (current) {
                                    Text("Current", color = c.accent,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                Box {
                                    IconButton(
                                        onClick = { sessionMenuId = id },
                                        modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.hugeicons_more_vertical),
                                            contentDescription = "Session actions for " +
                                                name.ifBlank { "Session" },
                                            tint = c.muted,
                                            modifier = Modifier.size(KlyroUiMetrics.glyphMedium)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = sessionMenuId == id,
                                        onDismissRequest = { sessionMenuId = null },
                                        containerColor = c.sheet,
                                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                    ) {
                                        KlyroMenuItem("Rename", R.drawable.hugeicons_pen_01) {
                                            sessionMenuId = null
                                            renameSessionId = id
                                        }
                                        KlyroMenuItem(
                                            "Close session",
                                            R.drawable.hugeicons_cancel_circle,
                                            destructive = true
                                        ) {
                                            sessionMenuId = null
                                            closeSessionId = id
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (lastAssignedWorkspaceId == selected.id) {
                    if (activeTabId != null && tabWorkspaces[activeTabId] == selected.id) {
                        KlyroInlineNotice("Current terminal moved to ${selected.name}.")
                    } else {
                        KlyroInlineNotice("The current terminal did not move. Try again.",
                            isError = true)
                    }
                }
                if (activeTabId != null &&
                    (tabWorkspaces[activeTabId] ?: KlyroWorkspaceCatalog.GENERAL) != selected.id
                ) {
                    TextButton(
                        onClick = {
                            onAssignCurrentTab(selected.id)
                            lastAssignedWorkspaceId = selected.id
                        },
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Move current session here") }
                }
                }
            }
        }

        renameSessionId?.let { id ->
            tabs.firstOrNull { it.first == id }?.let { (_, name) ->
                KlyroRenameSessionDialog(name = name, onSave = { onRenameTab(id, it); renameSessionId = null },
                    onDismiss = { renameSessionId = null })
            }
        }
        closeSessionId?.let { id ->
            val target = tabs.firstOrNull { it.first == id }
            if (target != null) KlyroCloseSessionDialog(
                sessionName = target.second,
                sessionRunning = id !in finishedTabIds,
                onDismiss = { closeSessionId = null },
                onConfirm = { onCloseTab(id); closeSessionId = null }
            )
        }

        deletingId?.let { id ->
            var deleteFailed by remember(id) { mutableStateOf(false) }
            val target = entries.firstOrNull {
                it.id == id && it.id != KlyroWorkspaceCatalog.GENERAL
            }
            val name = target?.name ?: "workspace"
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
