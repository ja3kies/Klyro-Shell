package com.oryn.terminal.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroTextLimit
import com.oryn.terminal.plugins.KlyroDevToolArgumentKind
import com.oryn.terminal.plugins.KlyroDevToolEntry
import com.oryn.terminal.plugins.KlyroDevToolExecution
import com.oryn.terminal.plugins.KlyroDevToolFavoriteScope
import com.oryn.terminal.plugins.KlyroDevToolsCatalog

/** Reuse Klyro's existing icons; no second icon system or hardcoded assets. */
private fun devToolIconRes(iconName: String): Int = when (iconName) {
    "wrench" -> R.drawable.hugeicons_settings_01
    "refresh", "reload" -> R.drawable.hugeicons_download_01
    "stethoscope" -> R.drawable.hugeicons_pulse_rectangle_01
    "archive" -> R.drawable.hugeicons_clipboard_list
    "storage", "database_01", "folder", "folder_open" -> R.drawable.hugeicons_folder_01
    "cloud_upload" -> R.drawable.hugeicons_upload_01
    "cloud" -> R.drawable.hugeicons_grid2x2
    "git_branch" -> R.drawable.hugeicons_terminal
    "git_diff" -> R.drawable.hugeicons_contrast
    "git_log" -> R.drawable.hugeicons_clipboard_list
    "search" -> R.drawable.hugeicons_search_01
    "cpu" -> R.drawable.hugeicons_grid2x2
    "coffee" -> R.drawable.hugeicons_terminal
    "build", "tool" -> R.drawable.hugeicons_settings_01
    "help" -> R.drawable.hugeicons_information_square
    else -> R.drawable.hugeicons_terminal
}

private data class PendingDevToolConfirmation(val entry: KlyroDevToolEntry, val argument: String?)

/**
 * One shared lazy list for developer tools and optional palette results. Unavailable commands never silently no-op; state-changing
 * commands require explicit confirmation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KlyroDevToolsSection(
    devToolEntries: List<KlyroDevToolEntry>,
    availableIds: Set<String>,
    globalFavoriteIds: Set<String> = emptySet(),
    workspaceFavoriteIds: Set<String> = emptySet(),
    /** Compatibility alias for existing callers. */
    favoriteIds: Set<String> = emptySet(),
    workspaceId: String? = null,
    workspaceName: String = "Workspace",
    onToggleFavorite: (String, KlyroDevToolFavoriteScope) -> Unit = { _, _ -> },
    onInsertCommand: (KlyroDevToolEntry, String?) -> Boolean,
    onRunCommand: (KlyroDevToolEntry, String?) -> Boolean = { _, _ -> false },
    onUnavailableFeedback: (KlyroDevToolEntry) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onRetry: () -> Unit = {},
    onImportManifest: (Uri) -> Unit = {},
    onExportManifest: (Uri) -> Unit = {},
    pinnedOnly: Boolean = false,
    availableOnly: Boolean = false,
    readFailed: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    showDeveloperTools: Boolean = true,
    prefix: LazyListScope.() -> Unit = {}
) {
    val colors = LocalKlyroColors.current
    val configuration = LocalConfiguration.current
    val locale = if (configuration.locales.size() > 0) configuration.locales.get(0) else null
    val density = LocalDensity.current
    val effectiveFavorites = globalFavoriteIds + workspaceFavoriteIds + favoriteIds
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var argumentInput by rememberSaveable { mutableStateOf("") }
    var selectedArgEntry by rememberSaveable { mutableStateOf<String?>(null) }
    // Confirmation is a safety gate; rotation must restore it rather than
    // silently dropping the queued command review.
    var pendingConfirmationId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmationArgument by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingConfirmation = pendingConfirmationId?.let { id ->
        devToolEntries.firstOrNull { it.id == id }
            ?.let { PendingDevToolConfirmation(it, pendingConfirmationArgument) }
    }
    var executionFeedback by rememberSaveable { mutableStateOf<String?>(null) }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            executionFeedback = null
            onImportManifest(uri)
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            executionFeedback = null
            onExportManifest(uri)
        }
    }

    BackHandler(enabled = pendingConfirmation != null) {
        pendingConfirmationId = null
        pendingConfirmationArgument = null
    }

    val categories = remember(devToolEntries) { devToolEntries.map { it.category }.distinct().sorted() }
    val filtered = remember(devToolEntries, categoryFilter, effectiveFavorites, pinnedOnly, availableOnly, availableIds) {
        val base = if (categoryFilter == null) devToolEntries else devToolEntries.filter { it.category == categoryFilter }
        val favorite = if (pinnedOnly) base.filter { it.id in effectiveFavorites } else base
        val available = if (availableOnly) favorite.filter { it.id in availableIds } else favorite
        val (favorites, rest) = available.partition { it.id in effectiveFavorites }
        favorites + rest
    }

    var showManagement by rememberSaveable { mutableStateOf(false) }

    fun dispatch(entry: KlyroDevToolEntry, argument: String?) {
        val command = entry.buildCommand(argument)
        if (command == null || !KlyroDevToolsCatalog.isSafeTemplate(entry.template)) {
            executionFeedback = "Error: command rejected; nothing was queued."
            return
        }
        val accepted = if (entry.execution == KlyroDevToolExecution.INSERT_ONLY && !entry.stateChanging)
            onInsertCommand(entry, argument)
        else onRunCommand(entry, argument)
        executionFeedback = if (accepted)
            "Queued in terminal; review shell output. Queued is not a successful shell exit."
        else "Error: terminal is unavailable or rejected the command. Nothing was executed."
        // Only close the picker once the command actually reached the
        // terminal; a rejection must leave the typed argument in place so the
        // user can retry instead of retyping it.
        if (accepted) {
            selectedArgEntry = null
            argumentInput = ""
        }
    }

    fun requestConfirmationOrDispatch(entry: KlyroDevToolEntry, argument: String?) {
        if (entry.needsConfirmation) {
            pendingConfirmationId = entry.id
            pendingConfirmationArgument = argument
        } else dispatch(entry, argument)
    }

    fun canConfirmArgument(entry: KlyroDevToolEntry): Boolean {
        val value = argumentInput.trim()
        if (entry.requiresArgument && value.isEmpty()) return false
        if (value.isNotEmpty() && entry.buildCommand(value) == null) return false
        if (entry.argumentKind == KlyroDevToolArgumentKind.CHOICE &&
            entry.argumentChoices.isNotEmpty() && value !in entry.argumentChoices) return false
        return true
    }

    fun confirmArgument(entry: KlyroDevToolEntry) {
        if (!canConfirmArgument(entry)) {
            executionFeedback = "Error: enter a valid argument before continuing."
            return
        }
        val argument = argumentInput.trim().ifEmpty { null }
        requestConfirmationOrDispatch(entry, argument)
        // Keep the picker populated until dispatch() actually delivers the
        // command. Clearing here discarded typed arguments whenever the user
        // cancelled the confirmation dialog.
    }

    fun onEntryClicked(entry: KlyroDevToolEntry) {
        // A new action supersedes the previous result notice; otherwise stale
        // "Unavailable" or "Error" copy sits beside an unrelated command.
        executionFeedback = null
        if (entry.id !in availableIds) {
            onUnavailableFeedback(entry)
            executionFeedback = "Unavailable: ${entry.template.substringBefore(' ')} was not found in Klyro’s runtime. It may be a custom shell function or require a package. Importing a definition does not install a tool."
            return
        }
        if (entry.hasArgumentPicker) {
            if (selectedArgEntry != entry.id) {
                selectedArgEntry = entry.id
                argumentInput = entry.argumentChoices.firstOrNull().orEmpty()
                executionFeedback = null
            } else {
                confirmArgument(entry)
            }
            return
        }
        requestConfirmationOrDispatch(entry, null)
    }

    LazyColumn(state = listState, modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
        prefix()
        if (showDeveloperTools) {
        item(key = "devtools:header") {
        Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
        Text("Developer Tools", color = colors.muted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() })
        if (readFailed || errorMessage != null) {
            KlyroInlineNotice(errorMessage ?: "Developer-tool data could not be read. It was not overwritten.", isError = true)
            // A read failure has a real recovery path; without this the only
            // visible action was "Clear filters", which cannot fix a read error.
            if (filtered.isNotEmpty()) {
                TextButton(onClick = onRetry,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        .testTag("devtool-retry")) {
                    Text("Retry developer tools")
                }
            }
        }
        TextButton(onClick = { showManagement = !showManagement },
            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
            Text(if (showManagement) "Hide import and export" else "Manage command definitions")
        }
        if (showManagement) {
        KlyroInlineNotice(
            "Install your CLI in Klyro, or place its executable in ~/bin or ~/.local/bin. Reopen the palette to find it. " +
            "Klyro reads only its private runtime. Termux files are never scanned directly; " +
                "export a manifest in Termux and import it explicitly."
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { importPicker.launch(arrayOf("application/json", "application/x-json", "text/plain", "*/*")) },
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).weight(1f)) {
                Icon(painterResource(R.drawable.hugeicons_download_01), null, modifier = Modifier.size(18.dp)); Text("Import")
            }
            TextButton(onClick = { exportPicker.launch("klyro-devtools.json") },
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).weight(1f)) {
                Icon(painterResource(R.drawable.hugeicons_upload_01), null, modifier = Modifier.size(18.dp)); Text("Export")
            }
        }

        }

        if (categories.size > 1) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 360.dp || density.fontScale >= 1.3f
                FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = if (compact) 1 else 3,
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Chip("All", categoryFilter == null, Modifier.weight(1f)) { categoryFilter = null }
                    categories.forEach { cat ->
                        Chip(cat, categoryFilter == cat, Modifier.weight(1f)) {
                            categoryFilter = if (categoryFilter == cat) null else cat
                        }
                    }
                }
            }
        }

        }
        }
        if (filtered.isEmpty()) {
            item(key = "devtools:empty") {
            if (readFailed) {
                KlyroEmptyState(
                    title = "Developer tools unavailable",
                    detail = "Klyro could not read its developer-tool catalog. Existing commands were not changed.",
                    actionLabel = "Retry",
                    onAction = onRetry,
                    trailing = false
                )
            } else {
                KlyroEmptyState(
                    title = "No developer tools match",
                    detail = "Clear the search, category or availability filter to see every tool again.",
                    actionLabel = "Clear filters",
                    onAction = { categoryFilter = null; onClearFilters() },
                    trailing = false
                )
            }
            }
        } else {
            items(filtered, key = { "devtools:entry:" + it.id }) { entry ->
                val isAvailable = entry.id in availableIds
                val isGlobalFavorite = entry.id in globalFavoriteIds || entry.id in favoriteIds
                val isWorkspaceFavorite = workspaceId != null && entry.id in workspaceFavoriteIds
                val needsArg = selectedArgEntry == entry.id && entry.hasArgumentPicker
                val stateChanging = entry.needsConfirmation
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("devtool-entry-${entry.id}").clickable(
                        role = Role.Button,
                        onClickLabel = if (!isAvailable) "Requirements for ${entry.label}"
                            else if (stateChanging) "Review ${entry.label}" else "${entry.execution.label} ${entry.label}",
                        onClick = { onEntryClicked(entry) }
                    ).semantics {
                        stateDescription = buildString {
                            append(if (isAvailable) "Available" else "Unavailable")
                            append("; "); append(if (stateChanging) "state-changing; confirmation required" else "no extra Klyro confirmation")
                            if (isGlobalFavorite) append("; global favorite")
                            if (isWorkspaceFavorite) append("; workspace favorite")
                        }
                    },
                    color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                ) {
                    Column(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).padding(KlyroUiMetrics.spaceMd),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)) {
                            Icon(painterResource(devToolIconRes(entry.icon)), null,
                                tint = if (!isAvailable) colors.muted else if (stateChanging) colors.warningInk else colors.muted,
                                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                            Column(Modifier.weight(1f)) {
                                Text(entry.label, fontWeight = FontWeight.SemiBold,
                                    color = if (isAvailable) colors.foreground else colors.muted,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(entry.descriptionFor(locale), color = colors.muted,
                                    style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(entry.template, color = colors.muted, fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(if (!isAvailable) "Unavailable" else if (stateChanging) "Review" else entry.execution.label,
                                color = if (!isAvailable) colors.muted else if (stateChanging) colors.warningInk else colors.accent,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FavoriteToggle(isGlobalFavorite,
                                if (isGlobalFavorite) "Remove global favorite ${entry.label}" else "Favorite ${entry.label} globally",
                                if (isGlobalFavorite) R.drawable.hugeicons_tick_01 else R.drawable.hugeicons_tick_01,
                                colors.accent, colors.muted) { onToggleFavorite(entry.id, KlyroDevToolFavoriteScope.GLOBAL) }
                            FavoriteToggle(isWorkspaceFavorite,
                                if (isWorkspaceFavorite) "Remove workspace favorite ${entry.label}"
                                    else "Favorite ${entry.label} in $workspaceName",
                                if (isWorkspaceFavorite) R.drawable.hugeicons_checkmark_circle_01 else R.drawable.hugeicons_folder_01,
                                colors.accent, colors.muted, enabled = workspaceId != null) {
                                    onToggleFavorite(entry.id, KlyroDevToolFavoriteScope.WORKSPACE)
                                }
                        }
                        // Requirements are shown on demand, not repeated on every card.
                        if (needsArg) {
                            ArgumentPicker(entry, argumentInput, { argumentInput = KlyroTextLimit.takeCodePoints(it, KlyroDevToolsCatalog.MAX_ARGUMENT_LENGTH) })
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { selectedArgEntry = null; argumentInput = "" },
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
                                Button(onClick = { confirmArgument(entry) }, enabled = canConfirmArgument(entry),
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)) {
                                    Text(if (entry.needsConfirmation) "Continue" else entry.execution.label)
                                }
                            }
                        }
                    }
                }
            }
        }
        executionFeedback?.let { feedback ->
            item(key = "devtools:feedback") {
                KlyroInlineNotice(feedback, isError = feedback.startsWith("Error") || feedback.startsWith("Unavailable"))
            }
        }
        }
    }

    pendingConfirmation?.let { pending ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                pendingConfirmationId = null
                pendingConfirmationArgument = null
            },
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner), containerColor = colors.sheet,
            title = { Text("Confirm ${pending.entry.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (pending.entry.stateChanging)
                        "This is a state-changing operation. Review the command; Klyro will queue it only after you confirm."
                        else "Confirm before queuing this operation.", color = colors.foreground)
                    Surface(color = colors.key, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
                        Text(pending.entry.buildCommand(pending.argument).orEmpty(), fontFamily = FontFamily.Monospace,
                            color = colors.foreground, modifier = Modifier.fillMaxWidth().padding(12.dp))
                    }
                    Text("Terminal output and shell exit status are authoritative; queueing is not successful execution.",
                        color = colors.muted, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = pending
                    pendingConfirmationId = null
                    pendingConfirmationArgument = null
                    dispatch(p.entry, p.argument)
                },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)) {
                    Text(if (pending.entry.execution == KlyroDevToolExecution.INSERT_ONLY && !pending.entry.stateChanging) "Insert" else "Run command")
                }
            },
            dismissButton = { TextButton(onClick = {
                    pendingConfirmationId = null
                    pendingConfirmationArgument = null
                },
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    .testTag("devtool-confirm-cancel")) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FavoriteToggle(
    checked: Boolean, label: String, icon: Int, accent: Color, muted: Color,
    enabled: Boolean = true, onClick: () -> Unit
) {
    IconToggleButton(checked = checked, enabled = enabled, onCheckedChange = { onClick() },
        modifier = Modifier.size(KlyroUiMetrics.minTouch).semantics { contentDescription = label }) {
        Icon(painterResource(icon), null, tint = if (checked) accent else muted, modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch), shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        colors = FilterChipDefaults.filterChipColors(containerColor = colors.tile, labelColor = colors.foreground,
            selectedContainerColor = colors.accent.copy(alpha = .17f), selectedLabelColor = colors.foreground))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArgumentPicker(entry: KlyroDevToolEntry, value: String, onValueChange: (String) -> Unit) {
    val colors = LocalKlyroColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (entry.argumentChoices.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                entry.argumentChoices.forEach { choice ->
                    FilterChip(selected = value == choice, onClick = { onValueChange(choice) }, label = { Text(choice) },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                        colors = FilterChipDefaults.filterChipColors(containerColor = colors.tile, labelColor = colors.foreground,
                            selectedContainerColor = colors.accent.copy(alpha = .17f), selectedLabelColor = colors.foreground))
                }
            }
        }
        OutlinedTextField(value = value, onValueChange = onValueChange,
            label = { Text(entry.argumentHint.ifBlank { "argument" }) },
            supportingText = { Text(if (entry.requiresArgument) "Required" else "Optional") },
            isError = entry.requiresArgument && value.isBlank(), singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                .testTag("devtool-argument-input"),
            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner))
    }
}
