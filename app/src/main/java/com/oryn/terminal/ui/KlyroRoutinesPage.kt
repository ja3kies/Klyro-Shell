package com.oryn.terminal.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import com.oryn.terminal.ui.KlyroRoutineCatalog.Routine

/** A routine is a saved, single-line shell sequence; insertion leaves execution to Bash. */
@Composable
internal fun KlyroRoutinesPage(
    onInsert: (String) -> Boolean,
    onInserted: () -> Unit,
    workspaceId: String?,
    workspaceName: String?
) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("klyro_routines", Context.MODE_PRIVATE)
    }
    var saved by remember(prefs) {
        mutableStateOf(KlyroRoutineCatalog.decode(prefs.getString("routines", "").orEmpty()))
    }
    fun persist(updated: List<Routine>) {
        saved = updated
        prefs.edit().putString("routines", KlyroRoutineCatalog.encode(updated)).apply()
    }

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var command by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var querying by rememberSaveable { mutableStateOf("") }
    var allWorkspaces by rememberSaveable { mutableStateOf(false) }
    var scope by rememberSaveable { mutableStateOf<String?>(null) }
    var withArgument by rememberSaveable { mutableStateOf(false) }
    var argument by rememberSaveable { mutableStateOf("") }

    fun select(routine: Routine?) {
        selectedId = routine?.id
        editing = false
        removing = false
        withArgument = false
        argument = ""
        error = null
    }
    fun edit(routine: Routine?) {
        select(routine)
        name = routine?.name.orEmpty()
        command = routine?.command.orEmpty()
        scope = routine?.workspaceId
        editing = true
    }

    val custom = saved.firstOrNull { it.id == selectedId }
    val selected = custom ?: KlyroRoutineCatalog.examples.firstOrNull { it.id == selectedId }
    val preview = selected?.command?.let {
        if (withArgument) KlyroRoutineCatalog.withArgument(it, argument) else it
    }
    val visible = KlyroRoutineCatalog.visible(saved, workspaceId, allWorkspaces, querying)
    val listState = rememberLazyListState()
    LaunchedEffect(selectedId, editing) { listState.scrollToItem(0) }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = KlyroUiMetrics.paletteListMax).testTag("routineList"),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
    ) {
        if (editing) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= KlyroRoutineCatalog.MAX_NAME) { name = it; error = null } },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Routine name") },
                    singleLine = true
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    FilterChip(selected = scope == null, onClick = { scope = null }, label = { Text("All workspaces") })
                    if (workspaceId != null) {
                        FilterChip(selected = scope == workspaceId, onClick = { scope = workspaceId },
                            label = { Text("This workspace") })
                    }
                }
                if (scope != null && scope != workspaceId) Text("Saved to another workspace.", color = colors.muted)
            }
            item {
                OutlinedTextField(
                    value = command,
                    onValueChange = { if (it.length <= KlyroRoutineCatalog.MAX_COMMAND) { command = it; error = null } },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Shell command") },
                    placeholder = { Text("git status --short && git diff --check") },
                    supportingText = { Text("One line. Use && to run each next step only if the last succeeds.") },
                    maxLines = 3
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Button(onClick = {
                        val updated = KlyroRoutineCatalog.save(saved, custom?.id, name, command, scope)
                        if (updated == null) {
                            error = when {
                                !KlyroRoutineCatalog.validName(name.trim()) -> "Enter a routine name."
                                !KlyroRoutineCatalog.validCommand(command) -> "Enter one command line without control characters."
                                else -> "Use a unique routine name."
                            }
                        } else {
                            persist(updated)
                            select(custom?.let { old -> updated.first { it.id == old.id } } ?: updated.last())
                        }
                    }) { Text("Save routine") }
                    TextButton(onClick = { select(custom) }) { Text("Cancel") }
                }
            }
        } else if (selected != null) {
            item {
                Text(selected.name, style = MaterialTheme.typography.titleSmall, color = colors.foreground)
                Text(preview ?: "Enter a single-line argument.", fontFamily = FontFamily.Monospace, color = colors.foreground,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceSm))
                Text("Inserts into the current terminal. Press Enter to run.", color = colors.muted)
            }
            item {
                FilterChip(selected = withArgument, onClick = { withArgument = !withArgument },
                    label = { Text("Pass an argument") })
                if (withArgument) OutlinedTextField(value = argument, onValueChange = {
                    if (it.length <= KlyroRoutineCatalog.MAX_COMMAND) argument = it
                }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Argument") },
                    supportingText = { Text("The script runs in child Bash. Read the argument as \"\$1\".") })
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Button(enabled = preview != null, onClick = {
                        if (preview != null && onInsert(preview)) onInserted()
                        else error = "Could not insert. Return to the Bash prompt and retry."
                    }) { Text("Insert") }
                    TextButton(enabled = preview != null, onClick = {
                        preview?.let { copyKlyroText(context, "Klyro routine", it, "Routine copied") }
                    }) { Text("Copy") }
                    TextButton(onClick = { select(null) }) { Text("All routines") }
                    if (custom != null) TextButton(onClick = { edit(custom) }) { Text("Edit") }
                }
            }
            item {
                TextButton(enabled = saved.size < KlyroRoutineCatalog.MAX_SAVED, onClick = {
                    edit(null)
                    name = (selected.name.take(KlyroRoutineCatalog.MAX_NAME - 5)) + " copy"
                    command = selected.command
                    scope = selected.workspaceId
                }) { Text("Duplicate routine") }
            }
            if (custom != null) {
                item {
                    if (removing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                            TextButton(onClick = {
                                persist(saved.filterNot { it.id == custom.id })
                                select(null)
                            }) { Text("Delete routine") }
                            TextButton(onClick = { removing = false }) { Text("Keep routine") }
                        }
                    } else {
                        TextButton(onClick = { removing = true }) { Text("Delete…") }
                    }
                }
            }
        } else {
            item {
                Text("Save repeatable commands on this device, or start with an example.",
                    color = colors.muted, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { edit(null) }, enabled = saved.size < KlyroRoutineCatalog.MAX_SAVED) {
                    Text(if (saved.size < KlyroRoutineCatalog.MAX_SAVED) "New routine" else "12 saved routines")
                }
            }
            item {
                OutlinedTextField(querying, { querying = it.take(KlyroCommandSearch.MAX_QUERY_LENGTH) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Find routines") })
                FilterChip(selected = allWorkspaces, onClick = { allWorkspaces = !allWorkspaces },
                    label = { Text(if (allWorkspaces) "Showing all workspaces" else workspaceName ?: "Shared routines") })
                if (visible.isEmpty()) Text("No matching routines.", color = colors.muted)
            }
            items(visible, key = { it.id }) { routine ->
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                        .testTag("routine:${routine.id}")
                        .clickable(onClickLabel = "Preview routine") { select(routine) },
                    color = colors.tile,
                    shape = MaterialTheme.shapes.small
                ) {
                    Column(Modifier.padding(KlyroUiMetrics.spaceMd)) {
                        Text(routine.name, color = colors.foreground)
                        if (routine.workspaceId != null) Text(
                            if (routine.workspaceId == workspaceId) workspaceName.orEmpty() else "Another workspace",
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
            }
        }
        error?.let { message -> item { KlyroInlineNotice(message) } }
    }
}
