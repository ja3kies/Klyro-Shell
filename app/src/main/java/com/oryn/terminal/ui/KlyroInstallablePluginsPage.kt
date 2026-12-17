package com.oryn.terminal.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.plugins.InstallableKind
import com.oryn.terminal.plugins.KlyroCatalogRuntime
import com.oryn.terminal.plugins.KlyroCliSection
import com.oryn.terminal.plugins.KlyroCliTools
import com.oryn.terminal.plugins.KlyroInstallable
import com.oryn.terminal.plugins.KlyroInstallableCatalog
import com.oryn.terminal.plugins.KlyroInstallablePolicy
import com.oryn.terminal.plugins.KlyroPackageFailure
import com.oryn.terminal.plugins.KlyroPackageIndexPolicy
import com.oryn.terminal.plugins.KlyroPackageInstallReceipt
import com.oryn.terminal.plugins.KlyroPackageSnapshot
import com.oryn.terminal.plugins.CompanionInventory
import com.oryn.terminal.plugins.CompanionManager
import com.oryn.terminal.plugins.KlyroPackageProgress
import com.oryn.terminal.plugins.PackagePhase
import com.oryn.terminal.plugins.KlyroTerminalPackState
import com.oryn.terminal.plugins.KlyroTerminalPacks
import com.oryn.terminal.plugins.PackageIndexStatus
import com.oryn.terminal.plugins.TerminalPackKind
import com.oryn.terminal.termux.ProotRuntimeInstaller
import com.oryn.terminal.termux.TermuxBootstrapInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

internal data class KlyroWorkspaceReport(val name: String, val total: Int, val finished: Int)

private const val FIGCRAFT_MCP_CODEX = "codex mcp add figcraft -- figcraft-cli mcp"

private enum class AiReference(val label: String, val url: String, val description: Int, val provider: Boolean = false) {
    ANTIGRAVITY("Antigravity CLI", "https://antigravity.google/docs/cli/getting-started?app=antigravity",
        R.string.plugin_cli_antigravity),
    CLAUDE("Claude Code", "https://code.claude.com/docs/en/setup", R.string.plugin_cli_claude),
    OPENCODE("OpenCode", "https://opencode.ai/docs", R.string.plugin_cli_opencode),
    ORI("OpenRouter Ori", "https://learn.openrouter.ai/courses/get-started-with-ori/connect-your-agent",
        R.string.plugin_cli_ori),
    FIGCRAFT("FigCraft MCP", "https://craft.wiki/apps/connect-ai/codex-chatgpt/",
        R.string.plugin_mcp_figcraft_summary),
    DEEPSEEK("DeepSeek", "https://api-docs.deepseek.com/", R.string.plugin_provider_deepseek, true),
    OPENROUTER("OpenRouter", "https://openrouter.ai/docs/quickstart", R.string.plugin_provider_openrouter, true)
}

private enum class ExtensionSection(val title: Int, val filterLabel: Int) {
    THEMES(R.string.plugin_extensions_terminal_themes, R.string.plugin_extensions_filter_themes),
    KEYS(R.string.plugin_extensions_key_profiles, R.string.plugin_extensions_filter_keys),
    OTHER(R.string.plugin_extensions_other, R.string.plugin_extensions_filter_other);

    companion object {
        fun forId(id: String): ExtensionSection = when (KlyroTerminalPacks.kind(id)) {
            TerminalPackKind.THEME -> THEMES
            TerminalPackKind.KEYS -> KEYS
            null -> OTHER
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KlyroInstallablePluginsPage(
    report: KlyroWorkspaceReport,
    runtimeChanging: Boolean = false,
    entryPackage: String? = null,
    readPackageSnapshot: (KlyroCatalogRuntime) -> KlyroPackageSnapshot = KlyroCatalogRuntime::snapshot,
    readPackageCandidate: (KlyroCatalogRuntime, String) -> KlyroPackageIndexPolicy.Candidate? = KlyroCatalogRuntime::candidate,
    updateInstalledPackages: (KlyroCatalogRuntime) -> Int = KlyroCatalogRuntime::upgradeInstalledPackages,
    readCompanionInventory: (KlyroCatalogRuntime) -> List<CompanionInventory> = KlyroCatalogRuntime::companionInventory,
    onBack: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val focus = LocalFocusManager.current
    val runtime = remember(context) { KlyroCatalogRuntime(context) }
    val packPreferences = remember(context) { KlyroTerminalPackPreferences(context) }
    val packs = rememberTerminalPackState()
    val scope = rememberCoroutineScope()
    var installedOnly by rememberSaveable { mutableStateOf(false) }
    var expandedCliSection by rememberSaveable { mutableStateOf<String?>(null) }
    val initialPackage = remember(entryPackage, context) {
        KlyroInstallableCatalog.knownPackage(entryPackage)?.let { entry ->
            KlyroCliTools[entry.id]?.let { entry.copy(description = context.getString(it.summary)) } ?: entry
        }
    }
    var category by rememberSaveable {
        mutableStateOf(if (initialPackage != null) InstallableKind.PACKAGE.name else InstallableKind.EXTENSION.name)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var extensionFilter by rememberSaveable { mutableStateOf<ExtensionSection?>(null) }
    var snapshot by remember { mutableStateOf<KlyroPackageSnapshot?>(null) }
    var companions by remember { mutableStateOf(emptyList<CompanionInventory>()) }
    var readingCompanions by remember { mutableStateOf(false) }
    var packageSearch by remember { mutableStateOf(PackageCatalogSearch()) }
    var searchAttempt by remember { mutableStateOf(0) }
    var lookupFailed by remember { mutableStateOf(false) }
    var snapshotReadRevision by remember { mutableStateOf(-1) }
    var readingSnapshot by remember { mutableStateOf(false) }
    var candidate by remember { mutableStateOf<KlyroPackageIndexPolicy.Candidate?>(null) }
    var candidateReady by remember { mutableStateOf(false) }
    var reportEnabled by remember { mutableStateOf(false) }
    var selected by remember(initialPackage) { mutableStateOf(initialPackage) }
    var selectedReference by rememberSaveable { mutableStateOf<AiReference?>(null) }
    var revision by remember { mutableStateOf(0) }
    var localBusy by remember { mutableStateOf(false) }
    val packageWork by KlyroPackageProgress.state.collectAsState()
    var progressMinimized by remember { mutableStateOf(false) }
    val busy = localBusy || packageWork != null
    var notice by remember { mutableStateOf<String?>(null) }
    val packageInstalled by KlyroPackageProgress.installed.collectAsState()
    var packageFailure by remember { mutableStateOf<KlyroPackageFailure?>(null) }
    var failedPackage by remember { mutableStateOf<KlyroInstallable?>(null) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var confirmUpdateAll by remember { mutableStateOf(false) }
    val gradle = category == GRADLE_CATALOG_TAB
    val packages = category == InstallableKind.PACKAGE.name
    val activeQuery = query.trim()
    val queryValid = KlyroPackageIndexPolicy.searchPattern(activeQuery) != null
    val index = snapshot?.index
    val checkingSnapshot = readingSnapshot || snapshotReadRevision != revision
    val canSearchIndex = !lookupFailed && !checkingSnapshot && index?.searchable == true
    val request = PackageCatalogSearch.Request(activeQuery, revision, searchAttempt)

    LaunchedEffect(runtime, revision) {
        reportEnabled = withContext(Dispatchers.IO) { runCatching(runtime::extensionEnabled).getOrDefault(false) }
    }
    LaunchedEffect(runtime, packages, revision, runtimeChanging, busy) {
        if (runtimeChanging) {
            snapshot = null
            packageSearch = PackageCatalogSearch()
            snapshotReadRevision = -1
            lookupFailed = false
            return@LaunchedEffect
        }
        if (!packages || busy) return@LaunchedEffect
        readingSnapshot = true
        try {
            snapshot = runInterruptible(Dispatchers.IO) { readPackageSnapshot(runtime) }
            lookupFailed = false
            snapshotReadRevision = revision
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            lookupFailed = true
            snapshotReadRevision = revision
        } finally {
            readingSnapshot = false
        }
    }
    LaunchedEffect(runtime, packages, installedOnly, revision, runtimeChanging, busy) {
        if (runtimeChanging) companions = emptyList()
        if (!packages || !installedOnly || runtimeChanging || busy) return@LaunchedEffect
        readingCompanions = true
        try {
            companions = runInterruptible(Dispatchers.IO) { readCompanionInventory(runtime) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            companions = emptyList()
        } finally {
            readingCompanions = false
        }
    }
    LaunchedEffect(runtime, request, canSearchIndex, packages, installedOnly, queryValid, runtimeChanging, busy) {
        if (!packages || installedOnly || !queryValid || !canSearchIndex || runtimeChanging || busy ||
            packageSearch.completed(request)) return@LaunchedEffect
        delay(300)
        try {
            val result = runInterruptible(Dispatchers.IO) { runtime.search(request.query) }
            packageSearch = packageSearch.succeed(request, result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            packageSearch = packageSearch.fail(request)
        }
    }
    LaunchedEffect(runtime, selected, canSearchIndex, revision, busy, runtimeChanging) {
        val entry = selected
        candidate = null
        candidateReady = false
        if (entry?.kind != InstallableKind.PACKAGE || !canSearchIndex || busy || runtimeChanging) return@LaunchedEffect
        try {
            candidate = runInterruptible(Dispatchers.IO) { readPackageCandidate(runtime, entry.id) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            candidate = null
        } finally {
            candidateReady = true
        }
    }

    BackHandler { if (!busy) { if (selected != null) selected = null else onBack() } }

    fun perform(
        packageWrite: Boolean = false,
        reopenAfterRefresh: KlyroInstallable? = null,
        installing: KlyroInstallable? = null,
        updatingInstalled: Boolean = false,
        action: () -> String
    ) {
        if (busy) return
        if (packageWrite && (runtimeChanging || TermuxBootstrapInstaller.isBusy() ||
                ProotRuntimeInstaller.isBusy() || !KlyroInstallablePolicy.tryBeginPackageWrite())) {
            notice = "Wait for the current package or runtime operation to finish."
            return
        }
        val attempted = selected
        selected = null
        localBusy = true
        notice = null
        packageFailure = null
        failedPackage = null
        if (packageWrite) {
            progressMinimized = false
            KlyroPackageProgress.begin(
                installing?.name, refresh = installing == null, upgrading = updatingInstalled
            )
            candidate = null
            candidateReady = false
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val result = withContext(Dispatchers.IO + NonCancellable) {
                    action().also { value ->
                        installing?.let { entry ->
                            KlyroPackageProgress.recordInstall(KlyroPackageInstallReceipt(entry.id, entry.name, value))
                        }
                    }
                }
                if (installing == null) notice = result
                if (reopenAfterRefresh != null) {
                    snapshot = null
                    selected = reopenAfterRefresh
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: KlyroPackageFailure) {
                packageFailure = failure
                if (failure.canRefreshIndex) failedPackage = attempted
            } catch (error: Exception) {
                notice = error.message?.take(220) ?: "The operation didn’t complete."
            } finally {
                if (packageWrite) {
                    KlyroPackageProgress.finish()
                    KlyroInstallablePolicy.endPackageWrite()
                }
                revision++
                localBusy = false
            }
        }
    }

    val indexResults = packageSearch.resultsFor(request).takeIf { queryValid && !runtimeChanging }
    val searchFailed = packageSearch.failed(request)
    val searchingIndex = packages && !installedOnly && !busy && !runtimeChanging && queryValid &&
        canSearchIndex && !packageSearch.completed(request)
    val hasPreviousResults = indexResults?.isNotEmpty() == true &&
        (!canSearchIndex || !packageSearch.fresh(request))
    val trustedInstalled = snapshot?.installed.orEmpty().takeIf {
        !checkingSnapshot && !lookupFailed && !runtimeChanging
    }.orEmpty()
    val extensions = remember { KlyroInstallableCatalog.extensions }
    val curatedCliResults = if (packages && !installedOnly) KlyroCliTools.entries.mapNotNull { tool ->
        val summary = context.getString(tool.summary)
        if (tool.matches(activeQuery, summary)) KlyroInstallableCatalog.pkg(tool.id, tool.name, summary) else null
    } else emptyList()
    val entries = if (packages) {
        if (installedOnly) snapshot?.installed.orEmpty().keys.sorted().map { id ->
            KlyroInstallableCatalog.knownPackage(id) ?: KlyroInstallableCatalog.pkg(id)
        } else {
            // Search names and use cases from the bundled shelf, even when APT
            // doesn't speak the user's language. Only an APT-verified candidate can install.
            ((indexResults ?: KlyroInstallableCatalog.featured) + curatedCliResults).distinctBy { it.id }
        }
    } else extensions
    val filtered = entries.map { entry ->
        KlyroCliTools[entry.id]?.takeIf { packages }?.let {
            entry.copy(description = context.getString(it.summary))
        } ?: entry
    }.filter { entry ->
        val localMatch = KlyroCliTools[entry.id]?.takeIf { packages }?.matches(activeQuery, entry.description)
            ?: (activeQuery.isEmpty() || "${entry.id} ${entry.name} ${entry.description}".contains(activeQuery, true))
        val searchMatch = packages && !installedOnly && indexResults != null
        val categoryMatch = packages || extensionFilter == null || ExtensionSection.forId(entry.id) == extensionFilter
        categoryMatch && (searchMatch || localMatch) && (!installedOnly || packages || entry.id in packs.installed ||
            (entry.id == "workspace-report" && reportEnabled))
    }
    val sections = if (packages) emptyMap() else filtered.groupBy { ExtensionSection.forId(it.id) }
    val (aiPackages, generalPackages) = if (packages) {
        filtered.partition { entry -> KlyroInstallableCatalog.aiCli.any { it.id == entry.id } }
    } else emptyList<KlyroInstallable>() to emptyList()

    val showCliSections = packages && !installedOnly && activeQuery.isEmpty()
    val cliSections = if (showCliSections) generalPackages.mapNotNull { entry ->
        KlyroCliTools[entry.id]?.let { it.section to entry }
    }.groupBy({ it.first }, { it.second }) else emptyMap()
    val ungroupedPackages = if (showCliSections) generalPackages.filter { KlyroCliTools[it.id] == null }
        else generalPackages

    val (providers, guides) = if (packages && !installedOnly) {
        AiReference.entries.filter { it != AiReference.FIGCRAFT && it.label.contains(activeQuery, ignoreCase = true) }
            .partition { it.provider }
    } else emptyList<AiReference>() to emptyList()
    val showFigCraft = packages && !installedOnly &&
        activeQuery.split(Regex("\\s+")).all { term ->
            "FigCraft MCP ArtCraft Codex figcraft-cli".contains(term, ignoreCase = true)
        }

    fun showEntry(entry: KlyroInstallable) {
        candidateReady = false
        candidate = null
        selected = entry
    }

    // Capture the list structure in composition. Reading live delegated state while the
    // lazy provider measures could pair an old item count with the new interval table.
    val progressRow = packageWork?.takeIf { progressMinimized }
    val showInlineBusy = busy && packageWork == null
    val currentNotice = notice
    val visibleInstalled = packages && installedOnly && !runtimeChanging
    val companionRows = if (visibleInstalled) companions else emptyList()
    val showCompanionLoading = visibleInstalled && readingCompanions && companionRows.isEmpty()
    val hasMatchingCompanions = companionRows.any { inventory ->
        inventory.packages?.any { it.name.contains(activeQuery, ignoreCase = true) } == true
    }
    val showEmptyState = filtered.isEmpty() && providers.isEmpty() && guides.isEmpty() &&
        !showFigCraft && !busy && !hasMatchingCompanions
    val showFeatured = ungroupedPackages.isNotEmpty() && !installedOnly && activeQuery.isEmpty()
    val expandedSection = expandedCliSection
    val catalogList = rememberLazyListState()
    LaunchedEffect(progressRow != null) {
        if (progressRow != null) catalogList.scrollToItem(0)
    }
    LazyColumn(
        state = catalogList,
        modifier = Modifier.fillMaxSize().testTag("klyro_plugin_catalog")
            .padding(horizontal = KlyroUiMetrics.sheetGutter),
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
    ) {
        item("catalog-header") {
            TextButton(onClick = onBack, enabled = !busy,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                Text(stringResource(R.string.plugin_catalog_back), color = colors.foreground)
            }
        }
        item("catalog-hero") {
            Surface(
                color = colors.tile,
                shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
            ) {
                Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Text(
                        stringResource(R.string.plugins_title).uppercase(),
                        color = colors.accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    )
                    Text(stringResource(R.string.plugins_hero_title), color = colors.foreground,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.plugin_catalog_hero_hint), color = colors.muted,
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                        KlyroPluginStatChip(stringResource(R.string.plugins_stat_available, (indexResults ?: KlyroInstallableCatalog.featured).size))
                        val installedCount = trustedInstalled.size
                        if (installedCount > 0) KlyroPluginStatChip(stringResource(R.string.plugins_stat_installed, installedCount))
                    }
                }
            }
        }
        progressRow?.let { work ->
            item("catalog-package-progress") {
                KlyroWorkProgress(packagePhaseLabel(work.phase),
                    fraction = work.percent?.let { it / 100f },
                    detail = work.name)
                TextButton(onClick = { progressMinimized = false },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.work_package_details), color = colors.foreground)
                }
            }
        }
        item("catalog-tabs") {
            KlyroCatalogTabs(category, !busy) { next ->
                category = next
                query = ""
                notice = null
            }
        }
        if (gradle) {
            item("gradle-catalog") { KlyroGradleCatalog() }
            return@LazyColumn
        }
        item("legacy-catalog-search") {
            Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(64) },
                        modifier = Modifier.fillMaxWidth().testTag("plugin-catalog-search"),
                        enabled = !busy,
                        shape = KlyroUiMetrics.inputFieldShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.foreground, unfocusedTextColor = colors.foreground,
                            focusedBorderColor = colors.accent, unfocusedBorderColor = colors.muted,
                            focusedLabelColor = colors.accent, unfocusedLabelColor = colors.muted
                        ),
                        label = { Text(stringResource(if (packages) R.string.plugin_catalog_find_packages
                            else R.string.plugin_catalog_find_extensions)) },
                        leadingIcon = { Icon(painterResource(R.drawable.hugeicons_search_01), null, tint = colors.muted) },
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                        CatalogFilter(stringResource(R.string.plugin_catalog_explore), !installedOnly, !busy) {
                            installedOnly = false
                        }
                        CatalogFilter(
                            stringResource(R.string.plugin_catalog_installed), installedOnly, !busy,
                            Modifier.testTag("plugin-catalog-installed")
                        ) { installedOnly = true }
                        if (!packages) {
                            ExtensionSection.entries.forEach { section ->
                                CatalogFilter(stringResource(section.filterLabel), extensionFilter == section, !busy) {
                                    extensionFilter = if (extensionFilter == section) null else section
                                }
                            }
                        }
                    }
                }
            }
        }
        if (packages) item("package-index-status") {
            val message = when {
                runtimeChanging -> stringResource(R.string.plugin_index_runtime_setup)
                checkingSnapshot -> stringResource(R.string.plugin_index_checking)
                lookupFailed -> stringResource(R.string.plugin_index_local_read_failed)
                index == PackageIndexStatus.RUNTIME_UNAVAILABLE -> stringResource(R.string.plugin_index_runtime_unavailable)
                index == PackageIndexStatus.MISSING -> stringResource(R.string.plugin_index_missing)
                index == PackageIndexStatus.OFFLINE_NO_INDEX -> stringResource(R.string.plugin_index_offline_no_index)
                index == PackageIndexStatus.OFFLINE_INDEX -> stringResource(R.string.plugin_index_offline_local)
                index == PackageIndexStatus.STALE -> stringResource(R.string.plugin_index_stale)
                index == PackageIndexStatus.UNTRUSTED_OR_UNAVAILABLE -> stringResource(R.string.plugin_index_untrusted)
                installedOnly && snapshot?.versionsVerified == false -> stringResource(R.string.plugin_index_versions_unknown)
                else -> null
            }
            val searchStatus = when {
                installedOnly || !queryValid || runtimeChanging -> null
                checkingSnapshot && hasPreviousResults -> stringResource(R.string.plugin_search_updating)
                lookupFailed && hasPreviousResults -> stringResource(R.string.plugin_search_previous)
                !canSearchIndex && hasPreviousResults -> stringResource(R.string.plugin_search_index_unavailable)
                !canSearchIndex -> null
                searchFailed && hasPreviousResults -> stringResource(R.string.plugin_search_failed_previous)
                searchFailed -> stringResource(R.string.plugin_search_failed_local)
                searchingIndex && hasPreviousResults -> stringResource(R.string.plugin_search_updating)
                searchingIndex -> stringResource(R.string.plugin_search_in_progress)
                else -> null
            }
            val status = searchStatus ?: message
            status?.let {
                Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (canSearchIndex && searchFailed && !installedOnly) colors.warningInk else colors.muted,
                    style = MaterialTheme.typography.bodySmall)
            }
            if (!runtimeChanging && !checkingSnapshot) {
                if (lookupFailed) {
                    KlyroSecondaryButton(onClick = { revision++ }, enabled = !busy) {
                        Text(stringResource(R.string.plugin_index_retry_read))
                    }
                } else if (index != null && index != PackageIndexStatus.RUNTIME_UNAVAILABLE &&
                    index != PackageIndexStatus.OFFLINE_INDEX && index != PackageIndexStatus.OFFLINE_NO_INDEX) {
                    val refreshNotice = stringResource(R.string.plugin_index_refreshed)
                    KlyroSecondaryButton(onClick = { perform(packageWrite = true) { runtime.refresh(); refreshNotice } },
                        enabled = !busy) {
                        Text(stringResource(R.string.plugin_refresh_index))
                    }
                }
            }
            if (installedOnly && snapshot?.installed?.isNotEmpty() == true) {
                val canUpgrade = !busy && !runtimeChanging && !checkingSnapshot && !lookupFailed &&
                    snapshot?.versionsVerified == true && when (index) {
                        PackageIndexStatus.MISSING, PackageIndexStatus.STALE, PackageIndexStatus.CURRENT -> true
                        else -> false
                    }
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                    CatalogButton(
                        stringResource(R.string.plugin_package_update_all),
                        enabled = canUpgrade,
                        modifier = Modifier.testTag("plugin-update-all-installed")
                    ) {
                        confirmUpdateAll = true
                    }
                    Text(stringResource(R.string.plugin_package_update_scope),
                        color = colors.muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (packageSearch.showsRetry(request) && !installedOnly && canSearchIndex && !runtimeChanging) {
                TextButton(onClick = { searchAttempt++ }, enabled = searchFailed && !busy,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.plugin_search_retry), color = colors.accent)
                }
            }
            if (!installedOnly && activeQuery.isNotEmpty() && !queryValid && curatedCliResults.isEmpty()) {
                Text(stringResource(R.string.plugin_search_query_help), color = colors.muted)
            }
            Box(Modifier.fillMaxWidth().height(KlyroUiMetrics.spaceXs)) {
                if (searchingIndex || (checkingSnapshot && !runtimeChanging && !busy)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent)
                }
            }
        }
        item("catalog-operation-status") {
            if (showInlineBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent)
            currentNotice?.let { value ->
                Text(value, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.foreground)
            }
        }
        if (visibleInstalled) {
            if (showCompanionLoading) item("companion-reading") {
                Text(stringResource(R.string.plugin_package_companion_loading), color = colors.muted,
                    style = MaterialTheme.typography.bodySmall)
            }
            companionRows.forEach { inventory ->
                val packagesForManager = inventory.packages?.filter { it.name.contains(activeQuery, ignoreCase = true) }
                if (activeQuery.isEmpty() || !packagesForManager.isNullOrEmpty()) {
                    val manager = inventory.manager
                    item("companion-heading-$manager") {
                        Text(stringResource(if (manager == CompanionManager.NPM) R.string.plugin_package_npm_global
                            else R.string.plugin_package_pip_default), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall, color = colors.foreground)
                    }
                    if (packagesForManager.isNullOrEmpty()) item("companion-empty-$manager") {
                        val label = if (packagesForManager == null) R.string.plugin_package_companion_unavailable
                            else R.string.plugin_package_companion_empty
                        Text(stringResource(label), color = colors.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    items(packagesForManager.orEmpty(), key = { "companion-$manager-${it.name}" }) { entry ->
                        Row(Modifier.fillMaxWidth().padding(vertical = KlyroUiMetrics.spaceXs),
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                            Text(entry.name, Modifier.weight(1f), color = colors.foreground,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(entry.version, color = colors.muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (filtered.isNotEmpty()) item("apt-installed-heading") {
                Text(stringResource(R.string.plugin_package_apt_installed), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall, color = colors.foreground)
            }
        }
        if (showEmptyState) item("catalog-empty") {
            val text = when {
                !packages && installedOnly && (extensionFilter != null || activeQuery.isNotEmpty()) ->
                    stringResource(R.string.plugin_extensions_no_matching_installed)
                !packages && installedOnly -> stringResource(R.string.plugin_catalog_no_installed_extensions)
                !packages -> stringResource(R.string.plugin_catalog_no_extensions)
                installedOnly && !checkingSnapshot && !lookupFailed && snapshot?.versionsVerified == true ->
                    stringResource(R.string.plugin_search_installed_empty)
                installedOnly -> null
                canSearchIndex && packageSearch.fresh(request) -> stringResource(R.string.plugin_search_packages_empty)
                else -> null
            }
            text?.let {
                Text(it, color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                val hasFilters = activeQuery.isNotEmpty() || (!packages && extensionFilter != null)
                if (hasFilters || installedOnly) {
                    TextButton(
                        onClick = {
                            focus.clearFocus()
                            if (hasFilters) {
                                query = ""
                                if (!packages) extensionFilter = null
                            } else {
                                installedOnly = false
                            }
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Text(stringResource(if (hasFilters) R.string.plugin_catalog_reset_filters
                            else R.string.plugin_catalog_show_available), color = colors.foreground)
                    }
                }
            }
        }
        if (packages) {
            if (cliSections.isNotEmpty()) item("cli-tools-heading") {
                Text(stringResource(R.string.plugin_cli_tools),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall, color = colors.foreground)
                Text(stringResource(R.string.plugin_cli_shelf_hint),
                    style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            KlyroCliSection.entries.forEach { section ->
                val tools = cliSections[section].orEmpty()
                if (tools.isNotEmpty()) {
                    val expanded = expandedSection == section.name
                    item("cli-section-${section.name}") {
                        KlyroSettingsControl(
                            title = stringResource(section.title),
                            modifier = Modifier.testTag("cli-section-${section.name}"),
                            icon = R.drawable.hugeicons_terminal,
                            expanded = expanded
                        ) { expandedCliSection = if (expanded) null else section.name }
                    }
                    if (expanded) items(tools, key = { "cli-tool-${it.id}" }) { entry ->
                        val status = trustedInstalled[entry.id]?.let { stringResource(R.string.plugins_status_installed_version, it) }
                        CatalogRow(entry, status, !busy) { showEntry(entry) }
                    }
                }
            }
            if (aiPackages.isNotEmpty() || guides.isNotEmpty()) {
                item("ai-cli-heading") {
                    Text(stringResource(R.string.plugin_packages_ai_cli),
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground)
                }
                items(aiPackages, key = { "${it.kind}:${it.id}" }) { entry ->
                    val status = trustedInstalled[entry.id]?.let { stringResource(R.string.plugins_status_installed_version, it) }
                    val display = entry.copy(description = when (entry.id) {
                        "codex" -> stringResource(R.string.plugin_package_codex_description)
                        "aichat" -> stringResource(R.string.plugin_package_aichat_description)
                        "llama-cpp" -> stringResource(R.string.plugin_package_llama_description)
                        "ollama" -> stringResource(R.string.plugin_package_ollama_description)
                        else -> entry.description
                    })
                    CatalogRow(display, status, !busy) { showEntry(display) }
                }
                items(guides, key = { "ai-guide-${it.name}" }) { guide ->
                    CatalogRow(guide.label, stringResource(guide.description), R.drawable.hugeicons_terminal,
                        null, !busy) { selectedReference = guide }
                }
            }
            if (showFigCraft) {
                item("mcp-heading") {
                    Text(stringResource(R.string.plugin_mcp_heading),
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground)
                }
                item("figcraft-mcp") {
                    val reference = AiReference.FIGCRAFT
                    CatalogRow(reference.label, stringResource(reference.description),
                        R.drawable.hugeicons_terminal, null, !busy) { selectedReference = reference }
                }
            }
            if (providers.isNotEmpty()) {
                item("ai-providers-heading") {
                    Text(stringResource(R.string.plugin_ai_providers),
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground)
                }
                items(providers, key = { "ai-provider-${it.name}" }) { provider ->
                    CatalogRow(provider.label, stringResource(provider.description),
                        R.drawable.hugeicons_terminal, null, !busy) { selectedReference = provider }
                }
            }
            if (showFeatured) item("featured-packages") {
                Text(stringResource(R.string.plugins_featured), style = MaterialTheme.typography.titleSmall, color = colors.foreground,
                    modifier = Modifier.semantics { heading() })
            }
            items(ungroupedPackages, key = { "${it.kind}:${it.id}" }) { entry ->
                val status = trustedInstalled[entry.id]?.let { stringResource(R.string.plugins_status_installed_version, it) }
                CatalogRow(entry, status, !busy) { showEntry(entry) }
            }
        } else {
            ExtensionSection.entries.forEach { section ->
                val group = sections[section].orEmpty()
                if (group.isNotEmpty()) item("section-${section.name}") {
                    Text(
                        stringResource(section.title),
                        Modifier.padding(top = KlyroUiMetrics.spaceSm).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground
                    )
                }
                if (section == ExtensionSection.THEMES) {
                    val themeRows = group.chunked(2)
                    items(themeRows.size, key = { "theme-row-${themeRows[it].first().id}" }) { rowIndex ->
                        val row = themeRows[rowIndex]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                        ) {
                            row.forEach { theme ->
                                KlyroTerminalThemeCard(
                                    theme.id, theme.name, themeInstallStatus(theme.id, packs),
                                    modifier = Modifier.weight(1f).testTag("terminal-theme-extension-${theme.id}"),
                                    enabled = !busy
                                ) { showEntry(theme) }
                            }
                            if (row.size == 1) {
                                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(group, key = { "${it.kind}:${it.id}" }) { entry ->
                        val status = when {
                            entry.id == "workspace-report" -> if (reportEnabled) stringResource(R.string.plugins_status_enabled) else null
                            entry.id == packs.keys -> stringResource(R.string.plugins_status_applied)
                            entry.id in packs.installed -> stringResource(R.string.plugins_status_installed)
                            else -> null
                        }
                        CatalogRow(entry, status, !busy) { showEntry(entry) }
                    }
                }
            }
        }
    }

    if (confirmUpdateAll) {
        val installedCount = snapshot?.installed?.size ?: 0
        val indexLabel = when (index) {
            PackageIndexStatus.CURRENT -> stringResource(R.string.plugin_index_current)
            PackageIndexStatus.STALE -> stringResource(R.string.plugin_index_stale)
            PackageIndexStatus.MISSING -> stringResource(R.string.plugin_index_missing)
            else -> stringResource(R.string.plugin_index_untrusted)
        }
        KlyroDialog(
            onDismissRequest = { if (!busy) confirmUpdateAll = false },
            containerColor = colors.sheet,
            titleContentColor = colors.foreground,
            title = { Text(stringResource(R.string.plugin_update_all_confirm_title), modifier = Modifier.semantics { heading() }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Text(stringResource(R.string.plugin_update_all_confirm_body, installedCount), color = colors.foreground)
                    Text(stringResource(R.string.plugin_update_all_confirm_index, indexLabel), color = colors.muted, style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.plugin_package_update_scope), color = colors.muted, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { confirmUpdateAll = false }, enabled = !busy,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_cancel)) }
            },
            confirmButton = {
                ModalCatalogButton(stringResource(R.string.plugin_update_all_confirm_action)) {
                    confirmUpdateAll = false
                    perform(packageWrite = true, updatingInstalled = true) {
                        val count = updateInstalledPackages(runtime)
                        if (count == 0) context.getString(R.string.plugin_package_update_none)
                        else context.resources.getQuantityString(R.plurals.plugin_package_updated_count, count, count)
                    }
                }
            }
        )
    }

    packageWork?.takeUnless { progressMinimized }?.let { work ->
        val title = if (work.upgrading) stringResource(R.string.plugin_package_update_all)
            else work.name?.let { stringResource(R.string.work_package_title, it) }
                ?: stringResource(R.string.plugin_refresh_index)
        val phase = packagePhaseLabel(work.phase)
        KlyroDialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text(title, modifier = Modifier.semantics { heading() }) },
            titleContentColor = colors.foreground,
            containerColor = colors.sheet,
            text = { KlyroWorkProgress(phase, fraction = work.percent?.let { it / 100f },
                detail = work.percent?.let { stringResource(R.string.work_package_percent, it) }) },
            confirmButton = {
                KlyroModalQuietButton(onClick = { progressMinimized = true },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.work_package_minimize))
                }
            }
        )
    }

    packageInstalled?.takeUnless { busy }?.let { receipt ->
        KlyroPackageInstalledDialog(receipt, onClose = { KlyroPackageProgress.dismissInstall(receipt) })
    }
    packageFailure?.let { failure ->
        val retryEntry = failedPackage
        val canRefresh = failure.canRefreshIndex && retryEntry != null
        val closeError = { packageFailure = null; failedPackage = null }
        val refreshNotice = stringResource(R.string.plugin_index_refreshed)
        val reason = when (failure.reason) {
            KlyroPackageFailure.Reason.STORAGE -> R.string.plugin_failure_storage
            KlyroPackageFailure.Reason.LOCKED -> R.string.plugin_failure_locked
            KlyroPackageFailure.Reason.INTERRUPTED -> R.string.plugin_failure_interrupted
            KlyroPackageFailure.Reason.TRUST -> R.string.plugin_failure_trust
            KlyroPackageFailure.Reason.INDEX -> R.string.plugin_failure_index
            KlyroPackageFailure.Reason.NETWORK -> R.string.plugin_failure_network
            KlyroPackageFailure.Reason.DEPENDENCIES -> R.string.plugin_failure_dependencies
            KlyroPackageFailure.Reason.CONFIGURATION -> R.string.plugin_failure_configuration
            KlyroPackageFailure.Reason.TIMEOUT -> R.string.plugin_failure_timeout
            KlyroPackageFailure.Reason.UNKNOWN -> R.string.plugin_failure_unknown
        }
        KlyroDialog(
            onDismissRequest = closeError,
            containerColor = colors.sheet,
            titleContentColor = colors.foreground,
            title = { Text(stringResource(when (failure.operation) {
                KlyroPackageIndexPolicy.Operation.INSTALL -> R.string.plugin_failure_install
                KlyroPackageIndexPolicy.Operation.REFRESH -> R.string.plugin_failure_refresh
                KlyroPackageIndexPolicy.Operation.UPGRADE -> R.string.plugin_failure_upgrade
                else -> R.string.plugin_failure_check
            }), modifier = Modifier.semantics { heading() }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Text(stringResource(reason), style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                    failure.exitCode?.let {
                        Text(stringResource(R.string.plugin_failure_exit, it),
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = closeError, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.terminal_theme_close))
                }
            },
            confirmButton = {
                if (canRefresh) ModalCatalogButton(stringResource(R.string.plugin_refresh_index)) {
                    perform(packageWrite = true, reopenAfterRefresh = retryEntry) {
                        runtime.refresh()
                        refreshNotice
                    }
                }
            }
        )
    }

    selectedReference?.let { reference ->
        val close = { selectedReference = null }
        val linkError = stringResource(R.string.plugin_ai_documentation_error)
        var guideFeedback by remember(reference) { mutableStateOf<String?>(null) }
        val openDocs = {
            if (runCatching { uriHandler.openUri(reference.url) }.isFailure) guideFeedback = linkError
        }
        KlyroSheet(onDismissRequest = close) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = KlyroUiMetrics.spaceMd),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                KlyroSheetTitle(reference.label)
                val detail = when {
                    reference == AiReference.FIGCRAFT -> R.string.plugin_mcp_figcraft_setup
                    reference.provider -> R.string.plugin_ai_provider_setup
                    else -> reference.description
                }
                Text(stringResource(detail), color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                if (reference == AiReference.FIGCRAFT) {
                    Text(FIGCRAFT_MCP_CODEX, color = colors.foreground, fontFamily = FontFamily.Monospace)
                    val copied = stringResource(R.string.plugin_mcp_command_copied)
                    val copyError = stringResource(R.string.plugin_mcp_command_copy_error)
                    ModalCatalogButton(stringResource(R.string.plugin_package_command_copy)) {
                        val success = runCatching {
                            checkNotNull(context.getSystemService(ClipboardManager::class.java))
                                .setPrimaryClip(ClipData.newPlainText(reference.label, FIGCRAFT_MCP_CODEX))
                        }.isSuccess
                        guideFeedback = if (success) copied else copyError
                    }
                }
                KlyroExternalLink(stringResource(R.string.plugin_ai_documentation), onClick = openDocs)
                guideFeedback?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.foreground)
                }
                if (reference.provider) ModalCatalogButton(stringResource(R.string.plugin_ai_view_aichat)) {
                    close()
                    showEntry(KlyroInstallableCatalog.aiCli.first { it.id == "aichat" }.copy(
                        description = context.getString(R.string.plugin_package_aichat_description)))
                }
                KlyroModalQuietButton(
                    onClick = close, modifier = Modifier.align(Alignment.End)
                ) { Text(stringResource(R.string.terminal_theme_close)) }
            }
        }
    }

    selected?.takeIf { packageWork == null }?.let { entry ->
        val packKind = KlyroTerminalPacks.kind(entry.id)
        val active = entry.id == packs.theme || entry.id == packs.keys
        val installed = if (packages) trustedInstalled[entry.id] else null
        val readyCandidate = candidate?.takeIf { it.id == entry.id && canSearchIndex }
        val packageCanInstall = entry.kind == InstallableKind.PACKAGE && readyCandidate != null &&
            installed == null && snapshot?.versionsVerified == true && index != PackageIndexStatus.OFFLINE_INDEX &&
            !runtimeChanging && !busy
        KlyroDialog(
            onDismissRequest = { selected = null },
            containerColor = colors.sheet,
            titleContentColor = colors.foreground,
            textContentColor = colors.foreground,
            title = { Text(entry.name, modifier = Modifier.semantics { heading() }) },
            text = {
                Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    if (packKind != TerminalPackKind.THEME && entry.description.isNotBlank()) {
                        Text(entry.description, color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    when {
                        entry.kind == InstallableKind.PACKAGE -> {
                            Text(stringResource(R.string.plugin_package_verification),
                                modifier = Modifier.semantics { heading() },
                                color = colors.foreground, style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.plugin_package_private_scope),
                                color = colors.muted, style = MaterialTheme.typography.bodySmall)
                            val packageDetails = readyCandidate?.let { "Available v${it.version} · ${it.source}" }
                                ?: if (checkingSnapshot || (canSearchIndex && !candidateReady)) stringResource(R.string.plugin_package_checking_version)
                                else stringResource(R.string.plugin_package_not_verified)
                            Text(packageDetails,
                                color = if (readyCandidate == null && candidateReady) colors.warningInk else colors.foreground,
                                style = MaterialTheme.typography.bodyMedium)
                            installed?.let { Text(stringResource(R.string.plugins_installed_version, it), color = colors.foreground) }
                            when (entry.id) {
                                "llama-cpp" -> Text(stringResource(R.string.plugin_package_local_model, "llama-cli"), color = colors.muted)
                                "ollama" -> Text(stringResource(R.string.plugin_package_local_model, "ollama"), color = colors.muted)
                                "codex", "aichat" -> Text(stringResource(R.string.plugin_packages_ai_cli_provider, entry.id), color = colors.muted)
                            }
                            if (entry.id == "openjdk-17") Text(
                                stringResource(R.string.plugin_package_jdk_headless),
                                color = colors.muted, style = MaterialTheme.typography.bodySmall)
                            if (packageCanInstall) Text(stringResource(R.string.plugins_pkg_warning),
                                color = colors.muted, style = MaterialTheme.typography.bodySmall)
                        }
                        packKind == TerminalPackKind.THEME -> {
                            KlyroTerminalThemeDetails(entry.id, entry.description, entry.id in packs.installed, active)
                        }
                        packKind == TerminalPackKind.KEYS -> {
                            Text(stringResource(R.string.plugins_bundled_offline), color = colors.muted)
                            KlyroTerminalPacks.keyRows(entry.id).forEach { row ->
                                Text(row.joinToString("   ") { it.text }, color = colors.foreground, fontFamily = FontFamily.Monospace)
                            }
                            Text(if (active) stringResource(R.string.plugins_keys_applied_hint)
                                else stringResource(R.string.plugins_keys_preview_hint), color = colors.muted)
                        }
                        else -> {
                            Text(stringResource(R.string.plugins_builtin_report_desc), color = colors.muted)
                            if (entry.id == "workspace-report" && reportEnabled) {
                                KlyroModalQuietButton(onClick = {
                                    perform { runtime.setExtensionEnabled(false); "Workspace report disabled." }
                                }) { Text(stringResource(R.string.plugins_disable_report)) }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { selected = null },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.terminal_theme_close))
                }
            },
            confirmButton = {
                when {
                    packageCanInstall && readyCandidate != null -> ModalCatalogButton(stringResource(R.string.action_install)) {
                        perform(packageWrite = true, installing = entry) { runtime.installPackage(readyCandidate) }
                    }
                    packKind == TerminalPackKind.THEME && entry.id !in packs.installed -> {
                        val installedNotice = stringResource(R.string.terminal_theme_install_notice, entry.name)
                        ModalCatalogButton(stringResource(R.string.terminal_theme_install)) {
                            perform { packPreferences.update { it.install(entry.id) }; installedNotice }
                        }
                    }
                    packKind == TerminalPackKind.THEME && active -> ModalCatalogButton(stringResource(R.string.plugins_restore_previous)) {
                        perform { packPreferences.update { it.restore(packKind) }; context.getString(R.string.plugins_restore_done) }
                    }
                    packKind == TerminalPackKind.THEME && entry.id in packs.installed -> ModalCatalogButton(stringResource(R.string.plugins_apply)) {
                        perform { packPreferences.update { it.apply(entry.id) }; context.getString(R.string.plugins_applied_name, entry.name) }
                    }
                    active && packKind == TerminalPackKind.KEYS -> ModalCatalogButton("Restore previous") {
                        perform { packPreferences.update { it.restore(packKind) }; "Previous terminal selection restored." }
                    }
                    packKind == TerminalPackKind.KEYS && entry.id in packs.installed -> ModalCatalogButton("Apply") {
                        perform { packPreferences.update { it.apply(entry.id) }; "${entry.name} applied to the terminal." }
                    }
                    packKind == TerminalPackKind.KEYS -> ModalCatalogButton("Install") {
                        perform { packPreferences.update { it.install(entry.id) }; "${entry.name} installed. Apply it when ready." }
                    }
                    entry.id == "workspace-report" && reportEnabled -> ModalCatalogButton("Open report") {
                        selected = null
                        showReport = true
                    }
                    entry.id == "workspace-report" -> ModalCatalogButton("Enable") {
                        perform { runtime.setExtensionEnabled(true); "Workspace report enabled." }
                    }
                    else -> Unit
                }
            }
        )
    }

    if (showReport && reportEnabled) KlyroSheet(onDismissRequest = { showReport = false }) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.spaceMd),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            KlyroSheetTitle("Workspace report")
            Text(report.name, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.plugins_sessions_workspace, report.total))
            Text(stringResource(R.string.plugins_running_shells, (report.total - report.finished).coerceAtLeast(0)))
            Text(stringResource(R.string.plugins_finished_sessions, report.finished))
            KlyroModalQuietButton(
                onClick = { showReport = false }, modifier = Modifier.align(Alignment.End)
            ) { Text(stringResource(R.string.action_done)) }
        }
    }
}

@Composable
internal fun CatalogFilter(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    FilterChip(
        selected = selected, enabled = enabled, onClick = onClick, label = { Text(label) },
        modifier = modifier,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.sheet, labelColor = colors.foreground,
            selectedContainerColor = colors.key, selectedLabelColor = colors.foreground
        )
    )
}


@Composable
private fun CatalogRow(entry: KlyroInstallable, status: String?, enabled: Boolean, onClick: () -> Unit) =
    CatalogRow(entry.name, entry.description,
        if (entry.kind == InstallableKind.PACKAGE) R.drawable.hugeicons_terminal else R.drawable.hugeicons_puzzle,
        status, enabled, onClick)

@Composable
private fun CatalogRow(name: String, description: String, icon: Int, status: String?, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    Surface(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner), color = colors.tile, contentColor = colors.foreground) {
        Row(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = colors.key, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
                Icon(painterResource(icon), null, tint = colors.accent,
                    modifier = Modifier.padding(10.dp).size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = colors.foreground,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                if (description.isNotBlank()) Text(description, color = colors.muted,
                    style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                status?.let {
                    Surface(color = colors.key, shape = RoundedCornerShape(999.dp)) {
                        Text(it, color = colors.accent, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            Icon(painterResource(R.drawable.hugeicons_chevron_right), null, tint = colors.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun packagePhaseLabel(phase: PackagePhase) = stringResource(when (phase) {
    PackagePhase.CHECKING -> R.string.work_package_check
    PackagePhase.DOWNLOADING -> R.string.work_package_download
    PackagePhase.INSTALLING -> R.string.work_package_install
    PackagePhase.VERIFYING -> R.string.work_package_verify
    PackagePhase.REFRESHING -> R.string.work_package_refresh
})

@Composable
private fun ModalCatalogButton(label: String, onClick: () -> Unit) {
    KlyroModalPrimaryButton(onClick = onClick) { Text(label) }
}

@Composable
private fun CatalogButton(
    label: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    KlyroPrimaryButton(onClick = onClick, enabled = enabled, modifier = modifier) { Text(label) }
}
