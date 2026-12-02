package com.oryn.terminal.ui

import android.content.Context

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.oryn.terminal.R
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.termux.KlyroWelcomeGuide
import com.oryn.terminal.plugins.KlyroPluginManager
import com.oryn.terminal.plugins.KlyroPluginCommand
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Command discovery, not a second Settings/tools menu. Selecting a command
 * inserts literal text into Bash without Enter; Klyro never auto-executes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroCommandPalette(
    installedPrefix: File?,
    pluginCommands: List<KlyroPluginCommand>,
    onInsert: (String) -> Boolean,
    onDismiss: () -> Unit,
    workspaceId: String? = null,
    workspaceName: String? = null
) {
    val colors = LocalKlyroColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("klyro_command_quick_access", Context.MODE_PRIVATE)
    }
    var pinnedIds: List<String> by remember(context) {
        mutableStateOf(KlyroCommandQuickAccess.decode(
            prefs.getString("pinned", null), KlyroCommandQuickAccess.MAX_PINNED
        ))
    }
    var recentIds: List<String> by remember(context) {
        mutableStateOf(KlyroCommandQuickAccess.decode(
            prefs.getString("recent_inserts", null), KlyroCommandQuickAccess.MAX_RECENT
        ))
    }
    fun recordInsertion(id: String) {
        recentIds = KlyroCommandQuickAccess.recordInsertion(recentIds, id)
        // Store curated identifiers only, never raw Bash or plugin input.
        prefs.edit().putString("recent_inserts",
            KlyroCommandQuickAccess.encode(recentIds, KlyroCommandQuickAccess.MAX_RECENT)).apply()
    }
    var query by rememberSaveable { mutableStateOf("") }
    var showingGuide by rememberSaveable { mutableStateOf(false) }
    var showingRoutines by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showingGuide, showingRoutines) {
        if (!showingGuide && !showingRoutines) searchFocus.requestFocus()
    }
    var info by remember { mutableStateOf<String?>(null) }
    var unsafeFeedback by remember { mutableStateOf(false) }
    var pendingCautionCommand by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCautionId by rememberSaveable { mutableStateOf<String?>(null) }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    var availableOnly by rememberSaveable { mutableStateOf(false) }
    var confirmClearRecent by rememberSaveable { mutableStateOf(false) }
    fun insertCurated(id: String, snippet: String) {
        if (onInsert(snippet)) {
            recordInsertion(id)
            onDismiss()
        } else {
            unsafeFeedback = true
            info = "Not inserted: terminal unavailable or input buffer full. Return to the Bash prompt and retry."
        }
    }
    fun togglePin(id: String) {
        val next = KlyroCommandQuickAccess.togglePinned(pinnedIds, id)
        if (next == pinnedIds && id !in pinnedIds) {
            unsafeFeedback = false
            info = "Up to 8 pinned commands. Unpin one to make room."
            return
        }
        pinnedIds = next
        prefs.edit().putString("pinned",
            KlyroCommandQuickAccess.encode(next, KlyroCommandQuickAccess.MAX_PINNED)).apply()
        info = null
    }
    val availableCommands by produceState<Set<String>?>(null, installedPrefix) {
        value = withContext(Dispatchers.IO) {
            KlyroCommandQuickAccess.available(KlyroCommandCatalog.all(), installedPrefix)
                .mapTo(mutableSetOf()) { it.command }
        }
    }
    val matches = remember(query, pinnedIds, recentIds, pinnedOnly, availableOnly, availableCommands) {
        val ranked = KlyroCommandQuickAccess.rank(
            KlyroCommandCatalog.search(query), pinnedIds, recentIds
        )
        val selected = if (pinnedOnly) ranked.filter { it.command in pinnedIds } else ranked
        if (availableOnly) selected.filter { it.command in availableCommands.orEmpty() } else selected
    }
    // Plugin templates have no verified executable/dependency status.
    // Do not include them when the user explicitly requests Available.
    val pluginMatches = remember(query, pluginCommands, pinnedOnly, availableOnly) {
        if (pinnedOnly || availableOnly) emptyList() else pluginCommands.filter { command ->
            KlyroCommandSearch.matches(query, command.label,
                command.description + " " + command.insert)
        }
    }

    val resultCount = matches.size + pluginMatches.size

    KlyroModalTheme {
        KlyroSheet(onDismissRequest = onDismiss,
            dismissEnabled = pendingCautionCommand == null && !confirmClearRecent) {
            Column(
                modifier = Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth)
                    .fillMaxWidth()
                    .heightIn(max = KlyroUiMetrics.sheetContentMax)
                    .imePadding()
                    .padding(horizontal = KlyroUiMetrics.sheetGutter)
                    .padding(bottom = KlyroUiMetrics.spaceXl),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KlyroSheetTitle(when {
                        showingGuide -> "Welcome to Klyro"
                        showingRoutines -> "Routines"
                        else -> "Command Palette"
                    },
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        keyboard?.hide()
                        if (showingRoutines) showingRoutines = false else showingGuide = !showingGuide
                        info = null
                        unsafeFeedback = false
                    }) {
                        Text(if (showingGuide || showingRoutines) "Commands" else "Welcome guide")
                    }
                }

                if (showingGuide) {
                    // One in-sheet help page; scroll independently on small phones.
                    Column(Modifier.fillMaxWidth().heightIn(max = KlyroUiMetrics.paletteListMax)
                        .verticalScroll(rememberScrollState())) {
                        Text(KlyroWelcomeGuide.MESSAGE,
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.foreground)
                    }
                } else if (showingRoutines) {
                    KlyroRoutinesPage(onInsert = onInsert, onInserted = onDismiss,
                        workspaceId = workspaceId, workspaceName = workspaceName)
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it.take(KlyroCommandSearch.MAX_QUERY_LENGTH)
                            info = null
                            unsafeFeedback = false
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        label = { Text("Find a shell command") },
                        placeholder = { Text("pwd, pkg search, exit…") },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                TextButton(onClick = { query = ""; info = null; unsafeFeedback = false }) {
                                    Text("Clear")
                                }
                            }
                        },
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Insert only; press Enter to run. Recent items are not Bash history.",
                            modifier = Modifier.weight(1f),
                            color = colors.muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = {
                            keyboard?.hide()
                            showingRoutines = true
                        }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                            Text("Routines")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = pinnedOnly,
                            onClick = { pinnedOnly = !pinnedOnly },
                            modifier = Modifier.weight(1f)
                                .heightIn(min = KlyroUiMetrics.minTouch),
                            label = {
                                Text("Pinned ${pinnedIds.size}/8",
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.tile,
                                labelColor = colors.foreground,
                                selectedContainerColor = colors.accent.copy(alpha = .17f),
                                selectedLabelColor = colors.foreground
                            )
                        )
                        FilterChip(
                            selected = availableOnly,
                            onClick = { availableOnly = !availableOnly },
                            modifier = Modifier.weight(1f)
                                .heightIn(min = KlyroUiMetrics.minTouch),
                            label = {
                                Text("Available only",
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.tile,
                                labelColor = colors.foreground,
                                selectedContainerColor = colors.accent.copy(alpha = .17f),
                                selectedLabelColor = colors.foreground
                            )
                        )
                    }
                    if (availableOnly) {
                        KlyroInlineNotice(
                            "Plugin commands are hidden; their dependencies cannot be verified."
                        )
                    }
                    Text(
                        if (availableCommands == null) "Checking installed commands…"
                        else if (query.isBlank()) "$resultCount commands"
                        else "$resultCount matching commands",
                        color = colors.muted,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    if (recentIds.isNotEmpty() && !pinnedOnly) {
                        Row(modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("Recently inserted · ${recentIds.size}",
                                color = colors.muted, style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { confirmClearRecent = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = colors.foreground
                                )) { Text("Clear recent") }
                        }
                    }
                    info?.let { KlyroInlineNotice(it, isError = unsafeFeedback) }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = KlyroUiMetrics.paletteListMax),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (availableCommands != null && matches.isEmpty() && pluginMatches.isEmpty()) {
                            item {
                                Column(Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                    Text(
                                        if (pinnedOnly && pinnedIds.isEmpty()) "No pinned commands yet."
                                        else if (availableOnly) "No available commands match."
                                        else "No matching commands.",
                                        color = colors.muted
                                    )
                                    TextButton(onClick = {
                                        query = ""; pinnedOnly = false; availableOnly = false
                                        info = null; unsafeFeedback = false
                                    }) {
                                        Text("Show all commands")
                                    }
                                }
                            }
                        }
                        if (pluginMatches.isNotEmpty()) {
                            item {
                                Text("Installed plugins", color = colors.muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp))
                            }
                        }
                        items(pluginMatches, key = { "plugin:" + it.label + ":" + it.insert }) { command ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable(
                                    role = Role.Button,
                                    onClickLabel = "Insert " + command.label,
                                    onClick = {
                                        if (KlyroPluginManager.safeInsertion(command.insert)) {
                                            if (onInsert(command.insert)) {
                                                keyboard?.hide()
                                                onDismiss()
                                            } else {
                                                unsafeFeedback = true
                                                info = "Terminal unavailable for insertion. Retry at the Bash prompt."
                                            }
                                        } else {
                                            unsafeFeedback = true
                                            info = "This plugin command cannot be inserted safely."
                                        }
                                    }
                                ),
                                color = colors.tile,
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(
                                        min = KlyroUiMetrics.minTouch
                                    ).padding(KlyroUiMetrics.spaceMd),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                                ) {
                                    Icon(painterResource(R.drawable.hugeicons_grid2x2),
                                        contentDescription = null, tint = colors.muted,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                    Column(Modifier.weight(1f)) {
                                        Text(command.label, fontWeight = FontWeight.SemiBold,
                                            color = colors.foreground)
                                        Text(command.insert, color = colors.muted,
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Insert", color = colors.accent,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        items(matches, key = { it.command }) { entry ->
                            val available = entry.command in availableCommands.orEmpty()
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable(
                                    enabled = availableCommands != null,
                                    role = Role.Button,
                                    onClickLabel = if (available) "Insert " + entry.command
                                        else "Show command requirements",
                                    onClick = {
                                        if (available) {
                                            val snippet = KlyroCommandCatalog.safeInsertion(entry)
                                            if (snippet.isNotEmpty()) {
                                                if (entry.caution) {
                                                    keyboard?.hide()
                                                    pendingCautionId = entry.command
                                                    pendingCautionCommand = snippet
                                                } else {
                                                    keyboard?.hide()
                                                    insertCurated(entry.command, snippet)
                                                }
                                            }
                                        } else {
                                            unsafeFeedback = false
                                            info = if (!entry.insertable) entry.note else
                                                "Command not installed in Klyro's private prefix. " + entry.note
                                        }
                                    }
                                ),
                                color = colors.tile,
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .heightIn(min = KlyroUiMetrics.minTouch)
                                        .padding(horizontal = KlyroUiMetrics.spaceMd,
                                            vertical = KlyroUiMetrics.spaceSm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(
                                        KlyroUiMetrics.spaceMd)
                                ) {
                                    Icon(painterResource(R.drawable.hugeicons_terminal),
                                        contentDescription = null, tint = colors.muted,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                    Column(Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(
                                            KlyroUiMetrics.spaceXs)) {
                                        Text(entry.command, color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            entry.purpose,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                            maxLines = 2
                                        )
                                        if (entry.command in pinnedIds || entry.command in recentIds) {
                                            Text(
                                                if (entry.command in pinnedIds) "Pinned"
                                                else "Recently inserted",
                                                color = colors.muted,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (availableCommands != null) {
                                            Text(
                                                if (!available) "Info" else if (entry.caution) "Review" else "Insert",
                                                color = if (entry.caution) colors.warningInk else colors.accent,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        TextButton(
                                            onClick = { togglePin(entry.command) },
                                            colors = ButtonDefaults.textButtonColors(
                                                contentColor = colors.foreground
                                            ),
                                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                                .semantics { contentDescription = if (entry.command in pinnedIds)
                                                    "Unpin ${entry.command}" else "Pin ${entry.command}" }
                                        ) {
                                            Text(if (entry.command in pinnedIds) "Unpin" else "Pin")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        pendingCautionCommand?.let { command ->
            AlertDialog(
                onDismissRequest = {
                    pendingCautionCommand = null
                    pendingCautionId = null
                },
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = colors.sheet,
                title = { Text("Review command") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("This command may change installed packages or files. " +
                            "It will be inserted into the terminal, not run automatically.",
                            color = colors.foreground)
                        Surface(color = colors.key,
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
                            Text(command, fontFamily = FontFamily.Monospace,
                                color = colors.foreground,
                                modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val id = pendingCautionId
                            pendingCautionCommand = null
                            pendingCautionId = null
                            if (id != null) insertCurated(id, command)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent, contentColor = colors.onAccent
                        )
                    ) { Text("Insert command") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingCautionCommand = null
                        pendingCautionId = null
                    }) {
                        Text("Cancel")
                    }
                }
            )
        }
        if (confirmClearRecent) {
            AlertDialog(
                onDismissRequest = { confirmClearRecent = false },
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = colors.sheet,
                title = { Text("Clear recent insertions?") },
                text = {
                    Text("Only this quick-access list is cleared. Running sessions, " +
                        "Bash history and pinned commands stay unchanged.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        recentIds = emptyList()
                        prefs.edit().remove("recent_inserts").apply()
                        confirmClearRecent = false
                    }) { Text("Clear recent") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClearRecent = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
