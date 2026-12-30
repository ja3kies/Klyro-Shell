package com.oryn.terminal.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.oryn.terminal.ui.motion.klyroPressScale
import com.oryn.terminal.ui.motion.klyroStaggeredEntrance
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import com.oryn.terminal.rememberHomeMotionEnabled

import androidx.activity.compose.BackHandler
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryn.terminal.core.KlyroCounts
import com.oryn.terminal.core.KlyroTextLimit
import com.oryn.terminal.R
import com.oryn.terminal.plugins.KlyroPluginManager
import com.oryn.terminal.plugins.KlyroPluginRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Acode-inspired Installed / Explore manager, intentionally no remote code execution. */
@Composable
internal fun KlyroPluginsPage(onBack: () -> Unit, title: String = "Plugins", backLabel: String? = null) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val manager = remember(context) { KlyroPluginManager(context) }
    val scope = rememberCoroutineScope()
    var mutationBusy by remember { mutableStateOf(false) }
    var previewBusy by remember { mutableStateOf(false) }
    var installed by remember { mutableStateOf<List<KlyroPluginRecord>>(emptyList()) }
    var page by rememberSaveable { mutableStateOf("explore") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val motionEnabled = rememberHomeMotionEnabled()
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun closeSearch() {
        keyboard?.hide()
        searching = false
        query = ""
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<KlyroPluginRecord?>(null) }
    var pendingImportUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingBundledId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmedBundledId by rememberSaveable { mutableStateOf<String?>(null) }
    // These IDs identify a confirmed operation after Activity recreation.
    var confirmedImportId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmedRemovalId by rememberSaveable { mutableStateOf<String?>(null) }

    val confirmedMutationPending = confirmedBundledId != null ||
        confirmedImportId != null || confirmedRemovalId != null

    // A revision cancels stale IO refreshes: an older read cannot overwrite a
    // newer registry snapshot when two rapid writes finish out of order.
    var registryLoading by remember { mutableStateOf(true) }
    var registryReadFailed by remember { mutableStateOf(false) }
    var registryRevision by remember { mutableStateOf(0) }
    DisposableEffect(manager) {
        // Listen first, then refresh to close the registration/read race.
        val stopObserving = manager.observeRegistry {
            scope.launch { registryRevision += 1 }
        }
        scope.launch { registryRevision += 1 }
        onDispose { stopObserving() }
    }
    LaunchedEffect(manager, registryRevision) {
        registryLoading = true
        val result = withContext(Dispatchers.IO) { runCatching { manager.installed() } }
        result.onSuccess {
            installed = it
            if (registryReadFailed) error = null
            registryReadFailed = false
        }.onFailure {
            registryReadFailed = true
            error = it.message?.let { message ->
                KlyroTextLimit.takeCodePoints(message, 160)
            } ?: context.getString(R.string.plugins_error_load)
        }
        registryLoading = false
    }
    // Recover after rotation if the old Activity's confirmed commit never
    // reports completion (e.g. its coroutine failed after destruction).
    // Do not retain an unresponsive disabled dialog indefinitely.
    LaunchedEffect(confirmedBundledId, confirmedImportId, confirmedRemovalId, mutationBusy, registryRevision) {
        if (confirmedMutationPending.not()) return@LaunchedEffect
        if (mutationBusy) return@LaunchedEffect
        delay(10_000L)
        val refreshed = withContext(Dispatchers.IO) { runCatching { manager.installed() } }
            .getOrElse { failure ->
                confirmedBundledId = null
                confirmedImportId = null
                confirmedRemovalId = null
                registryReadFailed = true
                error = failure.message?.let { KlyroTextLimit.takeCodePoints(it, 160) }
                    ?: context.getString(R.string.plugins_error_confirm)
                return@LaunchedEffect
            }
        installed = refreshed
        registryReadFailed = false
        val ids = refreshed.map { it.id }.toSet()
        val stuck = (confirmedBundledId?.let { it !in ids } == true) ||
            (confirmedImportId?.let { it !in ids } == true) ||
            (confirmedRemovalId?.let { it in ids } == true)
        if (stuck) {
            confirmedBundledId = null
            confirmedImportId = null
            confirmedRemovalId = null
            error = "The previous operation could not be confirmed. Review the list before retrying."
        }
    }
    LaunchedEffect(installed, registryLoading, registryReadFailed,
        pendingBundledId, confirmedBundledId, confirmedImportId, confirmedRemovalId) {
        if (registryLoading || registryReadFailed) return@LaunchedEffect
        val installedIds = installed.map { it.id }.toSet()
        val bundledId = pendingBundledId
        val confirmedBundle = confirmedBundledId
        val importedId = confirmedImportId
        val removedId = confirmedRemovalId
        if (bundledId != null && bundledId in installedIds) {
            pendingBundledId = null
            confirmedBundledId = null
            page = "installed"
            error = null
        }
        if (confirmedBundle != null && confirmedBundle in installedIds) {
            confirmedBundledId = null
            page = "installed"
        }
        if (importedId != null && importedId in installedIds) {
            pendingImport = null
            pendingImportUri = null
            confirmedImportId = null
            page = "installed"
            error = null
        }
        if (removedId != null && removedId !in installedIds) {
            removeId = null
            confirmedRemovalId = null
            error = null
        }
    }
    fun navigateBack() {
        // Visible Home and Android Back must unwind the same dialog stack.
        if (mutationBusy || confirmedMutationPending) return
        when {
            pendingImport != null || pendingImportUri != null -> {
                pendingImport = null; pendingImportUri = null
                confirmedImportId = null; error = null
            }
            pendingBundledId != null -> {
                pendingBundledId = null; confirmedBundledId = null; error = null
            }
            removeId != null -> { removeId = null; confirmedRemovalId = null; error = null }
            searching -> closeSearch()
            else -> onBack()
        }
    }
    BackHandler { navigateBack() }
    fun applyChange(action: () -> Unit, onSuccess: () -> Unit = {}) {
        if (mutationBusy) return
        if (registryLoading || registryReadFailed) return
        mutationBusy = true
        scope.launch {
            // A confirmed registry transaction must finish even if this
            // Composable is destroyed by rotation. Cross-instance writes are locked.
            val result = withContext(Dispatchers.IO + NonCancellable) {
                runCatching {
                    action()
                    manager.installed()
                }
            }
            mutationBusy = false
            result.onSuccess { updated ->
                installed = updated
                error = null
                onSuccess()
            }.onFailure { failure ->
                confirmedBundledId = null
                confirmedImportId = null
                confirmedRemovalId = null
                error = failure.message?.let { KlyroTextLimit.takeCodePoints(it, 160) } ?: "Action failed"
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !registryLoading && !previewBusy && !mutationBusy && !confirmedMutationPending) {
            pendingImport = null
            error = null
            pendingImportUri = uri.toString()
        }
    }
    // A rotation re-parses the same bounded local document, but never installs it.
    LaunchedEffect(pendingImportUri) {
        val selectedUri = pendingImportUri ?: run {
            previewBusy = false
            return@LaunchedEffect
        }
        previewBusy = true
        val result = withContext(Dispatchers.IO) {
            runCatching { manager.previewManifest(Uri.parse(selectedUri)) }
        }
        previewBusy = false
        if (pendingImportUri != selectedUri) return@LaunchedEffect
        result.onSuccess { pendingImport = it; error = null }
            .onFailure { failure ->
                error = failure.message?.let { KlyroTextLimit.takeCodePoints(it, 160) } ?: context.getString(R.string.plugins_error_invalid)
                pendingImportUri = null
            }
    }

    val exploreScroll = rememberScrollState()
    val installedScroll = rememberScrollState()
    val pageScroll = if (page == "installed") installedScroll else exploreScroll
    val catalog = if (page == "installed") installed else KlyroPluginManager.bundled
    val visible = remember(catalog, query) {
        val term = query.trim()
        if (term.isEmpty()) catalog else catalog.filter { pack ->
            pack.name.contains(term, true) || pack.description.contains(term, true) || pack.id.contains(term, true) ||
                pack.commands.any { it.label.contains(term, true) || it.insert.contains(term, true) || it.description.contains(term, true) }
        }
    }
    // Keep navigation in view normally, but retain a full-page scroll escape
    // when a short viewport or large text would leave no room for the list.
    val scrollWholePage = LocalConfiguration.current.screenHeightDp < 600 ||
        LocalDensity.current.fontScale >= 1.3f
    Column(
        modifier = Modifier.fillMaxSize()
            .then(if (scrollWholePage) Modifier.verticalScroll(pageScroll) else Modifier)
            .padding(horizontal = KlyroUiMetrics.sheetGutter, vertical = KlyroUiMetrics.spaceLg),
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            TextButton(
                onClick = ::navigateBack,
                enabled = !mutationBusy && !confirmedMutationPending,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
            ) {
                Icon(painterResource(R.drawable.hugeicons_arrow_left_01),
                    contentDescription = null, modifier = Modifier.size(20.dp))
                when {
                    searching -> Text(stringResource(R.string.action_back))
                    backLabel != null -> Text(backLabel)
                    else -> Text(stringResource(R.string.action_home))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    color = colors.foreground,
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.plugins_insert_hint),
                    color = colors.muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            IconButton(onClick = {
                if (searching) closeSearch() else searching = true
            }) {
                Icon(painterResource(if (searching) R.drawable.hugeicons_cancel_circle
                    else R.drawable.hugeicons_search_01),
                    if (searching) stringResource(R.string.plugins_close_search) else stringResource(R.string.plugins_search),
                    tint = colors.foreground)
            }
        }

        // Hero: curated toolkit identity (not a generic store list).
        if (!searching && page == "explore") {
            Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Text(stringResource(R.string.plugins_hero_title),
                        color = colors.foreground, fontWeight = FontWeight.SemiBold,
                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.plugins_hero_body),
                        color = colors.muted, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                        KlyroPluginStatChip(stringResource(R.string.plugins_stat_available, KlyroPluginManager.bundled.size))
                        KlyroPluginStatChip(stringResource(R.string.plugins_stat_installed, installed.size))
                    }
                }
            }
        }

        if (searching) {
            OutlinedTextField(value = query, onValueChange = {
                query = KlyroTextLimit.takeCodePoints(it, 128)
            }, modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                shape = KlyroUiMetrics.inputFieldShape,
                label = { Text(stringResource(R.string.plugins_find_pack)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = {
                        query = ""
                        searchFocus.requestFocus()
                        keyboard?.show()
                    }) { Icon(painterResource(R.drawable.hugeicons_cancel_circle), stringResource(R.string.plugins_clear_query)) }
                })
            LaunchedEffect(Unit) { searchFocus.requestFocus() }
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .selectableGroup()
                .background(colors.key, RoundedCornerShape(KlyroUiMetrics.selectedCorner))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("explore" to stringResource(R.string.plugins_tab_explore), "installed" to
                if (registryLoading || registryReadFailed) stringResource(R.string.plugins_tab_installed)
                else stringResource(R.string.plugins_tab_installed_count, installed.size)).forEach { (id, label) ->
                val selected = page == id
                val enabled = !mutationBusy && !confirmedMutationPending
                val pressSource = remember(id) { MutableInteractionSource() }
                val pressed by pressSource.collectIsPressedAsState()
                val motion = rememberHomeMotionEnabled()
                val tabCorner by animateDpAsState(if (selected) KlyroUiMetrics.controlCorner else 22.dp,
                    if (motion) tween(220) else snap(), label = "plugin-tab-corner")
                val tabColor by animateColorAsState(if (selected) colors.sheet else colors.key,
                    if (motion) tween(180) else snap(), label = "plugin-tab-background")
                val tabInk by animateColorAsState(if (selected) colors.foreground else colors.muted,
                    if (motion) tween(180) else snap(), label = "plugin-tab-ink")
                Surface(
                    modifier = Modifier.weight(1f)
                        .heightIn(min = KlyroUiMetrics.minTouch)
                        .clip(RoundedCornerShape(tabCorner))
                        .clickable(
                            interactionSource = pressSource, indication = LocalIndication.current,
                            enabled = enabled, role = Role.Tab
                        ) {
                            if (selected) scope.launch {
                                if (motion) pageScroll.animateScrollTo(0) else pageScroll.scrollTo(0)
                            }
                            page = id
                            error = null
                        }
                        .semantics { this.selected = selected },
                    shape = RoundedCornerShape(tabCorner),
                    color = tabColor,
                    border = if (selected) BorderStroke(1.dp, colors.foreground) else null,
                    contentColor = colors.foreground
                ) {
                    Text(label, color = tabInk, modifier = Modifier.klyroPressScale(pressed, enabled)
                        .padding(horizontal = 8.dp, vertical = 11.dp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().then(
                if (scrollWholePage) Modifier else Modifier.weight(1f).verticalScroll(pageScroll)
            ),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
        ) {
            if (mutationBusy || confirmedMutationPending) {
                KlyroInlineNotice(stringResource(R.string.plugins_updating))
            }
            if (registryLoading) KlyroInlineNotice(stringResource(R.string.plugins_loading))
            if (registryReadFailed) {
                KlyroInlineNotice(error ?: stringResource(R.string.plugins_error_load_retry), isError = true)
            } else {
                error?.let { KlyroInlineNotice(it, isError = true) }
            }
            if (registryReadFailed) {
                TextButton(
                    onClick = { registryRevision += 1 },
                    enabled = !registryLoading && !mutationBusy && !confirmedMutationPending,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.action_retry)) }
            }
            if (query.isNotBlank() && !registryLoading && !registryReadFailed) {
                Text(if (visible.size == 1) stringResource(R.string.plugins_match_one) else stringResource(R.string.plugins_match_many, visible.size),
                    color = colors.muted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (visible.isEmpty()) KlyroEmptyState(
                    title = stringResource(R.string.plugins_no_matches),
                    detail = stringResource(R.string.plugins_no_matches_detail),
                    actionLabel = stringResource(R.string.plugins_show_all), onAction = ::closeSearch,
                    trailing = false)
            }
            if (page == "installed") {
                if (query.isBlank() && installed.isEmpty() && !registryLoading && !registryReadFailed) {
                    KlyroEmptyState(
                        title = stringResource(R.string.plugins_none_installed),
                        detail = stringResource(R.string.plugins_none_installed_detail),
                        actionLabel = stringResource(R.string.plugins_browse),
                        onAction = { page = "explore" }
                    )
                }
                visible.forEachIndexed { index, plugin ->
                    androidx.compose.runtime.key(plugin.id) {
                    Surface(
                        color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
                    ) {
                        Column(Modifier.fillMaxWidth().klyroStaggeredEntrance(index, "installed-${plugin.id}")
                            .animateContentSize(if (motionEnabled) tween(180) else snap())
                            .padding(KlyroUiMetrics.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PluginHeading(plugin, "v${plugin.version} · ${stringResource(R.string.plugins_command_count, plugin.commands.size)}")
                            val expanded = expandedId == plugin.id
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                            val commandsRotation by animateFloatAsState(
                                if (expanded) 90f else 0f,
                                if (motionEnabled) tween(180) else androidx.compose.animation.core.snap(),
                                label = "plugin-commands-chevron"
                            )
                            TextButton(onClick = { expandedId = if (expanded) null else plugin.id },
                                modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)
                                    .semantics {
                                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                                    }) {
                                Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
                                    Modifier.size(KlyroUiMetrics.glyphSmall).rotate(commandsRotation))
                                Text(if (expanded) stringResource(R.string.plugins_hide_commands) else stringResource(R.string.plugins_view_commands))
                            }
                            val removeLabel = stringResource(R.string.plugins_remove_name, plugin.name)
                            TextButton(
                                onClick = { error = null; removeId = plugin.id },
                                enabled = !registryLoading && !mutationBusy && !confirmedMutationPending && !registryReadFailed,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = colors.danger, disabledContentColor = colors.muted
                                ),
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                    .semantics { contentDescription = removeLabel }
                            ) {
                                Text(stringResource(R.string.action_remove))
                            }
                            }
                            if (expanded) SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    plugin.commands.forEach { command ->
                                        Text(command.insert, color = colors.foreground,
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                                    }
                                }
                            }
                            val toggleLabel = if (plugin.enabled) stringResource(R.string.plugins_disable_name, plugin.name)
                                else stringResource(R.string.plugins_enable_name, plugin.name)
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                    .toggleable(
                                        value = plugin.enabled,
                                        enabled = !registryLoading && !mutationBusy && !confirmedMutationPending && !registryReadFailed,
                                        role = Role.Switch,
                                        onValueChange = { checked ->
                                            applyChange({ manager.setEnabled(plugin.id, checked) })
                                        }
                                    ).semantics {
                                        contentDescription = toggleLabel
                                    }) {
                                Text(if (plugin.enabled) stringResource(R.string.plugins_enabled) else stringResource(R.string.plugins_disabled),
                                    modifier = Modifier.weight(1f),
                                    color = colors.muted, fontSize = 12.sp)
                                Switch(checked = plugin.enabled,
                                    onCheckedChange = null,
                                    enabled = !registryLoading && !mutationBusy && !confirmedMutationPending && !registryReadFailed,
                                    modifier = Modifier.clearAndSetSemantics { })
                            }

                        }
                    }
                    }
                }
            } else {
                visible.forEachIndexed { index, plugin ->
                    androidx.compose.runtime.key(plugin.id) {
                    val isInstalled = installed.any { it.id == plugin.id }
                    KlyroExplorePluginCard(
                        plugin = plugin,
                        isInstalled = isInstalled,
                        enabled = !registryLoading && !mutationBusy && !confirmedMutationPending && !registryReadFailed,
                        onAdd = { error = null; pendingBundledId = plugin.id },
                        entranceIndex = index
                    )
                    }
                }
                if (query.isBlank()) Surface(color = colors.chrome,
                    shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                    Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.plugins_import_title), color = colors.foreground,
                            fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.plugins_import_body),
                            color = colors.muted, fontSize = 12.sp)
                        KlyroSecondaryButton(
                            onClick = {
                                // Common SAF providers expose JSON as application/json,
                                // text/plain or octet-stream. Avoid showing every media file.
                                importPicker.launch(arrayOf(
                                    "application/json", "application/x-json",
                                    "text/plain", "application/octet-stream"
                                ))
                            },
                            enabled = !registryLoading && !previewBusy && !mutationBusy && !confirmedMutationPending && !registryReadFailed &&
                                pendingImportUri == null,
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) {
                            Icon(painterResource(R.drawable.hugeicons_file_01),
                                contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(if (previewBusy) stringResource(R.string.plugins_reading_file) else stringResource(R.string.plugins_choose_file))
                        }
                    }
                }
            }
        }
    }

    pendingBundledId?.let { id ->
        val record = KlyroPluginManager.bundled.firstOrNull { it.id == id }
        if (record != null) {
            KlyroDialog(

                onDismissRequest = {
                    if (!mutationBusy && !confirmedMutationPending) {
                        pendingBundledId = null; error = null
                    }
                },
                containerColor = colors.sheet,
                title = { Text(stringResource(R.string.plugins_add_title, record.name)) },
                text = {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                    ) {
                        item {
                            Text(stringResource(R.string.plugins_bundled_meta, record.commands.size),
                                color = colors.muted)
                        }
                        item {
                            Text(stringResource(R.string.plugins_insert_suggestion),
                                color = colors.foreground)
                        }
                        items(record.commands) { command ->
                            Text(command.insert, color = colors.foreground,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontSize = 12.sp)
                        }
                        if (error != null) item {
                            KlyroInlineNotice(error.orEmpty(), isError = true)
                        }
                    }
                },
                confirmButton = {
                    KlyroModalPrimaryButton(
                        enabled = !registryLoading && !mutationBusy && !confirmedMutationPending && !registryReadFailed,
                        onClick = {
                            confirmedBundledId = id
                            applyChange({ manager.installBundled(id) }) {
                                pendingBundledId = null
                                confirmedBundledId = null
                                page = "installed"
                            }
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { if (confirmedBundledId == id) Text(stringResource(R.string.plugins_adding)) else Text(stringResource(R.string.plugins_add_pack)) }
                },
                dismissButton = {
                    KlyroModalQuietButton(
                        enabled = !registryLoading && !mutationBusy && !confirmedMutationPending,
                        onClick = {
                            pendingBundledId = null; confirmedBundledId = null; error = null
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        } else {
            KlyroDialog(
                onDismissRequest = { pendingBundledId = null; error = null },
                containerColor = colors.sheet,
                title = { Text(stringResource(R.string.plugins_unavailable_title)) },
                text = { Text(stringResource(R.string.plugins_unavailable_body)) },
                confirmButton = {
                    KlyroModalQuietButton(onClick = { pendingBundledId = null; error = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }
    }

    pendingImport?.let { record ->
        KlyroDialog(

            onDismissRequest = {
                if (!mutationBusy && !confirmedMutationPending) {
                    pendingImport = null; pendingImportUri = null; error = null
                }
            },
            containerColor = colors.sheet,
            title = { Text(stringResource(R.string.plugins_install_title, record.name)) },
            text = {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text(stringResource(R.string.plugins_install_meta, record.commands.size, record.version),
                            color = colors.muted)
                    }
                    items(record.commands) { command ->
                        Text(command.insert, color = colors.foreground,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = 12.sp)
                    }
                    item {
                        Text(stringResource(R.string.plugins_insert_only),
                            color = colors.warningInk, fontSize = 12.sp)
                    }
                    error?.let { message -> item { KlyroInlineNotice(message, isError = true) } }
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(enabled = !registryLoading && !mutationBusy && !confirmedMutationPending && !registryReadFailed, onClick = {
                    confirmedImportId = record.id
                    applyChange({ manager.installPreview(record) }) {
                        pendingImport = null
                        pendingImportUri = null
                        confirmedImportId = null
                        page = "installed"
                    }
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { if (confirmedImportId == record.id) Text(stringResource(R.string.plugins_installing)) else Text(stringResource(R.string.action_install)) }
            },
            dismissButton = {
                KlyroModalQuietButton(
                    onClick = {
                        pendingImport = null; pendingImportUri = null
                        confirmedImportId = null; error = null
                    },
                    enabled = !registryLoading && !mutationBusy && !confirmedMutationPending,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    removeId?.let { id ->
        val item = installed.firstOrNull { it.id == id }
        KlyroDialog(

            onDismissRequest = {
                if (!mutationBusy && !confirmedMutationPending) {
                    removeId = null; error = null
                }
            },
            containerColor = colors.sheet,
            title = { Text(when {
                item != null -> stringResource(R.string.plugins_remove_title, item.name)
                registryLoading -> stringResource(R.string.plugins_loading_one)
                else -> stringResource(R.string.plugins_unavailable_one)
            }) },
            text = {
                Column {
                    Text(when {
                        item != null -> stringResource(R.string.plugins_remove_body)
                        registryLoading -> stringResource(R.string.plugins_loading_list)
                        else -> stringResource(R.string.plugins_remove_gone)
                    })
                    error?.let { KlyroInlineNotice(it, isError = true) }
                }
            },
            confirmButton = {
                KlyroModalDangerButton(enabled = item != null && !mutationBusy && !confirmedMutationPending && !registryReadFailed && !registryLoading,
                    onClick = {
                    if (item == null) return@KlyroModalDangerButton
                    confirmedRemovalId = id
                    applyChange({ manager.uninstall(id) }) {
                        removeId = null
                        confirmedRemovalId = null
                    }
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(if (confirmedRemovalId == id) stringResource(R.string.plugins_removing) else stringResource(R.string.action_remove), fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                KlyroModalQuietButton(
                    onClick = {
                        removeId = null; confirmedRemovalId = null; error = null
                    },
                    enabled = !mutationBusy && !confirmedMutationPending,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
internal fun KlyroPluginStatChip(label: String) {
    val colors = LocalKlyroColors.current
    Surface(color = colors.key, shape = RoundedCornerShape(999.dp)) {
        Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = colors.muted, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun KlyroExplorePluginCard(
    plugin: KlyroPluginRecord,
    isInstalled: Boolean,
    enabled: Boolean,
    onAdd: () -> Unit,
    entranceIndex: Int = 0
) {
    val colors = LocalKlyroColors.current
    Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
        BoxWithConstraints(Modifier.fillMaxWidth().klyroStaggeredEntrance(entranceIndex, "explore-${plugin.id}").padding(12.dp)) {
            val stacked = maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f
            val addAction: @Composable () -> Unit = {
                if (isInstalled) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) { }) {
                        Icon(painterResource(R.drawable.hugeicons_checkmark_circle_01),
                            contentDescription = null, tint = colors.foreground,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.plugins_installed), color = colors.foreground, fontSize = 13.sp)
                    }
                } else {
                    val reviewLabel = stringResource(R.string.plugins_review_add, plugin.name)
                    KlyroSecondaryButton(
                        enabled = enabled, onClick = onAdd,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).semantics {
                            contentDescription = reviewLabel
                        },
                        accentAction = false
                    ) { Text(stringResource(R.string.action_review)) }
                }
            }
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    PluginHeading(plugin, stringResource(R.string.plugins_command_count, plugin.commands.size))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { addAction() }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PluginHeading(plugin, stringResource(R.string.plugins_command_count, plugin.commands.size), Modifier.weight(1f))
                    addAction()
                }
            }
        }
    }
}

@Composable
private fun PluginHeading(plugin: KlyroPluginRecord, detail: String, modifier: Modifier = Modifier) {
    val colors = LocalKlyroColors.current
    Row(modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
        verticalAlignment = Alignment.CenterVertically) {
        Surface(color = colors.key,
            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
            Icon(painterResource(when (plugin.id) {
                "app.klyro.files" -> R.drawable.hugeicons_folder_01
                "app.klyro.git" -> R.drawable.hugeicons_terminal
                "app.klyro.system" -> R.drawable.hugeicons_pulse_rectangle_01
                "app.klyro.git-review" -> R.drawable.hugeicons_clipboard_list
                "app.klyro.storage" -> R.drawable.hugeicons_information_square
                "app.klyro.project" -> R.drawable.hugeicons_grid2x2
                else -> R.drawable.hugeicons_puzzle
            }),
                contentDescription = null, tint = colors.muted,
                modifier = Modifier.padding(10.dp).size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(plugin.name, fontWeight = FontWeight.SemiBold, color = colors.foreground,
                fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.semantics { heading() })
            Text(plugin.description, color = colors.muted, fontSize = 12.sp, lineHeight = 17.sp)
            if (detail.isNotBlank()) {
                Text(detail, color = colors.muted, fontSize = 12.sp)
            }
        }
    }
}
