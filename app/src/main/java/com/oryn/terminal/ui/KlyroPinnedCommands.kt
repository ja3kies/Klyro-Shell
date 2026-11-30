package com.oryn.terminal.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.oryn.terminal.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal class KlyroPinnedCommandStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("klyro_pinned_commands", Context.MODE_PRIVATE)
    var commands by mutableStateOf(read())
        private set

    private fun read(): List<KlyroPinnedCommand> = runCatching {
        val json = JSONArray(preferences.getString("commands", "[]"))
        val result = (0 until minOf(json.length(), KlyroPinnedCommandPolicy.MAX_STORED)).mapNotNull { i ->
            val entry = json.optJSONObject(i) ?: return@mapNotNull null
            val label = entry.optString("label")
            val command = entry.optString("command")
            val id = entry.optString("id")
            if (id.isBlank() || !KlyroPinnedCommandPolicy.valid(label, command)) null
            else KlyroPinnedCommand(id, label, command, entry.optString("workspace").takeIf { it.isNotBlank() },
                runImmediately = entry.optBoolean("runImmediately", false))
        }.distinctBy { it.id }
        result.fold(emptyList<KlyroPinnedCommand>()) { accepted, next ->
            (accepted + next).takeIf(KlyroPinnedCommandPolicy::fits) ?: accepted
        }
    }.getOrDefault(emptyList())

    fun save(next: List<KlyroPinnedCommand>): Boolean {
        if (!KlyroPinnedCommandPolicy.fits(next) || next.any { !KlyroPinnedCommandPolicy.valid(it.label, it.command) }) return false
        val json = JSONArray()
        next.forEach {
            json.put(JSONObject().put("id", it.id).put("label", it.label).put("command", it.command)
                .put("workspace", it.workspaceId ?: "").put("runImmediately", it.runImmediately))
        }
        preferences.edit().putString("commands", json.toString()).apply()
        commands = next
        return true
    }

    fun removeMissingWorkspaces(existingIds: Set<String>) {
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
    onExecute: (KlyroPinnedCommand) -> Unit
) {
    val colors = LocalKlyroColors.current
    val shown = KlyroPinnedCommandPolicy.visible(store.commands, workspaceId)
    var menuId by remember(workspaceId) { mutableStateOf<String?>(null) }
    var editorOpen by remember(workspaceId) { mutableStateOf(false) }
    var editing by remember(workspaceId) { mutableStateOf<KlyroPinnedCommand?>(null) }
    var reorder by remember(workspaceId) { mutableStateOf(false) }
    var remove by remember(workspaceId) { mutableStateOf<KlyroPinnedCommand?>(null) }

    fun edit(command: KlyroPinnedCommand?) {
        menuId = null
        editing = command
        editorOpen = true
    }
    val columns = if (compact && LocalDensity.current.fontScale < 1.3f) 4 else 2
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(4 / columns) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(columns) { col ->
                    val index = row * columns + col
                    val command = shown.getOrNull(index)
                    Box(Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)) {
                        when {
                            command != null -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                        .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
                                        .combinedClickable(
                                            role = Role.Button, onClickLabel = if (canExecute) (if (command.runImmediately) "Run " else "Insert ") + command.label else "Options for " + command.label,
                                            onLongClickLabel = "Options for " + command.label,
                                            onClick = { if (canExecute) onExecute(command) else menuId = command.id },
                                            onLongClick = { menuId = command.id }
                                        ).semantics {
                                            stateDescription = if (!canExecute) "Terminal unavailable; opens options"
                                            else if (command.runImmediately) "Run immediately" else "Insert only"
                                        }.testTag("pinned-command-" + command.id),
                                    // Executable shortcuts are tonal, not primary CTAs.
                                    color = androidx.compose.ui.graphics.lerp(colors.key, colors.accent, .11f),
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                ) {
                                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center) {
                                        Text(command.label, color = if (canExecute) colors.foreground else colors.muted,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text((if (command.workspaceId == null) "Global" else "Workspace") +
                                            (if (command.runImmediately) " · Run" else " · Insert"),
                                            color = colors.muted, style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                DropdownMenu(expanded = menuId == command.id, onDismissRequest = { menuId = null },
                                    containerColor = colors.sheet) {
                                    KlyroMenuItem("Edit", R.drawable.hugeicons_pen_01) { edit(command) }
                                    KlyroMenuItem("Delete", R.drawable.hugeicons_trash, destructive = true) {
                                        menuId = null; remove = command
                                    }
                                    KlyroMenuItem("Reorder", R.drawable.hugeicons_more_vertical, enabled = shown.size > 1) {
                                        menuId = null; reorder = true
                                    }
                                }
                            }
                            index == shown.size -> OutlinedButton(
                                onClick = { edit(null) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                    .testTag("add-pinned-command")
                                    .semantics { contentDescription = "Add pinned command" },
                                border = BorderStroke(1.dp, colors.muted.copy(alpha = .55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Text("+ Add", style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
    KlyroModalTheme {
    if (editorOpen) {
        var label by remember(editing?.id) { mutableStateOf(editing?.label.orEmpty()) }
        var command by remember(editing?.id) { mutableStateOf(editing?.command.orEmpty()) }
        var global by remember(editing?.id) { mutableStateOf(editing?.workspaceId == null) }
        var runImmediately by remember(editing?.id) { mutableStateOf(editing?.runImmediately ?: false) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(onDismissRequest = { editorOpen = false }, containerColor = colors.sheet,
            title = { Text(if (editing == null) "Pin command" else "Edit command") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(label, { label = it.take(40); error = null }, label = { Text("Short label") }, singleLine = true)
                    OutlinedTextField(command, { if (it.toByteArray(Charsets.UTF_8).size <= 8192) { command = it; error = null } else error = "Command exceeds 8192 UTF-8 bytes." },
                        label = { Text("Shell command") }, minLines = 2, maxLines = 5,
                        supportingText = { Text("${command.toByteArray(Charsets.UTF_8).size}/8192 bytes") })
                    Text("On tap", style = MaterialTheme.typography.titleSmall)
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
                    Text(if (runImmediately) "Runs without further confirmation. Use only at an empty Bash prompt."
                        else "Inserts the command without Enter. Review it before running.",
                        color = if (runImmediately) colors.warningInk else colors.muted,
                        style = MaterialTheme.typography.bodySmall)
                    Text("Scope", style = MaterialTheme.typography.titleSmall)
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
                    error?.let { Text(it, color = colors.danger, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                }
            },
            confirmButton = {
                Button(enabled = KlyroPinnedCommandPolicy.valid(label, command), onClick = {
                    val original = editing
                    val item = KlyroPinnedCommand(original?.id ?: UUID.randomUUID().toString(),
                        label.trim(), command, if (global) null else workspaceId, runImmediately)
                    val next = if (original == null) store.commands + item
                    else store.commands.map { if (it.id == original.id) item else it }
                    if (store.save(next)) editorOpen = false
                    else error = "Each workspace can show four commands, including global commands. Remove one or change its scope."
                }) { Text("Save") }
            }, dismissButton = { TextButton(onClick = { editorOpen = false }) { Text("Cancel") } })
    }
    remove?.let { item ->
        AlertDialog(onDismissRequest = { remove = null }, containerColor = colors.sheet,
            title = { Text("Delete pinned command?") }, text = { Text(item.label) },
            confirmButton = { TextButton(onClick = { store.save(store.commands.filterNot { it.id == item.id }); remove = null }) {
                Text("Delete", color = colors.danger)
            } }, dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
    }
    if (reorder) {
        AlertDialog(onDismissRequest = { reorder = false }, containerColor = colors.sheet,
            title = { Text("Reorder commands") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    shown.forEachIndexed { index, item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = {
                                store.save(KlyroPinnedCommandPolicy.move(store.commands, workspaceId, item.id, -1))
                            }, enabled = index > 0, modifier = Modifier.semantics { contentDescription = "Move ${item.label} up" }) { Text("Up") }
                            TextButton(onClick = {
                                store.save(KlyroPinnedCommandPolicy.move(store.commands, workspaceId, item.id, 1))
                            }, enabled = index < shown.lastIndex, modifier = Modifier.semantics { contentDescription = "Move ${item.label} down" }) { Text("Down") }
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { reorder = false }) { Text("Done") } })
    }
    }
}
