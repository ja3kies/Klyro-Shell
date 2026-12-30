package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import com.oryn.terminal.core.KlyroTextLimit
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.oryn.terminal.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal class KlyroPinnedCommandStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences("klyro_pinned_commands", Context.MODE_PRIVATE))
    private var loadedRaw: String? = null
    var readFailed by mutableStateOf(false)
        private set
    var commands by mutableStateOf(read())
        private set

    fun reload() { commands = read() }

    private fun read(): List<KlyroPinnedCommand> = runCatching {
        val raw = preferences.getString("commands", null)
        val json = JSONArray(raw ?: "[]")
        check(json.length() <= KlyroPinnedCommandPolicy.MAX_STORED)
        val result = (0 until json.length()).map { i ->
            val entry = json.getJSONObject(i)
            val label = entry.get("label") as String
            val command = entry.get("command") as String
            val id = entry.get("id") as String
            val workspace = if (entry.has("workspace")) entry.get("workspace") as String else ""
            val runImmediately = if (entry.has("runImmediately")) entry.get("runImmediately") as Boolean else false
            check(KlyroPinnedCommandPolicy.valid(label, command))
            KlyroPinnedCommand(id, label, command, workspace.takeIf { it.isNotBlank() }, runImmediately)
        }
        check(KlyroPinnedCommandPolicy.fits(result))
        loadedRaw = raw
        result
    }.onSuccess { readFailed = false }.onFailure { readFailed = true }.getOrDefault(emptyList())

    fun save(next: List<KlyroPinnedCommand>): Boolean {
        if (readFailed) return false
        if (runCatching { preferences.getString("commands", null) != loadedRaw }.getOrDefault(true)) {
            reload()
            return false
        }
        if (!KlyroPinnedCommandPolicy.fits(next) || next.any { !KlyroPinnedCommandPolicy.valid(it.label, it.command) }) return false
        val json = JSONArray()
        next.forEach {
            json.put(JSONObject().put("id", it.id).put("label", it.label).put("command", it.command)
                .put("workspace", it.workspaceId ?: "").put("runImmediately", it.runImmediately))
        }
        if (next == commands) return true
        val raw = json.toString()
        if (!preferences.edit().putString("commands", raw).commit()) return false
        loadedRaw = raw
        commands = next.toList()
        return true
    }

    fun removeMissingWorkspaces(existingIds: Set<String>) {
        if (readFailed) return
        val next = commands.filter { it.workspaceId == null || it.workspaceId in existingIds }
        if (next != commands) save(next)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KlyroPinnedCommandBar(
    store: KlyroPinnedCommandStore,
    workspaceId: String,
    workspaceName: String,
    compact: Boolean,
    canExecute: Boolean,
    targetSessionId: Long?,
    splitDock: Boolean = false,
    onExecute: (KlyroPinnedCommand) -> Unit
) {
    val colors = LocalKlyroColors.current
    if (store.readFailed) {
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            KlyroInlineNotice("Saved commands could not be read. They have not been overwritten.", isError = true)
            TextButton(onClick = store::reload,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_retry)) }
        }
        return
    }
    val shown = KlyroPinnedCommandPolicy.visible(store.commands, workspaceId)
    var menuId by remember(workspaceId) { mutableStateOf<String?>(null) }
    var editorOpen by rememberSaveable(workspaceId) { mutableStateOf(false) }
    // Save the identity, not the record: rotation must reopen "Edit" on the
    // same command even though the store is re-read and object identity changes.
    var editingId by rememberSaveable(workspaceId) { mutableStateOf<String?>(null) }
    val editing = editingId?.let { id -> store.commands.firstOrNull { it.id == id } }
    var reorder by remember(workspaceId) { mutableStateOf(false) }
    var remove by remember(workspaceId) { mutableStateOf<KlyroPinnedCommand?>(null) }
    // A run review is a safety gate; rotation must not silently drop it.
    var pendingRunId by rememberSaveable(workspaceId, targetSessionId) { mutableStateOf<String?>(null) }
    val pendingRun = pendingRunId?.let { id -> shown.firstOrNull { it.id == id } }

    fun edit(command: KlyroPinnedCommand?) {
        menuId = null
        editingId = command?.id
        editorOpen = true
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = if (splitDock && (maxWidth < 104.dp || LocalDensity.current.fontScale >= 1.5f)) 1
    else if (compact && maxWidth >= 360.dp && LocalDensity.current.fontScale < 1.3f) 4 else 2
    Column(Modifier.fillMaxWidth().padding(horizontal = if (splitDock) 0.dp else 6.dp,
        vertical = if (splitDock) 0.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (splitDock) 0.dp else 4.dp)) {
        val visibleSlots = (shown.size + if (shown.size < 4) 1 else 0).coerceAtLeast(1)
        repeat((visibleSlots + columns - 1) / columns) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(columns) { col ->
                    val index = row * columns + col
                    val command = shown.getOrNull(index)
                    Box(Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)) {
                        when {
                            command != null -> {
                                val (menuFocus, restoreMenuFocus) = rememberKlyroMenuFocusReturn()
                                Surface(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                        .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
                                        .focusRequester(menuFocus)
                                        .combinedClickable(
                                            role = Role.Button, onClickLabel = if (canExecute) (if (command.runImmediately) "Review and run " else "Insert ") + command.label else "Options for " + command.label,
                                            onLongClickLabel = "Options for " + command.label,
                                            onClick = {
                                                if (!canExecute) menuId = command.id
                                                else if (command.runImmediately) pendingRunId = command.id
                                                else onExecute(command)
                                            },
                                            onLongClick = { menuId = command.id }
                                        ).semantics {
                                            stateDescription = if (menuId == command.id) "Options expanded"
                                            else if (!canExecute) "Terminal unavailable; opens options"
                                            else (if (command.runImmediately) "Review before run" else "Insert only") +
                                                (if (command.workspaceId == null) ", global" else ", workspace")
                                        }.testTag("pinned-command-" + command.id),
                                    // Executable shortcuts are tonal, not primary CTAs.
                                    color = if (splitDock) colors.key.copy(alpha = .46f)
                                        else androidx.compose.ui.graphics.lerp(colors.key, colors.accent, .11f),
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                ) {
                                    Column(Modifier.padding(horizontal = if (splitDock) 4.dp else 8.dp, vertical = if (splitDock) 4.dp else 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center) {
                                        Text(command.label, color = if (canExecute) colors.foreground else colors.muted,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (command.runImmediately) "Review & run" else "Insert",
                                            color = if (command.runImmediately) colors.warningInk else colors.muted,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                KlyroAnchoredMenu(
                                    title = "Options for " + command.label,
                                    expanded = menuId == command.id,
                                    onDismissRequest = { menuId = null; restoreMenuFocus() }
                                ) {
                                    KlyroMenuItem("Edit", R.drawable.hugeicons_pen_01) { edit(command) }
                                    KlyroMenuItem("Delete", R.drawable.hugeicons_trash, destructive = true) {
                                        menuId = null; remove = command
                                    }
                                    KlyroMenuItem("Reorder", R.drawable.hugeicons_drag_drop_vertical, enabled = shown.size > 1) {
                                        menuId = null; reorder = true
                                    }
                                }
                            }
                            index == shown.size -> KlyroSecondaryButton(
                                onClick = { edit(null) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                    .testTag("add-pinned-command")
                                    .semantics { contentDescription = "Add pinned command" },
                                accentAction = true,
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Icon(painterResource(R.drawable.hugeicons_plus_sign), contentDescription = null,
                                    modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(stringResource(R.string.action_add), style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
    }
    KlyroModalTheme {
    if (editorOpen) {
        var label by rememberSaveable(editing?.id) { mutableStateOf(editing?.label.orEmpty()) }
        var command by rememberSaveable(editing?.id) { mutableStateOf(editing?.command.orEmpty()) }
        var global by rememberSaveable(editing?.id) { mutableStateOf(editing != null && editing?.workspaceId == null) }
        var runImmediately by rememberSaveable(editing?.id) { mutableStateOf(editing?.runImmediately ?: false) }
        var error by rememberSaveable(editing?.id) { mutableStateOf<String?>(null) }
        var inputRejected by rememberSaveable(editing?.id) { mutableStateOf(false) }
        val dirty = label != editing?.label.orEmpty() || command != editing?.command.orEmpty() ||
            global != (editing != null && editing?.workspaceId == null) || runImmediately != (editing?.runImmediately ?: false)
        KlyroDialog(onDismissRequest = { if (!dirty) editorOpen = false }, containerColor = colors.sheet,
            title = { Text(if (editing == null) "Pin command" else "Edit command") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(label, { label = KlyroTextLimit.takeCodePoints(it, 40); error = null },
                        shape = KlyroUiMetrics.inputFieldShape,
                        modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.pinned_short_label)) }, singleLine = true,
                        supportingText = { Text("${KlyroTextLimit.codePointCount(label)}/40") })
                    OutlinedTextField(command, { if (it.toByteArray(Charsets.UTF_8).size <= 8192) { command = it; error = null; inputRejected = false } else { inputRejected = true; error = "Command exceeds 8192 UTF-8 bytes." } },
                        shape = KlyroUiMetrics.inputFieldShape,
                        modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.pinned_shell_command)) },
                        isError = inputRejected, minLines = 2, maxLines = 5,
                        supportingText = { Text("${command.toByteArray(Charsets.UTF_8).size}/8192 bytes") })
                    Text(stringResource(R.string.pinned_on_tap), style = MaterialTheme.typography.titleSmall)
                    Column(Modifier.selectableGroup()) {
                        listOf(false to "Insert only", true to "Run immediately").forEach { (run, name) ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = runImmediately == run, role = Role.RadioButton,
                                    onClick = { runImmediately = run; error = null }),
                                verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = runImmediately == run, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(name)
                            }
                        }
                    }
                    Text(if (runImmediately) "Each run needs confirmation. Use only at an empty Bash prompt; Klyro cannot detect text already entered there. Multi-line and tabbed commands are not allowed."
                        else "Inserts the command without Enter. Review it before running.",
                        color = if (runImmediately) colors.warningInk else colors.muted,
                        style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.pinned_scope), style = MaterialTheme.typography.titleSmall)
                    Column(Modifier.selectableGroup()) {
                        listOf(true to "Global", false to workspaceName).forEach { (scope, name) ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = global == scope, role = Role.RadioButton,
                                    onClick = { global = scope; error = null }),
                                verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = global == scope, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(name)
                            }
                        }
                    }
                    if (dirty) KlyroInlineNotice("Save or Cancel this edit before closing. Changed fields are kept until you choose.")
                    error?.let { Text(it, color = colors.danger, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                    if (inputRejected && error == null) Text(stringResource(R.string.pinned_size_error), color = colors.danger)
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(enabled = !inputRejected && KlyroPinnedCommandPolicy.valid(label, command) &&
                    (!runImmediately || KlyroPinnedCommandPolicy.canRunImmediately(command)), onClick = {
                    val original = editing
                    val item = KlyroPinnedCommand(original?.id ?: UUID.randomUUID().toString(),
                        label.trim(), command, if (global) null else workspaceId, runImmediately)
                    val next = KlyroPinnedCommandPolicy.replace(store.commands, original, item)
                    if (original != null && original !in store.commands) error = "This command changed. Close and reopen the editor."
                    else if (next != null && store.save(next)) editorOpen = false
                    else if (next == null) error = "Each workspace can show four commands, including global commands. Remove one or change its scope."
                    else error = "Saved commands changed. Review the current list and try again."
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_save)) }
            }, dismissButton = { KlyroModalQuietButton(onClick = { editorOpen = false },
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_cancel)) } })
    }
    remove?.let { item ->
        var deleteFailed by remember(item.id) { mutableStateOf(false) }
        KlyroDialog(onDismissRequest = { remove = null }, containerColor = colors.sheet,
            title = { Text(stringResource(R.string.pinned_delete_title)) }, text = {
                Column {
                    Text(item.label)
                    if (deleteFailed) KlyroInlineNotice("Delete did not save; the command is still here. Try again, or Cancel and check the command list.", isError = true)
                }
            },
            confirmButton = { KlyroModalDangerButton(onClick = {
                if (item in store.commands && store.save(store.commands.filterNot { it.id == item.id })) remove = null
                else deleteFailed = true
            }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                Text(stringResource(R.string.action_delete))
            } }, dismissButton = { KlyroModalQuietButton(onClick = { remove = null },
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_cancel)) } })
    }
    if (reorder) {
        var reorderFailed by remember { mutableStateOf(false) }
        KlyroSheet(onDismissRequest = { reorder = false }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.spaceMd),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                KlyroSheetTitle("Reorder commands")
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    if (reorderFailed) KlyroInlineNotice("Commands changed. Review their new order before trying again.", isError = true)
                    shown.forEachIndexed { index, item ->
                        val moveUp = stringResource(R.string.pinned_move_up, item.label)
                        val moveDown = stringResource(R.string.pinned_move_down, item.label)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = {
                                reorderFailed = !store.save(KlyroPinnedCommandPolicy.move(store.commands, workspaceId, item.id, -1))
                            }, enabled = index > 0, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                .semantics { contentDescription = moveUp }) { Text(stringResource(R.string.action_up)) }
                            TextButton(onClick = {
                                reorderFailed = !store.save(KlyroPinnedCommandPolicy.move(store.commands, workspaceId, item.id, 1))
                            }, enabled = index < shown.lastIndex, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                .semantics { contentDescription = moveDown }) { Text(stringResource(R.string.action_down)) }
                        }
                    }
                }
                KlyroModalQuietButton(
                    onClick = { reorder = false },
                    modifier = Modifier.align(Alignment.End)
                ) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
    pendingRun?.let { command ->
        KlyroDialog(
            onDismissRequest = { pendingRunId = null },
            containerColor = colors.sheet,
            title = { Text(stringResource(R.string.pinned_run_title, command.label)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Text(stringResource(R.string.pinned_run_body))
                    Surface(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp)
                            .verticalScroll(rememberScrollState()),
                        color = colors.tile,
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                    ) {
                        Text(
                            command.command,
                            modifier = Modifier.padding(KlyroUiMetrics.spaceSm),
                            color = colors.foreground,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                    if (!canExecute) KlyroInlineNotice(
                        "Terminal is no longer ready. Cancel and return to the Bash prompt.",
                        isError = true
                    )
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(
                    enabled = canExecute,
                    onClick = {
                        if (canExecute && pendingRun.id == command.id) {
                            pendingRunId = null
                            onExecute(command)
                        }
                    },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.pinned_run_command)) }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { pendingRunId = null },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
    }
}
