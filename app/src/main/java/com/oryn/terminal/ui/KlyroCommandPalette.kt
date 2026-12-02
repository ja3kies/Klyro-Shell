package com.oryn.terminal.ui

import android.content.Context

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.semantics.heading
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
import com.oryn.terminal.KlyroFirstCommandPolicy
import com.oryn.terminal.core.KlyroTextLimit
import com.oryn.terminal.plugins.KlyroPluginManager
import com.oryn.terminal.plugins.KlyroPluginCommand
import com.oryn.terminal.plugins.KlyroDevToolEntry
import com.oryn.terminal.plugins.KlyroDevToolsCatalog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Command discovery, not a second Settings/tools menu. Built-in shell commands
 * insert literal text without Enter. Developer Tools explicitly distinguish
 * insert-only, interactive, read-only and confirmed state-changing execution.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun KlyroCommandPalette(
    installedPrefix: File?,
    pluginCommands: List<KlyroPluginCommand>,
    onInsert: (String) -> Boolean,
    onDismiss: () -> Unit,
    workspaceId: String? = null,
    workspaceName: String? = null,
    pluginRegistryNotice: String? = null,
    pluginRegistryFailed: Boolean = false,
    onRetryPlugins: () -> Unit = {},
    isPluginCommandActive: (KlyroPluginCommand) -> Boolean = { it in pluginCommands },
    devToolEntries: List<KlyroDevToolEntry> = emptyList(),
    devToolAvailableIds: Set<String> = emptySet(),
    onInsertDevTool: (KlyroDevToolEntry, String?) -> Boolean = { _, _ -> false },
    onRunDevTool: (KlyroDevToolEntry, String?) -> Boolean = { _, _ -> false },
    devToolFavoriteIds: Set<String> = emptySet(),
    devToolWorkspaceFavoriteIds: Set<String> = emptySet(),
    devToolWorkspaceId: String? = null,
    devToolWorkspaceName: String = "Workspace",
    onToggleDevToolFavorite: (String, com.oryn.terminal.plugins.KlyroDevToolFavoriteScope) -> Unit = { _, _ -> },
    onDevToolUnavailableFeedback: (KlyroDevToolEntry) -> Unit = {},
    onImportDevTools: (android.net.Uri) -> Unit = {},
    onExportDevTools: (android.net.Uri) -> Unit = {},
    onRetryDevTools: () -> Unit = {},
    devToolReadFailed: Boolean = false,
    devToolErrorMessage: String? = null
) {
    val colors = LocalKlyroColors.current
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
    // Feedback about a rejected insertion or a full quick-access list is part
    // of the task state, so rotation must not silently dismiss it.
    var info by rememberSaveable { mutableStateOf<String?>(null) }
    var unsafeFeedback by rememberSaveable { mutableStateOf(false) }
    var pendingCautionCommand by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCautionId by rememberSaveable { mutableStateOf<String?>(null) }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    var availableOnly by rememberSaveable { mutableStateOf(false) }
    var confirmClearRecent by rememberSaveable { mutableStateOf(false) }
    var clearRecentFailed by rememberSaveable { mutableStateOf(false) }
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
            info = "Quick access holds up to 8 commands. Remove one to make room."
            return
        }
        val previousIds = pinnedIds
        pinnedIds = next
        val saved = prefs.edit().putString("pinned",
            KlyroCommandQuickAccess.encode(next, KlyroCommandQuickAccess.MAX_PINNED)).commit()
        if (!saved) {
            pinnedIds = previousIds
            unsafeFeedback = true
            info = "Quick access could not be saved on this device. Try again."
            return
        }
        info = null
        unsafeFeedback = false
    }
    val availableCommands by produceState<Set<String>?>(null, installedPrefix) {
        value = withContext(Dispatchers.IO) {
            KlyroCommandQuickAccess.available(KlyroCommandCatalog.all(), installedPrefix)
                .mapTo(mutableSetOf()) { it.command }
        }
    }
    val matches = remember(query, pinnedIds, recentIds, pinnedOnly, availableOnly, availableCommands) {
        val ranked = KlyroCommandQuickAccess.rank(
            KlyroCommandCatalog.search(query), pinnedIds, recentIds, query
        )
        val selected = if (pinnedOnly) ranked.filter { it.command in pinnedIds } else ranked
        if (availableOnly) selected.filter { it.command in availableCommands.orEmpty() } else selected
    }
    // Plugin templates have no verified executable/dependency status.
    // Do not include them when the user explicitly requests Available.
    val pluginMatches = remember(query, pluginCommands, pinnedOnly, availableOnly) {
        if (pinnedOnly || availableOnly) emptyList() else pluginCommands.distinctBy { it.label to it.insert }.filter { command ->
            KlyroCommandSearch.matches(query, command.label,
                command.description + " " + command.insert)
        }
    }

    val allDevToolFavorites = devToolFavoriteIds + devToolWorkspaceFavoriteIds
    val filteredDevTools = remember(query, devToolEntries, pinnedOnly, availableOnly, allDevToolFavorites, devToolAvailableIds, showingGuide) {
        if (showingGuide || devToolEntries.isEmpty()) emptyList()
        else {
            val searched = KlyroDevToolsCatalog.searchIn(devToolEntries, query)
            val favorite = if (pinnedOnly) searched.filter { it.id in allDevToolFavorites } else searched
            if (availableOnly) favorite.filter { it.id in devToolAvailableIds } else favorite
        }
    }
    val resultsScroll = rememberLazyListState()
    LaunchedEffect(query, pinnedOnly, availableOnly, filteredDevTools.size) {
        if (resultsScroll.layoutInfo.totalItemsCount > 0) resultsScroll.scrollToItem(0)
    }
    val resultCount = matches.size + pluginMatches.size + filteredDevTools.size

    KlyroModalTheme {
        KlyroSheet(onDismissRequest = onDismiss,
            dismissEnabled = pendingCautionCommand == null && !confirmClearRecent) {
            val keyboard = LocalSoftwareKeyboardController.current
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
                    }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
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
                    val searchFocus = remember { FocusRequester() }
                    fun clearSearch() {
                        query = ""; info = null; unsafeFeedback = false
                        searchFocus.requestFocus()
                        keyboard?.show()
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = KlyroTextLimit.takeCodePoints(it, KlyroCommandSearch.MAX_QUERY_LENGTH)
                            info = null
                            unsafeFeedback = false
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        label = { Text("Find a shell command") },
                        leadingIcon = { Icon(painterResource(R.drawable.hugeicons_search_01), null) },
                        placeholder = { Text("pwd, pkg search, exit…") },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = ::clearSearch) {
                                    Icon(painterResource(R.drawable.hugeicons_cancel_circle), "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                    )
                    // The sheet owns a separate window; request focus only once its field is attached.
                    LaunchedEffect(searchFocus) { searchFocus.requestFocus() }
                    Text(
                        "Built-ins insert without Enter; press Enter to run. Developer Tools can run after explicit confirmation. Recent items are not Bash history.",
                        color = colors.muted,
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = {
                            keyboard?.hide()
                            showingRoutines = true
                        }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                            Text("Routines")
                        }
                    TextButton(
                        onClick = {
                            keyboard?.hide()
                            if (KlyroFirstCommandPolicy.safeToInsert(KlyroFirstCommandPolicy.SAFE_STARTER)) {
                                insertCurated(KlyroFirstCommandPolicy.SAFE_STARTER, KlyroFirstCommandPolicy.SAFE_STARTER)
                            }
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Text(KlyroFirstCommandPolicy.SAFE_STARTER_LABEL)
                    }
                    KlyroInlineNotice(KlyroFirstCommandPolicy.SAFE_STARTER_HINT)
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val singleColumn = maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.5f
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        maxItemsInEachRow = if (singleColumn) 1 else 2,
                        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = pinnedOnly,
                            leadingIcon = if (pinnedOnly) ({
                                Icon(painterResource(R.drawable.hugeicons_checkmark_circle_01), null,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                            }) else null,
                            onClick = { pinnedOnly = !pinnedOnly; info = null; unsafeFeedback = false },
                            modifier = Modifier.weight(1f)
                                .heightIn(min = KlyroUiMetrics.minTouch),
                            label = {
                                Text("Quick access ${pinnedIds.size}/8")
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
                            leadingIcon = if (availableOnly) ({
                                Icon(painterResource(R.drawable.hugeicons_checkmark_circle_01), null,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                            }) else null,
                            onClick = { availableOnly = !availableOnly; info = null; unsafeFeedback = false },
                            modifier = Modifier.weight(1f)
                                .heightIn(min = KlyroUiMetrics.minTouch),
                            label = {
                                Text("Available only")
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
                    }
                    if (availableOnly) {
                        KlyroInlineNotice(
                            "Plugin commands are hidden; their dependencies cannot be verified."
                        )
                    }
                    Text(
                        if (availableCommands == null) "Checking installed commands…"
                        else if (resultCount == 1) "1 command"
                        else if (query.isBlank()) "$resultCount commands"
                        else "$resultCount matching commands",
                        color = colors.muted,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    if (recentIds.isNotEmpty() && !pinnedOnly && query.isBlank() && !availableOnly) {
                        Row(modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("Recently inserted · ${recentIds.size}",
                                color = colors.muted, style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { clearRecentFailed = false; confirmClearRecent = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = colors.foreground
                                ), modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                Text("Clear recent")
                            }
                        }
                    }
                    if (!pinnedOnly && !availableOnly && pluginRegistryNotice != null) {
                        KlyroInlineNotice(pluginRegistryNotice, isError = pluginRegistryFailed)
                        if (pluginRegistryFailed) TextButton(onClick = onRetryPlugins) { Text("Retry plugins") }
                    }
                    info?.let { KlyroInlineNotice(it, isError = unsafeFeedback) }
                    LazyColumn(
                        state = resultsScroll,
                        modifier = Modifier.fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = KlyroUiMetrics.paletteListMax),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (availableCommands != null && matches.isEmpty() && pluginMatches.isEmpty() && filteredDevTools.isEmpty()) {
                            item {
                                Column(Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                    Text(
                                        if (pinnedOnly && pinnedIds.isEmpty()) "No quick-access commands yet."
                                        else if (availableOnly) "No available commands match."
                                        else "No matching commands.",
                                        color = colors.muted
                                    )
                                    if (pinnedOnly && pinnedIds.isEmpty()) {
                                        Text("Use the pin on any command to add it here.",
                                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                    }
                                    if (query.isNotBlank() && (pinnedOnly || availableOnly)) {
                                        TextButton(onClick = ::clearSearch,
                                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                            Text("Clear search only")
                                        }
                                    }
                                    TextButton(onClick = {
                                        pinnedOnly = false; availableOnly = false
                                        clearSearch()
                                    }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                        Text("Show all commands")
                                    }
                                }
                            }
                        }
                        if (pluginMatches.isNotEmpty()) {
                            item {
                                Text("Installed plugins", color = colors.muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() })
                            }
                        }
                        items(pluginMatches, key = { "plugin:" + it.label + ":" + it.insert }) { command ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable(
                                    role = Role.Button,
                                    onClickLabel = "Insert " + command.label,
                                    onClick = {
                                        if (!isPluginCommandActive(command)) {
                                            unsafeFeedback = true
                                            info = "This plugin command is no longer available. Refreshing plugins."
                                            onRetryPlugins()
                                        } else if (KlyroPluginManager.safeInsertion(command.insert)) {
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
                                    Icon(painterResource(R.drawable.hugeicons_chevron_right),
                                        contentDescription = null, tint = colors.muted,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                }
                            }
                        }
                        if (pluginMatches.isNotEmpty() && matches.isNotEmpty()) {
                            item {
                                Text("Built-in commands", color = colors.muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() })
                            }
                        }
                        items(matches, key = { it.command }) { entry ->
                            val available = entry.command in availableCommands.orEmpty()
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable(
                                    enabled = availableCommands != null,
                                    role = Role.Button,
                                    onClickLabel = if (available && entry.caution) "Review " + entry.command
                                        else if (available) "Insert " + entry.command
                                        else "Show requirements for " + entry.command,
                                    onClick = {
                                        if (available) {
                                            val snippet = KlyroCommandCatalog.safeInsertion(entry)
                                            if (snippet.isNotEmpty()) {
                                                if (!KlyroCommandCatalog.isInstalled(entry, installedPrefix)) {
                                                    unsafeFeedback = true
                                                    info = "Command is no longer available. Review its requirements."
                                                } else if (entry.caution) {
                                                    keyboard?.hide()
                                                    pendingCautionId = entry.command
                                                    pendingCautionCommand = snippet
                                                } else {
                                                    keyboard?.hide()
                                                    insertCurated(entry.command, snippet)
                                                }
                                            } else {
                                                unsafeFeedback = true
                                                info = "This command has no safe insertion template."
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
                                    Icon(painterResource(if (!available) R.drawable.hugeicons_information_square
                                        else R.drawable.hugeicons_terminal),
                                        contentDescription = null, tint = if (available && entry.caution)
                                            colors.warningInk else colors.muted,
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
                                            overflow = TextOverflow.Ellipsis,
                                            maxLines = 2
                                        )
                                        if (entry.command in pinnedIds || entry.command in recentIds) {
                                            Text(
                                                if (entry.command in pinnedIds) "Quick access"
                                                else "Recently inserted",
                                                color = colors.muted,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (availableCommands != null) Text(
                                            if (!available) "Info" else if (entry.caution)
                                                "Review" else "Insert",
                                            color = if (!available) colors.muted
                                                else if (entry.caution) colors.warningInk else colors.accent,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        val pinned = entry.command in pinnedIds
                                        IconToggleButton(
                                            checked = pinned,
                                            onCheckedChange = { togglePin(entry.command) },
                                            modifier = Modifier.semantics {
                                                contentDescription = if (pinned)
                                                    "Remove ${entry.command} from quick access"
                                                    else "Add ${entry.command} to quick access"
                                            }
                                        ) {
                                            Icon(
                                                painterResource(
                                                    if (pinned) R.drawable.hugeicons_tick_01
                                                    else R.drawable.hugeicons_tick_01
                                                ),
                                                contentDescription = null,
                                                tint = if (pinned) colors.accent else colors.muted,
                                                modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                            )
                                        }
                                    }
                                }
                            }
                        }
            if (devToolEntries.isNotEmpty() || devToolReadFailed || devToolErrorMessage != null) {
                item {
                    KlyroDevToolsSection(
                        devToolEntries = filteredDevTools,
                        availableIds = devToolAvailableIds,
                        globalFavoriteIds = devToolFavoriteIds,
                        workspaceFavoriteIds = devToolWorkspaceFavoriteIds,
                        workspaceId = devToolWorkspaceId,
                        workspaceName = devToolWorkspaceName,
                        onToggleFavorite = onToggleDevToolFavorite,
                        onInsertCommand = onInsertDevTool,
                        onRunCommand = onRunDevTool,
                        onUnavailableFeedback = onDevToolUnavailableFeedback,
                        onClearFilters = { clearSearch(); pinnedOnly = false; availableOnly = false },
                        onRetry = onRetryDevTools,
                        onImportManifest = onImportDevTools,
                        onExportManifest = onExportDevTools,
                        pinnedOnly = pinnedOnly,
                        availableOnly = availableOnly,
                        readFailed = devToolReadFailed,
                        errorMessage = devToolErrorMessage,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            val entry = KlyroCommandCatalog.search("").firstOrNull { it.command == id }
                            if (entry != null && KlyroCommandCatalog.isInstalled(entry, installedPrefix) &&
                                KlyroCommandCatalog.safeInsertion(entry) == command) {
                                insertCurated(entry.command, command)
                            } else {
                                unsafeFeedback = true
                                info = "Command changed or is no longer available. Review it again."
                            }
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent, contentColor = colors.onAccent
                        )
                    ) { Text("Insert command") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingCautionCommand = null
                        pendingCautionId = null
                    }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                        Text("Only the recently inserted list is cleared. Running sessions, " +
                            "Bash history and terminal pinned commands stay unchanged.")
                        if (clearRecentFailed) KlyroInlineNotice(
                            "Recent insertions could not be cleared on this device. Try again.",
                            isError = true
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (prefs.edit().remove("recent_inserts").commit()) {
                            recentIds = emptyList()
                            confirmClearRecent = false
                        } else {
                            clearRecentFailed = true
                        }
                    }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Clear recent") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClearRecent = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
