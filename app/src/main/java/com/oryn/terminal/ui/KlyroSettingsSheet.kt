package com.oryn.terminal.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroHealthReport
import com.oryn.terminal.updates.KlyroUpdateRepository
import com.oryn.terminal.updates.UpdateChannel
import com.oryn.terminal.updates.UpdateChannelPreferences
import com.oryn.terminal.updates.UpdateReleaseInfo
import com.oryn.terminal.updates.UpdateReleaseJournal
import com.oryn.terminal.updates.mergeReleaseHistory
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.selection.toggleable
import com.oryn.terminal.HomeIllustration
import com.oryn.terminal.HomeIllustrationSettings
import com.oryn.terminal.homeIllustrationPrefs
import com.oryn.terminal.rememberHomeIllustrationSettings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runInterruptible
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity

/**
 * A settings sheet deliberately isolated from TerminalView: it never restarts
 * the shell and all file actions remain delegated to Android's SAF handlers.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun KlyroSettingsSheet(
    initialSection: String,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    accentId: String,
    onAccentIdChange: (String) -> Unit,
    fontSizeSp: Float,
    fontFamilyId: String,
    onFontFamilyChange: (String) -> Unit,
    onFontChange: (Float) -> Unit,
    onResetFont: () -> Unit,
    onResetModifiers: () -> Unit,
    activeModifiers: Set<String>,
    onSetupStorage: () -> Boolean,
    onImportStorageFolder: () -> Boolean,
    onImportFile: () -> Boolean,
    onExportFile: () -> Boolean,
    diagnosticReport: String,
    onRecheckEnvironment: () -> Unit,
    healthPhase: KlyroHealthReport.Phase = KlyroHealthReport.Phase.UNCHECKED,
    lastEnvironmentCheck: KlyroHealthReport.Check? = null,
    onCopyDiagnostic: () -> Unit,
    onShareDiagnostic: () -> Unit,
    onDismiss: () -> Unit,
    fromHome: Boolean = false,
    initialUpdateHistory: Boolean = false,
    onSetupSharedStorage: (() -> Boolean)? = null
) {
    var section by rememberSaveable(initialSection) {
        mutableStateOf(initialSection.takeIf {
            it in setOf("home", "appearance", "keyboard", "files",
                "privacy", "diagnostics", "freeze", "about", "updates", "launcher-icons")
        } ?: "home")
    }
    DisposableEffect(Unit) {
        com.oryn.terminal.diagnostics.FreezeRecorder.settingsVisible.value = true
        onDispose { com.oryn.terminal.diagnostics.FreezeRecorder.settingsVisible.value = false }
    }
    val sectionContentState = rememberSaveableStateHolder()
    val requestedReports by com.oryn.terminal.diagnostics.FreezeRecorder.openReports.collectAsState()
    LaunchedEffect(requestedReports) {
        if (requestedReports) {
            section = "freeze"
            com.oryn.terminal.diagnostics.FreezeRecorder.openReports.value = false
        }
    }
    var showFontLicense by rememberSaveable { mutableStateOf(false) }
    var sourceCodeProLicense by rememberSaveable { mutableStateOf(false) }
    var showHugeiconsLicense by rememberSaveable { mutableStateOf(false) }
    var showIllustrationLicense by rememberSaveable { mutableStateOf(false) }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    var showMonochromeThemes by rememberSaveable { mutableStateOf(themeMode.startsWith("mono-")) }
    var cannotOpenPermissions by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val accentPalette = remember(context) { KlyroAccentPalettePreferences(context) }
    val accentRotation = remember(context) { KlyroAccentRotationPreferences(context) }
    fun selectManualAccent(id: String) {
        // The picker can first persist the chosen swatch before invoking this
        // callback. Compare with the appearance the user actually saw.
        if (KlyroColors.normalizedAccent(id) != KlyroColors.normalizedAccent(accentId)) {
            accentRotation.setCadence(AccentRotationCadence.OFF)
        }
        accentPalette.update(accentPalette.state.use(id), activeId = id)
        onAccentIdChange(id)
    }
    var editingAccentPalette by rememberSaveable { mutableStateOf(false) }
    var editingAccentId by rememberSaveable { mutableStateOf<String?>(null) }
    fun updateAccentPalette(next: KlyroAccentPalette, preferred: String = accentId) {
        val selected = next.resolvedAccent(preferred).takeIf { it != accentId }
        accentPalette.update(next, activeId = selected)
        selected?.let(onAccentIdChange)
    }
    val illustration by rememberHomeIllustrationSettings()
    val illustrationPrefs = remember(context) { homeIllustrationPrefs(context) }
    val updatePreferences = remember(context) { UpdateChannelPreferences(context) }
    var previewOptedIn by remember(updatePreferences) { mutableStateOf(updatePreferences.previewOptedIn) }
    var updateChannel by remember(updatePreferences) { mutableStateOf(updatePreferences.channel) }
    var automaticChecks by remember { mutableStateOf(updatePreferences.automaticChecks) }
    var automaticDownload by remember { mutableStateOf(updatePreferences.automaticDownload) }
    var updateRevision by remember { mutableStateOf(0) }
    var updateCheckJob by remember { mutableStateOf<Job?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateStalePreview by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<com.oryn.terminal.updates.UpdateLookup?>(null) }
    val updateJournal = remember(context) { UpdateReleaseJournal(context) }
    var showingUpdateHistory by rememberSaveable(initialUpdateHistory) { mutableStateOf(initialUpdateHistory) }
    var updateHistory by remember { mutableStateOf(emptyList<UpdateReleaseInfo>()) }
    var updateHistoryLoading by remember { mutableStateOf(false) }
    var updateHistoryFailed by remember { mutableStateOf(false) }
    var updateHistoryRetry by remember { mutableStateOf(0) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateVerifying by remember { mutableStateOf(false) }
    var updateInstalling by remember { mutableStateOf(false) }
    var updateLastChecked by remember { mutableStateOf<Long?>(null) }
    var updateInstallMessage by remember { mutableStateOf<String?>(null) }
    var awaitingInstallerReturn by rememberSaveable { mutableStateOf(false) }
    var installerWentExternal by rememberSaveable { mutableStateOf(false) }
    val updateForeground = rememberUpdateForeground()
    val installerUnconfirmed = stringResource(R.string.updates_installer_unconfirmed)
    LaunchedEffect(updateForeground, awaitingInstallerReturn) {
        if (!awaitingInstallerReturn) return@LaunchedEffect
        if (!updateForeground) installerWentExternal = true
        else if (installerWentExternal) {
            // The old application is still running. Android can cancel or decline
            // installation; a receipt on the new version is the only success signal.
            updateInstallMessage = installerUnconfirmed
            installerWentExternal = false
            awaitingInstallerReturn = false
        }
    }
    fun isUpdateBusy() = updateChecking || updateDownloading || updateInstalling
    var updateTransfer by remember { mutableStateOf(0L to -1L) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadedUpdate by remember { mutableStateOf<java.io.File?>(null) }
    var selectedBrand by remember { mutableStateOf(KlyroBrandChoice.DEFAULT) }
    var brandSwitchError by rememberSaveable { mutableStateOf(false) }
    var brandReady by remember { mutableStateOf(false) }
    var brandChecking by remember { mutableStateOf(true) }
    var brandRevision by remember { mutableStateOf(0) }
    var brandUpdating by remember { mutableStateOf(false) }
    var brandChanged by remember { mutableStateOf(false) }
    var ribbonWinkEvent by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val colors = LocalKlyroColors.current
    val motionEnabled = rememberHomeMotionEnabled()
    val diagnosticPreferences = remember(context) {
        context.getSharedPreferences(
            com.oryn.terminal.diagnostics.KlyroDiagnosticAutomationPolicy.PREFERENCES_FILE,
            Context.MODE_PRIVATE
        )
    }
    var automaticDiagnosticChecks by remember {
        mutableStateOf(diagnosticPreferences.getBoolean(
            com.oryn.terminal.diagnostics.KlyroDiagnosticAutomationPolicy.AUTOMATIC_CHECKS_KEY, true))
    }
    val installerPermission = stringResource(R.string.updates_installer_permission)
    val installerHandoff = stringResource(R.string.updates_installer_handoff)
    val installerError = stringResource(R.string.updates_error_install)
    val updateCheckError = stringResource(R.string.updates_error_check)
    val updateDownloadError = stringResource(R.string.updates_error_download)
    val updateCancelled = stringResource(R.string.updates_cancelled)
    LaunchedEffect(section, updateRevision, showingUpdateHistory, updateHistoryRetry, updateResult) {
        if (section != "updates" || !showingUpdateHistory) return@LaunchedEffect
        val channel = updateChannel
        val revision = updateRevision
        if (!updatePreferences.permits(channel)) return@LaunchedEffect
        val observed = withContext(Dispatchers.IO) { updateJournal.observed(channel) }
        if (revision != updateRevision || !updatePreferences.permits(channel)) return@LaunchedEffect
        updateHistory = observed
        updateHistoryFailed = false
        updateHistoryLoading = channel == UpdateChannel.STABLE
        if (updateHistoryLoading) {
            try {
                val published = withContext(Dispatchers.IO) { KlyroUpdateRepository(context).stableHistory() }
                if (revision == updateRevision) updateHistory = mergeReleaseHistory(observed, published)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (revision == updateRevision) updateHistoryFailed = true
            } finally {
                if (revision == updateRevision) updateHistoryLoading = false
            }
        }
    }
    var authorizedFolderCount by remember { mutableStateOf(-1) }
    var folderRevision by remember { mutableStateOf(0) }
    LaunchedEffect(context, section, folderRevision) {
        if (section == "files") {
            authorizedFolderCount = -1
            authorizedFolderCount = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = context.getSharedPreferences(
                        "klyro_storage", Context.MODE_PRIVATE
                    )
                    val savedTrees = stored.getStringSet("tree_uris", emptySet()).orEmpty() +
                        listOfNotNull(stored.getString("tree_uri", null))
                    context.contentResolver.persistedUriPermissions.count {
                        it.isReadPermission && it.uri.toString() in savedTrees
                    }
                }.getOrDefault(-2)
            }
        }
    }
    LaunchedEffect(context, section, brandRevision) {
        if (section != "appearance" && section != "launcher-icons") return@LaunchedEffect
        // Launcher alias verification calls PackageManager across Binder.
        // Never block the Settings opening frame on this query.
        brandChecking = true
        brandReady = false
        val actual = withContext(Dispatchers.IO) {
            KlyroBrandChoice.confirmedSelection(context)
        }
        if (actual != null) selectedBrand = actual
        brandReady = actual != null
        brandSwitchError = actual == null
        brandChecking = false
    }
    fun navigateBack() {
        when {
            editingAccentId != null -> editingAccentId = null
            showColorPicker -> showColorPicker = false
            showFontLicense -> showFontLicense = false
            showHugeiconsLicense -> showHugeiconsLicense = false
            showIllustrationLicense -> showIllustrationLicense = false
            cannotOpenPermissions -> cannotOpenPermissions = false
            section == "updates" && showingUpdateHistory -> showingUpdateHistory = false
            section != "home" -> section =
                KlyroSettingsBackPolicy.sectionForBack(section) ?: "home"
            else -> onDismiss()
        }
    }
    // System Back follows the same one-level-up path as the visible Back
    // control; only the Settings root dismisses the sheet. Keeping the two
    // routes different stranded users who expected Back to return to the
    // section list.
    val canDismissSheet = !showColorPicker && editingAccentId == null && !showFontLicense &&
        !showHugeiconsLicense && !showIllustrationLicense && !brandUpdating && !updateInstalling && !updateDownloading
    BackHandler(enabled = canDismissSheet) { navigateBack() }
    val version = com.oryn.terminal.BuildConfig.VERSION_NAME
    val installedUpdateVersion = remember {
        com.oryn.terminal.updates.KlyroVersion(
            com.oryn.terminal.BuildConfig.VERSION_CODE.toLong(), version)
    }
    fun changeUpdateChannel(channel: UpdateChannel) {
        updateRevision++
        updateCheckJob?.cancel()
        updateCheckJob = null
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateChecking = false
        updateDownloading = false
        updateVerifying = false
        updateTransfer = 0L to -1L
        downloadedUpdate?.delete()
        downloadedUpdate = null
        updateResult = null
        updateLastChecked = null
        updateError = null
        updateStalePreview = false
        updateInstallMessage = null
        updateHistory = emptyList()
        updateHistoryFailed = false
        updateHistoryLoading = false
        updateChannel = channel
    }
    fun checkForUpdates() {
        if (isUpdateBusy()) return
        val requestedChannel = updateChannel
        if (!updatePreferences.permits(requestedChannel)) return
        val requestedRevision = updateRevision
        val downloadedCandidate = (updateResult as? com.oryn.terminal.updates.UpdateLookup.Available)?.candidate
        updateChecking = true
        updateError = null
        updateStalePreview = false
        updateInstallMessage = null
        updateCheckJob = scope.launch {
            try {
                val latest = runInterruptible(Dispatchers.IO) {
                    KlyroUpdateRepository(context).check(requestedChannel, installedUpdateVersion)
                }
                if (requestedRevision != updateRevision || !updatePreferences.permits(requestedChannel)) return@launch
                latest.published()?.let { candidate ->
                    withContext(Dispatchers.IO) {
                        if (updatePreferences.permits(candidate.channel)) updateJournal.record(candidate.releaseInfo())
                    }
                }
                if (requestedRevision != updateRevision || !updatePreferences.permits(requestedChannel)) return@launch
                if (downloadedUpdate != null && !com.oryn.terminal.updates.keepDownloadedUpdate(
                        downloadedCandidate, latest)) {
                    downloadedUpdate?.delete()
                    downloadedUpdate = null
                }
                updateStalePreview = false
                updateResult = latest
                if (latest.published()?.partialCheck != true) updateLastChecked = System.currentTimeMillis()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (requestedRevision == updateRevision) {
                    updateStalePreview = true
                    updateError = (failure as? com.oryn.terminal.updates.UpdateException)?.message ?: updateCheckError
                }
            } finally {
                if (requestedRevision == updateRevision) {
                    updateChecking = false
                    updateCheckJob = null
                }
            }
        }
    }
    LaunchedEffect(section, automaticDiagnosticChecks) {
        if (section == "diagnostics" && automaticDiagnosticChecks) {
            if (healthPhase.canRecheck()) onRecheckEnvironment()
            while (isActive) {
                delay(com.oryn.terminal.diagnostics.KlyroDiagnosticAutomationPolicy.CHECK_INTERVAL_MILLIS)
                if (healthPhase.canRecheck()) onRecheckEnvironment()
            }
        }
    }

    LaunchedEffect(section) {
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.SETTINGS,
            listOf("home", "appearance", "keyboard", "files", "privacy", "diagnostics", "freeze", "about", "updates", "launcher-icons").indexOf(section).toLong())
    }
    LaunchedEffect(section, updateRevision, automaticChecks) {
        if (section == "updates" && automaticChecks) {
            checkForUpdates()
            while (isActive) {
                delay(com.oryn.terminal.updates.KlyroUpdatePolicy.AUTOMATIC_CHECK_INTERVAL_MILLIS)
                checkForUpdates()
            }
        }
    }

    KlyroModalTheme(colors) {
        KlyroSheet(onDismissRequest = onDismiss, dismissEnabled = canDismissSheet, showDragHandle = false) {
            BoxWithConstraints(Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth).fillMaxWidth()) {
                // Both sizes use the same modal, header and scroll state. No second sheet or swipe detent.
                val available = if (constraints.hasBoundedHeight) maxHeight
                    else LocalConfiguration.current.screenHeightDp.dp
                val expandedMax = (available - KlyroUiMetrics.minTouch).coerceAtLeast(0.dp)
                val compactMax = minOf(expandedMax * .78f, KlyroUiMetrics.sheetContentMax)
                val sizeKey = if (section == "updates" && showingUpdateHistory) "update-history" else section
                sectionContentState.SaveableStateProvider(sizeKey) {
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    val scroll = rememberScrollState()
                    val cap by animateDpAsState(
                        if (expanded) expandedMax else compactMax,
                        animationSpec = if (motionEnabled) tween(220) else snap(),
                        label = "settings-height"
                    )
                    Column {
                        val canResize = canDismissSheet && (expanded || cap > compactMax ||
                            (scroll.maxValue in 1 until Int.MAX_VALUE && expandedMax - compactMax >= 40.dp))
                        val resizeLabel = stringResource(if (expanded) R.string.settings_sheet_collapse
                            else R.string.settings_sheet_expand)
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                    .then(if (canResize) Modifier
                                        .testTag("klyro-settings-handle")
                                        .semantics { contentDescription = resizeLabel }
                                        .clickable(role = Role.Button) { expanded = !expanded }
                                    else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                BottomSheetDefaults.DragHandle(color = colors.muted)
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(max = cap)
                                .testTag("klyro-settings-content")
                                .imePadding()
                                .navigationBarsPadding()
                                .padding(horizontal = KlyroUiMetrics.sheetGutter)
                                .padding(bottom = KlyroUiMetrics.spaceXl),
                            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.bentoGridGap)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (section != "home") {
                                    IconButton(
                                        onClick = ::navigateBack, enabled = canDismissSheet,
                                        modifier = Modifier.size(KlyroUiMetrics.minTouch),
                                        colors = IconButtonDefaults.iconButtonColors(contentColor = colors.foreground)
                                    ) {
                                        Icon(painterResource(R.drawable.hugeicons_arrow_left_01),
                                            contentDescription = stringResource(when {
                                                section == "updates" && showingUpdateHistory -> R.string.updates_back
                                                section == "freeze" -> R.string.settings_back_to_diagnostics
                                                section == "launcher-icons" -> R.string.launcher_icon_back_to_appearance
                                                else -> R.string.settings_back_to_settings
                                            }),
                                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                    }
                                }
                                KlyroSheetTitle(settingsSectionTitle(section, showingUpdateHistory),
                                    modifier = Modifier.weight(1f).testTag("klyro-settings-heading"))
                                TextButton(onClick = onDismiss, enabled = canDismissSheet,
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = colors.foreground
                                    )) {
                                    Text(stringResource(R.string.settings_sheet_close))
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalScroll(scroll),
                                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.bentoGridGap)
                            ) {
                when (section) {
                    "home" -> {
                        Column {
                            KlyroSectionHeading(stringResource(R.string.settings_preferences_group))
                            SettingsRowLink(settingsSectionTitle("appearance", false),
                                stringResource(if (fromHome) R.string.appearance_home_entry else R.string.appearance_terminal_entry),
                                R.drawable.hugeicons_palette
                            ) { section = "appearance" }
                            SettingsListDivider()
                            SettingsRowLink(settingsSectionTitle("keyboard", false), stringResource(R.string.settings_route_keyboard_summary), R.drawable.hugeicons_keyboard) { section = "keyboard" }
                            SettingsListDivider()
                            SettingsRowLink(settingsSectionTitle("files", false), stringResource(R.string.settings_route_files_summary), R.drawable.hugeicons_folder_01) { section = "files" }
                            SettingsListDivider()
                            SettingsRowLink(settingsSectionTitle("privacy", false), stringResource(R.string.settings_route_privacy_summary), R.drawable.hugeicons_shield_01) { section = "privacy" }
                        }
                        Column {
                            KlyroSectionHeading(stringResource(R.string.settings_support_group))
                            SettingsRowLink(settingsSectionTitle("diagnostics", false), stringResource(R.string.settings_route_diagnostics_summary),
                                R.drawable.hugeicons_pulse_rectangle_01) { section = "diagnostics" }
                            SettingsListDivider()
                            SettingsRowLink(stringResource(R.string.updates_title), stringResource(R.string.settings_route_updates_summary, updateChannel.label),
                                R.drawable.hugeicons_download_01) { section = "updates" }
                            SettingsListDivider()
                            SettingsRowLink(settingsSectionTitle("about", false), stringResource(R.string.settings_route_about_summary),
                                R.drawable.hugeicons_information_square) { section = "about" }
                        }
                    }
                    "appearance" -> {
                        val appearanceInlineWidth = 240.dp
                        var advancedAppearance by rememberSaveable { mutableStateOf(false) }
                        Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)) {
                            KlyroSectionHeading(stringResource(R.string.appearance_application_section))
                            KlyroAppearanceGroup("App theme") {
                                KlyroSettingsChoiceGrid(columns = 3, minimumInlineWidth = appearanceInlineWidth) {
                                    listOf("system" to "System", "light" to "Light",
                                        "dark" to "Dark").forEach { (mode, label) ->
                                        KlyroThemePreviewCard(
                                            mode = mode, label = label, active = themeMode == mode,
                                            accentId = accentId,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onThemeModeChange(mode) }
                                        )
                                    }
                                }
                                val selectedMonochrome = when (themeMode) {
                                    "mono-contrast" -> "Contrast"
                                    "mono-black" -> "OLED"
                                    "mono-paper" -> "Paper"
                                    else -> null
                                }
                                val monochromeRotation by animateFloatAsState(
                                    if (showMonochromeThemes) 90f else 0f,
                                    if (motionEnabled) tween(180) else androidx.compose.animation.core.snap(),
                                    label = "monochrome-chevron"
                                )
                                Surface(
                                    modifier = Modifier.fillMaxWidth()
                                        .heightIn(min = KlyroUiMetrics.minTouch)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = if (showMonochromeThemes)
                                                "Hide monochrome themes" else "Show monochrome themes"
                                        ) { showMonochromeThemes = !showMonochromeThemes }
                                        .semantics {
                                            contentDescription = "Monochrome themes"
                                            stateDescription = (if (showMonochromeThemes) "Expanded" else "Collapsed") +
                                                (selectedMonochrome?.let { ", $it selected" } ?: "")
                                        },
                                    color = colors.sheet,
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(
                                            horizontal = KlyroUiMetrics.spaceMd
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            selectedMonochrome?.let { "Monochrome · $it" }
                                                ?: "Monochrome themes",
                                            modifier = Modifier.weight(1f),
                                            color = colors.foreground,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Icon(
                                            painterResource(R.drawable.hugeicons_chevron_right),
                                            contentDescription = null,
                                            tint = colors.muted,
                                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                                .rotate(monochromeRotation)
                                        )
                                    }
                                }
                                if (showMonochromeThemes) {
                                    KlyroSettingsChoiceGrid(columns = 3, minimumInlineWidth = appearanceInlineWidth) {
                                        listOf("mono-contrast" to "Contrast", "mono-black" to "OLED",
                                            "mono-paper" to "Paper").forEach { (mode, label) ->
                                            KlyroThemePreviewCard(
                                                mode = mode, label = label, active = themeMode == mode,
                                                accentId = accentId,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onThemeModeChange(mode) }
                                            )
                                        }
                                    }
                                }
                                if (!themeMode.startsWith("mono-")) {
                                    Column {
                                        val accents = accentPalette.state.visible
                                        val railState = rememberLazyListState()
                                        val editPhase = rememberAccentEditPhase(
                                            editingAccentPalette && editingAccentId == null && !showColorPicker
                                        )
                                        var previousSwatches by remember { mutableStateOf(accents.map { it.id }) }
                                        val currentSwatches = accents.map { it.id }
                                        LaunchedEffect(currentSwatches, showColorPicker) {
                                            val newSlot = currentSwatches.indexOfFirst { it !in previousSwatches }
                                            if (newSlot >= 0) railState.scrollToItem(newSlot)
                                            previousSwatches = currentSwatches
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(stringResource(R.string.appearance_accent_title),
                                                modifier = Modifier.weight(1f),
                                                color = colors.foreground, style = MaterialTheme.typography.labelLarge)
                                            TextButton(
                                                onClick = { editingAccentPalette = !editingAccentPalette },
                                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                            ) {
                                                Text(stringResource(if (editingAccentPalette) R.string.accent_done
                                                    else R.string.accent_edit_palette))
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            LazyRow(
                                                state = railState,
                                                modifier = (if (editingAccentPalette) Modifier else Modifier.selectableGroup())
                                                    .weight(1f).testTag("appearance-accent-rail"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                itemsIndexed(accents, key = { _, swatch -> swatch.id }) { index, swatch ->
                                                    val argb = AndroidColor.parseColor(swatch.hex)
                                                    val custom = swatch.id.startsWith("custom:")
                                                    val hexLabel = KlyroColorNames.hexLabel(argb)
                                                    val accessible = when {
                                                        editingAccentPalette -> stringResource(R.string.accent_edit_named, swatch.label)
                                                        !custom -> stringResource(R.string.appearance_named_accent, swatch.label)
                                                        swatch.label == hexLabel -> hexLabel
                                                        else -> "${swatch.label}, $hexLabel"
                                                    }
                                                    KlyroAccentSwatch(
                                                        accent = if (custom) androidx.compose.ui.graphics.lerp(
                                                            colors.tile, Color(argb or (0xFF shl 24)), (argb ushr 24) / 255f
                                                        ) else KlyroColors.create(true, swatch.id).accent,
                                                        active = accentId == swatch.id,
                                                        description = accessible,
                                                        editing = editingAccentPalette,
                                                        editPhase = editPhase,
                                                        alternateEditPhase = index % 2 == 1,
                                                        onClick = {
                                                            if (editingAccentPalette) editingAccentId = swatch.id
                                                            else selectManualAccent(swatch.id)
                                                        }
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { showColorPicker = true },
                                                modifier = Modifier.size(KlyroUiMetrics.minTouch),
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    contentColor = colors.foreground
                                                )
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.hugeicons_plus_sign),
                                                    contentDescription = stringResource(R.string.appearance_custom_accent),
                                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall).graphicsLayer {
                                                        val tilt = accentEditTilt(editPhase?.value, accents.size % 2 == 1)
                                                        rotationZ = tilt
                                                        translationY = .8.dp.toPx() * (tilt / 4.5f)
                                                    }
                                                )
                                            }
                                        }
                                        if (!editingAccentPalette) {
                                            KlyroAccentRotationSetting(accentRotation)
                                        }
                                        if (editingAccentPalette) {
                                            TextButton(
                                                onClick = {
                                                    updateAccentPalette(accentPalette.state.resetVisible(accentPalette.defaults))
                                                    editingAccentPalette = false
                                                    android.widget.Toast.makeText(
                                                        context, R.string.accent_restore_completed,
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                            ) { Text(stringResource(R.string.accent_restore)) }
                                        }
                                    }
                                }
                            }
                            if (!fromHome) {
                                KlyroSectionHeading(stringResource(R.string.appearance_terminal_section))
                                KlyroAppearanceGroup("Terminal text") {
                                    KlyroTerminalThemeSettings()
                                    SettingsListDivider()
                                    val displayedFontSize = KlyroTerminalFonts.normalizeSize(fontSizeSp)
                                    val fontSizeLabel = displayedFontSize.toInt().toString()
                                    val selectedFont = KlyroTerminalFonts.normalize(fontFamilyId)
                                    val previewFont = remember(context, selectedFont) {
                                        FontFamily(KlyroTerminalFonts.load(context, selectedFont))
                                    }
                                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics {
                                        contentDescription = "Terminal font"
                                    }) {
                                        KlyroTerminalFonts.options.forEachIndexed { index, option ->
                                            SegmentedButton(
                                                selected = selectedFont == option.id,
                                                onClick = { onFontFamilyChange(option.id) },
                                                shape = SegmentedButtonDefaults.itemShape(
                                                    index, KlyroTerminalFonts.options.size
                                                ),
                                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                                    .semantics { contentDescription = option.label },
                                                colors = klyroSegmentColors()
                                            ) {
                                                val label = when (option.id) {
                                                    "system" -> "System"
                                                    "jetbrains" -> "JetBrains"
                                                    else -> "Source Code"
                                                }
                                                Text(
                                                    label,
                                                    modifier = Modifier.clearAndSetSemantics { },
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        "0O 1l",
                                        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
                                        color = colors.foreground,
                                        fontFamily = previewFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 22.sp,
                                        letterSpacing = 0.sp,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Font size", color = colors.muted,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                fontSizeLabel,
                                                color = colors.foreground, fontWeight = FontWeight.Medium,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                                            )
                                            if (displayedFontSize != KlyroTerminalFonts.DEFAULT_SIZE) {
                                                TextButton(
                                                    onClick = onResetFont,
                                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                                        .semantics { contentDescription = "Reset font size" }
                                                ) { Text("Reset", style = MaterialTheme.typography.labelMedium) }
                                            }
                                        }
                                        KlyroThinSlider(
                                            value = displayedFontSize,
                                            onValueChange = { onFontChange(KlyroTerminalFonts.normalizeSize(it)) },
                                            valueRange = KlyroTerminalFonts.MIN_SIZE.toFloat()..KlyroTerminalFonts.MAX_SIZE.toFloat(),
                                            valueLabel = fontSizeLabel,
                                            steps = KlyroTerminalFonts.MAX_SIZE - KlyroTerminalFonts.MIN_SIZE - 1,
                                            modifier = Modifier.fillMaxWidth().semantics {
                                                contentDescription = "Terminal font size"
                                            }
                                        )

                                    }
                                }
                            } else {
                                KlyroSectionHeading(stringResource(R.string.appearance_home_section))
                                KlyroAppearanceGroup(stringResource(R.string.appearance_home_illustration_heading)) {
                                    KlyroAnimatedSwitchRow(
                                        stringResource(R.string.home_mascot),
                                        stringResource(R.string.appearance_home_mascot_help),
                                        checked = com.oryn.terminal.rememberHomeMascotEnabled(),
                                        motionEnabled = motionEnabled,
                                        onCheckedChange = { enabled ->
                                            illustrationPrefs.edit()
                                                .putBoolean(com.oryn.terminal.HOME_MASCOT_ENABLED, enabled).apply()
                                        }
                                    )
                                    Column(Modifier.selectableGroup(),
                                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                                        HomeIllustration.entries.forEach { option ->
                                            val active = illustration.kind == option
                                            Surface(
                                                modifier = Modifier.fillMaxWidth()
                                                    .heightIn(min = KlyroUiMetrics.minTouch)
                                                    .clickable(role = Role.RadioButton) {
                                                        illustrationPrefs.edit().putString("kind", option.name).apply()
                                                    }.semantics { selected = active },
                                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                                color = colors.key,
                                                border = if (active) BorderStroke(1.dp, colors.accent) else null
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(KlyroUiMetrics.spaceSm),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                                                ) {
                                                    Column(Modifier.weight(1f)) {
                                                        val label = when (option) {
                                                            HomeIllustration.TILT_MAZE -> stringResource(R.string.home_tilt_maze_title)
                                                            HomeIllustration.LINE_WAVE -> stringResource(R.string.home_line_wave_title)
                                                            else -> option.label
                                                        }
                                                        val description = when (option) {
                                                            HomeIllustration.TILT_MAZE -> stringResource(R.string.home_tilt_maze_description)
                                                            HomeIllustration.LINE_WAVE -> stringResource(R.string.home_line_wave_description)
                                                            else -> option.description
                                                        }
                                                        Text(label, color = colors.foreground,
                                                            style = MaterialTheme.typography.bodyMedium)
                                                        Text(description, color = colors.muted,
                                                            style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    if (active) Text("Selected", color = colors.accent,
                                                        style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                    if (illustration.kind != HomeIllustration.TILT_MAZE) {
                                        KlyroAnimatedSwitchRow("Advanced settings", "Customize animation behavior",
                                            checked = illustration.advanced, motionEnabled = motionEnabled,
                                            onCheckedChange = { enabled ->
                                                illustrationPrefs.edit().putBoolean("advanced", enabled).apply()
                                            })
                                        if (illustration.advanced) {
                                            val speedLabel = "${illustration.speed.toString().removeSuffix(".0")}×"
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Text("Animation speed", color = colors.muted, modifier = Modifier.weight(1f))
                                                Text(speedLabel, color = colors.foreground)
                                            }
                                            KlyroThinSlider(
                                                value = illustration.speed,
                                                onValueChange = { illustrationPrefs.edit().putFloat("speed",
                                                    HomeIllustrationSettings.normalizeSpeed(it)).apply() },
                                                valueRange = .5f..2f, steps = 5, valueLabel = speedLabel,
                                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Home animation speed" }
                                            )
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Slower", color = colors.muted, style = MaterialTheme.typography.labelSmall)
                                                Text("Faster", color = colors.muted, style = MaterialTheme.typography.labelSmall)
                                            }
                                            if (illustration.speed != 1f) {
                                                TextButton(onClick = {
                                                    illustrationPrefs.edit().putFloat("speed", 1f).apply()
                                                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                                    .semantics { contentDescription = "Reset home animation speed" }) {
                                                    Text("Reset")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            SettingsRowLink(
                                stringResource(R.string.launcher_icon_page),
                                if (brandReady) klyroLauncherIconLabel(selectedBrand)
                                else stringResource(R.string.launcher_icon_choose),
                                R.drawable.hugeicons_grid2x2
                            ) {
                                ribbonWinkEvent = 0
                                section = "launcher-icons"
                            }
                            if (!fromHome) {
                                KlyroAppearanceDisclosure(
                                    expanded = advancedAppearance,
                                    motionEnabled = motionEnabled,
                                    onClick = { advancedAppearance = !advancedAppearance }
                                )
                                if (advancedAppearance) {
                                    KlyroAppearanceGroup("Terminal controls") {
                                        val glassEnabled = rememberTerminalDockGlass()
                                        val dockPreferences = remember(context) { KlyroTerminalDockPreferences(context) }
                                        KlyroAnimatedSwitchRow("Compact key bar", "Make the touch keys narrower and flatter.",
                                            checked = rememberTerminalDockCompact(), motionEnabled = motionEnabled,
                                            onCheckedChange = dockPreferences::setCompactEnabled)
                                        KlyroAnimatedSwitchRow(stringResource(R.string.terminal_frosted_dock),
                                            stringResource(R.string.terminal_frosted_dock_description),
                                            checked = glassEnabled, motionEnabled = motionEnabled,
                                            onCheckedChange = dockPreferences::setGlassEnabled)
                                        TerminalFrameMotifPicker()
                                    }
                                }
                            }
                        }
                    }
                    "launcher-icons" -> {
                        KlyroLauncherIconGallery(
                            selectedBrand = selectedBrand,
                            brandReady = brandReady,
                            enabled = !brandUpdating && !brandChecking,
                            checking = brandChecking,
                            updating = brandUpdating,
                            failed = brandSwitchError,
                            changed = brandChanged,
                            ribbonWinkEvent = ribbonWinkEvent,
                            motionEnabled = motionEnabled,
                            onRetry = { brandRevision += 1 },
                            onChoose = choose@{ choice ->
                                if (brandUpdating || brandChecking || (brandReady && selectedBrand == choice)) return@choose
                                brandUpdating = true
                                brandSwitchError = false
                                brandChanged = false
                                scope.launch {
                                    try {
                                        val (ok, actual, changed) = withContext(Dispatchers.IO) {
                                            val alreadySelected = KlyroBrandChoice.isVerifiedSelection(context, choice)
                                            val succeeded = alreadySelected || runCatching {
                                                KlyroBrandChoice.select(context, choice)
                                            }.getOrDefault(false)
                                            Triple(succeeded, KlyroBrandChoice.confirmedSelection(context), !alreadySelected)
                                        }
                                        if (actual != null) selectedBrand = actual
                                        brandReady = actual != null
                                        brandSwitchError = !ok || actual != choice
                                        brandChanged = !brandSwitchError && changed
                                        if (brandChanged && motionEnabled && choice == KlyroBrandChoice.RIBBON) {
                                            ribbonWinkEvent += 1
                                        }
                                    } finally {
                                        brandUpdating = false
                                    }
                                }
                            }
                        )
                    }
                    "keyboard" -> {
                        KlyroSectionHeading(stringResource(R.string.settings_modifiers_heading))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                        ) {
                            listOf("Ctrl", "Alt", "Shift", "Fn").forEach { label ->
                                val active = label in activeModifiers
                                Surface(
                                    modifier = Modifier.weight(1f).heightIn(
                                        min = KlyroUiMetrics.minTouch
                                    ).semantics {
                                        contentDescription = "$label modifier"
                                        stateDescription = if (active) "Active" else "Inactive"
                                    },
                                    color = if (active) colors.accent.copy(alpha = .17f) else colors.key,
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                    border = if (active) BorderStroke(
                                        KlyroUiMetrics.selectedBorder, colors.accent
                                    ) else null
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label,
                                            color = if (active) colors.accent else colors.muted,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        KlyroSecondaryButton(
                            onClick = onResetModifiers,
                            enabled = activeModifiers.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().heightIn(
                                min = KlyroUiMetrics.minTouch
                            ),
                            accentAction = false
                        ) {
                            Text(if (activeModifiers.isEmpty()) "All modifiers released"
                                else "Release active modifiers")
                        }
                        Text("Hold a direction key for its extended action.",
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        KlyroSectionHeading(stringResource(R.string.settings_layout_heading),
                            stringResource(R.string.settings_layout_help))
                        val terminalPrefs = remember(context) {
                            context.getSharedPreferences(KlyroTerminalUiPreferences.FILE, Context.MODE_PRIVATE)
                        }
                        var adaptiveHeader by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, false)) }
                        var adaptiveToolbar by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, false)) }
                        var sessionDrawer by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, false)) }
                        fun setBoolean(key: String, enabled: Boolean, assign: (Boolean) -> Unit) {
                            assign(enabled); terminalPrefs.edit().putBoolean(key, enabled).apply()
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            adaptiveHeader, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, it) { value -> adaptiveHeader = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Adaptive header"); Text("Compact header when keyboard open or text is large", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = adaptiveHeader, onCheckedChange = null)
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            adaptiveToolbar, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, it) { value -> adaptiveToolbar = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Adaptive toolbar"); Text("Use one row when the keyboard is open or text is large", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = adaptiveToolbar, onCheckedChange = null)
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            sessionDrawer, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, it) { value -> sessionDrawer = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Session drawer"); Text("Optional session switcher", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = sessionDrawer, onCheckedChange = null)
                        }
                        KlyroPromptPreference(motionEnabled)
                    }
                    "files" -> {
                        val authorized = authorizedFolderCount > 0
                        KlyroSectionHeading(stringResource(R.string.settings_access_heading))
                        Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                            Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                KlyroFolderAccessSummary(authorizedFolderCount)
                                val chooseFolder: () -> Unit = { if (onSetupStorage()) onDismiss() }
                                when {
                                    authorized || authorizedFolderCount == -2 -> KlyroSettingsControl("Allow access to another folder",
                                        icon = R.drawable.hugeicons_folder_01,
                                        indicator = R.drawable.hugeicons_arrow_up_right_01,
                                        onClick = chooseFolder)
                                    else -> KlyroPrimaryButton(onClick = chooseFolder, modifier = Modifier.fillMaxWidth()) {
                                        Text("Allow folder access")
                                    }
                                }
                                if (authorizedFolderCount == -2) {
                                    TextButton(onClick = { folderRevision += 1 },
                                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                        Text("Retry folder check")
                                    }
                                }
                            }
                        }
                        Text(stringResource(R.string.shared_storage_scoped_hint),
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        if (onSetupSharedStorage != null) {
                            SettingsRowLink(stringResource(R.string.shared_storage_title),
                                stringResource(R.string.shared_storage_summary), R.drawable.hugeicons_folder_01) {
                                if (onSetupSharedStorage()) onDismiss()
                            }
                        }
                        KlyroSectionHeading(stringResource(R.string.settings_transfers_heading))
                        // The access section owns connecting the first folder.
                        // A failed check is not proof that existing access was revoked.
                        if (authorized || authorizedFolderCount == -2) {
                            SettingsRowLink("Copy from allowed folders",
                                "Copy up to 30 files into ~/storage-imports.",
                                R.drawable.hugeicons_folder_01) {
                                if (onImportStorageFolder()) onDismiss()
                            }
                        }
                        SettingsRowLink(stringResource(R.string.klyro_import_label),
                            stringResource(R.string.klyro_import_description),
                            R.drawable.hugeicons_download_01) {
                            if (onImportFile()) onDismiss()
                        }
                        SettingsRowLink("Export a private file",
                            "Choose a file in HOME and save it with Android's picker.",
                            R.drawable.hugeicons_upload_01) {
                            if (onExportFile()) onDismiss()
                        }
                        LocalKopaMigration.current?.let { KopaMigrationSetting(it) }
                    }
                    "privacy" -> {
                        KlyroSectionHeading(stringResource(R.string.settings_local_data_heading))
                        Text(stringResource(R.string.settings_privacy_storage),
                            style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                        Text(stringResource(R.string.settings_privacy_terminal),
                            style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        KlyroSectionHeading(stringResource(R.string.settings_privacy_network_heading))
                        Text(stringResource(R.string.settings_privacy_network),
                            style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                        KlyroSectionHeading(stringResource(R.string.settings_permissions_heading))
                        SettingsRowLink(stringResource(R.string.settings_privacy_files),
                            stringResource(R.string.settings_privacy_files_summary),
                            R.drawable.hugeicons_folder_01) { section = "files" }
                        SettingsRowLink(stringResource(R.string.settings_privacy_reports),
                            stringResource(R.string.settings_privacy_reports_summary),
                            R.drawable.hugeicons_pulse_rectangle_01) { section = "diagnostics" }
                        SettingsRowLink(stringResource(R.string.settings_privacy_android),
                            stringResource(R.string.settings_privacy_android_summary),
                            R.drawable.hugeicons_settings_01) {
                            cannotOpenPermissions = !runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                )
                            }.isSuccess
                        }
                        if (cannotOpenPermissions) {
                            KlyroInlineNotice(
                                stringResource(R.string.settings_privacy_android_unavailable),
                                isError = true
                            )
                            TextButton(onClick = { cannotOpenPermissions = false },
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                Text(stringResource(android.R.string.cancel))
                            }
                        }
                    }
                    "freeze" -> FreezeReportsPane(onStabilityTestStarted = onDismiss, showHeading = false)
                    "diagnostics" -> {
                        var showDiagnosticReport by rememberSaveable { mutableStateOf(false) }
                        KlyroSectionHeading(stringResource(R.string.settings_environment_heading))
                        KlyroEnvironmentVerdict(healthPhase, lastEnvironmentCheck)
                        val canRecheck = healthPhase.canRecheck()
                        KlyroSecondaryButton(onClick = onRecheckEnvironment, enabled = canRecheck,
                            modifier = Modifier.testTag("diagnostics-recheck")) {
                            Text(stringResource(if (healthPhase == KlyroHealthReport.Phase.CHECKING)
                                R.string.health_checking else R.string.health_recheck))
                        }
                        KlyroAnimatedSwitchRow(
                            title = "Automatic diagnostics",
                            subtitle = "Recheck health when opened and every 15 minutes; sharing stays manual.",
                            checked = automaticDiagnosticChecks,
                            motionEnabled = motionEnabled,
                            onCheckedChange = { enabled ->
                                automaticDiagnosticChecks = enabled
                                diagnosticPreferences.edit().putBoolean(
                                    com.oryn.terminal.diagnostics.KlyroDiagnosticAutomationPolicy.AUTOMATIC_CHECKS_KEY,
                                    enabled).apply()
                            }
                        )
                        KlyroSectionHeading(stringResource(R.string.settings_reports_heading))
                        SettingsRowLink("Freeze reports", "Inspect saved reports and stability checks",
                            R.drawable.hugeicons_pulse_rectangle_01) { section = "freeze" }
                        Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.spaceSm)) {
                                KlyroSettingsControl(
                                    "Diagnostic report",
                                    summary = "Environment details, copy and share",
                                    icon = R.drawable.hugeicons_clipboard_list,
                                    expanded = showDiagnosticReport
                                ) { showDiagnosticReport = !showDiagnosticReport }
                                if (showDiagnosticReport) {
                                    Column(Modifier.fillMaxWidth().heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState())) {
                                        Text(
                                            diagnosticReport,
                                            modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                            color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    KlyroSettingsChoiceGrid(columns = 2, selectionGroup = false) {
                                        KlyroSecondaryButton(
                                            onClick = onCopyDiagnostic,
                                            modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                                            accentAction = false
                                        ) {
                                            Icon(painterResource(R.drawable.hugeicons_clipboard_list),
                                                contentDescription = null,
                                                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                            Spacer(Modifier.width(KlyroUiMetrics.spaceSm))
                                            Text("Copy")
                                        }
                                        KlyroSecondaryButton(
                                            onClick = onShareDiagnostic,
                                            modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                                            accentAction = false
                                        ) {
                                            Icon(painterResource(R.drawable.hugeicons_upload_01),
                                                contentDescription = null,
                                                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                            Spacer(Modifier.width(KlyroUiMetrics.spaceSm))
                                            Text("Share")
                                        }
                                    }
                                    Text("Review before sharing. Raw errors and terminal transcripts are excluded.",
                                        color = colors.muted, style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(KlyroUiMetrics.spaceSm))
                                }
                            }
                        }
                    }
                    "about" -> {
                        KlyroSectionHeading(stringResource(R.string.settings_build_heading))
                        Surface(shape = RoundedCornerShape(KlyroUiMetrics.cardCorner), color = colors.tile) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                                ) {
                                    Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold,
                                        color = colors.foreground)
                                    Text("Version $version · ARM64", color = colors.muted,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                Text("Termux TerminalView / TerminalSession",
                                    color = colors.foreground,
                                    style = MaterialTheme.typography.bodyMedium)
                                Text("Private ARM64 Linux runtime · stored in the app sandbox",
                                    color = colors.muted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        KlyroSectionHeading(stringResource(R.string.settings_credits_heading))
                        SettingsRowLink(
                            "JetBrains Mono licence",
                            "SIL Open Font License 1.1 · included in this APK",
                            R.drawable.hugeicons_information_square
                        ) { sourceCodeProLicense = false; showFontLicense = true }
                        SettingsRowLink(
                            "Source Code Pro licence",
                            "SIL Open Font License 1.1 · Adobe",
                            R.drawable.hugeicons_information_square
                        ) { sourceCodeProLicense = true; showFontLicense = true }
                        SettingsRowLink(
                            "Hugeicons licence", "MIT · vector icon set",
                            R.drawable.hugeicons_information_square
                        ) { showHugeiconsLicense = true }
                        SettingsRowLink(
                            "Home illustration credits", "Uiverse · MIT",
                            R.drawable.hugeicons_information_square
                        ) { showIllustrationLicense = true }
                    }
                    "updates" -> {
                        KlyroUpdateCenter(
                            installedVersion = version,
                            channel = updateChannel,
                            result = updateResult,
                            checking = updateChecking,
                            downloading = updateDownloading,
                            verifying = updateVerifying,
                            installing = updateInstalling,
                            awaitingInstaller = awaitingInstallerReturn,
                            progress = updateTransfer.second.takeIf { it > 0 }?.let {
                                (updateTransfer.first.toDouble() / it).coerceIn(0.0, 1.0).toFloat()
                            },
                            bytesReceived = updateTransfer.first,
                            bytesExpected = updateTransfer.second,
                            lastChecked = updateLastChecked,
                            downloaded = downloadedUpdate != null,
                            error = updateError,
                            installMessage = updateInstallMessage,
                            stale = updateStalePreview,
                            showingHistory = showingUpdateHistory,
                            onHistory = { showingUpdateHistory = true },
                            releaseHistory = updateHistory,
                            historyLoading = updateHistoryLoading,
                            historyFailed = updateHistoryFailed,
                            onRetryHistory = { updateHistoryRetry++ },
                            previewOptedIn = previewOptedIn,
                            previewPreferenceEnabled = !updateInstalling && !awaitingInstallerReturn,
                            onPreviewOptIn = { enabled ->
                                if (enabled != previewOptedIn && !updateInstalling && !awaitingInstallerReturn) {
                                    updatePreferences.setPreviewOptIn(enabled)
                                    previewOptedIn = enabled
                                    changeUpdateChannel(updatePreferences.channel)
                                }
                            },
                            automaticChecks = automaticChecks,
                            automaticDownload = automaticDownload,
                            onAutomaticChecks = { enabled ->
                                automaticChecks = enabled
                                updatePreferences.setAutomaticChecks(enabled)
                            },
                            onAutomaticDownload = { enabled ->
                                automaticDownload = enabled
                                updatePreferences.setAutomaticDownload(enabled)
                            },
                            onChannel = { channel ->
                                if (updateChannel != channel && !isUpdateBusy() &&
                                    !awaitingInstallerReturn && updatePreferences.permits(channel)) {
                                    updatePreferences.select(channel)
                                    changeUpdateChannel(channel)
                                }
                            },
                            onRefresh = ::checkForUpdates,
                            onCancel = { updateDownloadJob?.cancel() },
                            skipped = updatePreferences.skippedVersionCode ==
                                ((updateResult as? com.oryn.terminal.updates.UpdateLookup.Available)?.candidate?.version?.code ?: 0L),
                            onSkip = {
                                val candidate = (updateResult as? com.oryn.terminal.updates.UpdateLookup.Available)?.candidate
                                if (candidate != null) {
                                    updatePreferences.skipVersion(candidate.version.code)
                                    checkForUpdates()
                                }
                            },
                            onAction = action@{
                                val candidate = (updateResult as? com.oryn.terminal.updates.UpdateLookup.Available)?.candidate
                                    ?: return@action
                                if (isUpdateBusy() || awaitingInstallerReturn || updateStalePreview ||
                                    candidate.partialCheck || candidate.channel != updateChannel ||
                                    !updatePreferences.permits(candidate.channel)) return@action
                                val actionRevision = updateRevision
                                updateError = null
                                updateInstallMessage = null
                                val readyFile = downloadedUpdate
                                if (readyFile != null) {
                                    updateInstalling = true
                                    scope.launch {
                                        try {
                                            val action = com.oryn.terminal.updates.KlyroUpdateInstaller.install(
                                                context, readyFile, candidate) {
                                                updateJournal.expectInstall(installedUpdateVersion.code, candidate.releaseInfo())
                                            }
                                            updateInstallMessage = when (action) {
                                                com.oryn.terminal.updates.InstallAction.PermissionRequired ->
                                                    installerPermission
                                                com.oryn.terminal.updates.InstallAction.Started -> {
                                                    awaitingInstallerReturn = true
                                                    installerHandoff
                                                }
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (failure: Exception) {
                                            updateJournal.clearExpectedInstall()
                                            if (failure is com.oryn.terminal.updates.UpdateException) {
                                                readyFile.delete()
                                                downloadedUpdate = null
                                            }
                                            updateError = (failure as? com.oryn.terminal.updates.UpdateException)?.message ?: installerError
                                        } finally { updateInstalling = false }
                                    }
                                } else {
                                    updateDownloading = true
                                    updateTransfer = 0L to -1L
                                    updateDownloadJob = scope.launch {
                                        var unverifiedDownload: java.io.File? = null
                                        try {
                                            val counters = java.util.concurrent.atomic.AtomicLong(0)
                                            val expected = java.util.concurrent.atomic.AtomicLong(candidate.artifactSize)
                                            val validating = java.util.concurrent.atomic.AtomicBoolean(false)
                                            val reporter = launch reportProgress@{
                                                while (true) {
                                                    if (actionRevision != updateRevision) return@reportProgress
                                                    updateTransfer = counters.get() to expected.get()
                                                    if (validating.get()) updateVerifying = true
                                                    kotlinx.coroutines.delay(120)
                                                }
                                            }
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    val downloadContext = kotlin.coroutines.coroutineContext
                                                    unverifiedDownload = com.oryn.terminal.updates.KlyroUpdateRepository(context)
                                                        .download(candidate, onVerifying = { validating.set(true) }) { received, total ->
                                                            if (downloadContext[Job]?.isActive == false)
                                                                throw CancellationException("Download cancelled")
                                                            counters.set(received)
                                                            if (total > 0) expected.set(total)
                                                        }
                                                }
                                            } finally { reporter.cancel() }
                                            updateVerifying = true
                                            val file = checkNotNull(unverifiedDownload)
                                            withContext(Dispatchers.IO) {
                                                com.oryn.terminal.updates.KlyroUpdateInstaller.validate(context, file, candidate)
                                            }
                                            if (actionRevision == updateRevision && updatePreferences.permits(candidate.channel)) {
                                                downloadedUpdate = file
                                                unverifiedDownload = null
                                            }
                                        } catch (cancelled: CancellationException) {
                                            if (actionRevision == updateRevision) updateError = updateCancelled
                                            throw cancelled
                                        } catch (failure: Exception) {
                                            if (actionRevision == updateRevision) {
                                                updateStalePreview = (failure as? com.oryn.terminal.updates.UpdateException)?.stalePreview == true
                                                updateError = (failure as? com.oryn.terminal.updates.UpdateException)?.message ?: updateDownloadError
                                            }
                                        } finally {
                                            unverifiedDownload?.delete()
                                            if (actionRevision == updateRevision) {
                                                updateDownloading = false
                                                updateVerifying = false
                                                updateDownloadJob = null
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
                            }
                        }
                    }
                }
            }
        }
        accentPalette.state.visible.firstOrNull { it.id == editingAccentId }?.let { swatch ->
            KlyroPaletteColorEditor(
                item = swatch,
                canUseHex = { accentPalette.state.canEditColor(swatch.id, it) },
                savedColors = accentPalette.state.hidden,
                onReplaceWithSavedColor = { savedId ->
                    val next = accentPalette.state.replaceVisibleWithSaved(swatch.id, savedId)
                    if (accentId == swatch.id) updateAccentPalette(next.use(savedId), savedId)
                    else updateAccentPalette(next)
                    editingAccentId = null
                },
                onSave = { hex, name ->
                    val next = accentPalette.state.editVisible(swatch.id, hex, name)
                    val preferred = if (accentId == swatch.id && hex != swatch.hex) "custom:$hex" else accentId
                    updateAccentPalette(next, preferred)
                    editingAccentId = null
                },
                onRemove = if (accentPalette.state.visible.size <= 1) null else ({
                    updateAccentPalette(accentPalette.state.remove(swatch.id))
                    editingAccentId = null
                }),
                onDismiss = { editingAccentId = null }
            )
        }
        if (showColorPicker) {
            val initialColor = remember(accentId) {
                val hex = if (accentId.startsWith("custom:#")) accentId.removePrefix("custom:")
                    else (KlyroColors.selectedOption(accentId)?.sourceHex ?: KlyroColors.ELECTRIC_BLUE_HEX)
                AndroidColor.parseColor(hex)
            }
            KlyroColorPickerDialog(
                initialArgb = initialColor,
                palette = accentPalette,
                onPaletteAccentChanged = onAccentIdChange,
                onApply = { selectManualAccent(it); showColorPicker = false },
                onDismiss = { showColorPicker = false }
            )
        }
        if (showHugeiconsLicense) {
            KlyroLicenseDialog("Hugeicons · MIT", "licenses/hugeicons-MIT.txt") {
                showHugeiconsLicense = false
            }
        }
        if (showIllustrationLicense) {
            KlyroLicenseDialog("Home illustrations · MIT", "licenses/home-illustrations-MIT.txt") {
                showIllustrationLicense = false
            }
        }
        if (showFontLicense) {
            KlyroLicenseDialog(
                if (sourceCodeProLicense) "Source Code Pro · OFL 1.1" else "JetBrains Mono · OFL 1.1",
                if (sourceCodeProLicense) "fonts/SourceCodePro-OFL.txt" else "fonts/OFL.txt"
            ) {
                showFontLicense = false
            }
        }
    }
}

@Composable
internal fun KlyroFolderAccessSummary(count: Int) {
    val colors = LocalKlyroColors.current
    val connected = count > 0
    val failed = count < -1
    val label = when {
        count == -1 -> "Checking connected folders…"
        failed -> "Folders unavailable; reconnect and retry"
        count == 0 -> "No folder connected"
        count == 1 -> "1 folder connected"
        else -> "$count folders connected"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceXs),
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(R.drawable.hugeicons_folder_01), contentDescription = null,
            tint = if (failed) colors.danger else if (connected) colors.readyInk else colors.muted,
            modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
        Text(label, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            fontWeight = FontWeight.SemiBold, color = colors.foreground)
    }
}

@Composable
private fun settingsSectionTitle(section: String, updateHistory: Boolean): String = stringResource(when (section) {
    "appearance" -> R.string.settings_route_appearance
    "launcher-icons" -> R.string.launcher_icon_page
    "keyboard" -> R.string.settings_route_keyboard
    "files" -> R.string.settings_route_files
    "privacy" -> R.string.settings_route_privacy
    "diagnostics" -> R.string.settings_route_diagnostics
    "freeze" -> R.string.settings_route_freeze
    "about" -> R.string.settings_route_about
    "updates" -> if (updateHistory) R.string.updates_history else R.string.updates_title
    else -> R.string.settings_route_home
})

@Composable
private fun KlyroEnvironmentVerdict(
    phase: KlyroHealthReport.Phase,
    lastCheck: KlyroHealthReport.Check?
) {
    val colors = LocalKlyroColors.current
    val title = when (phase) {
        KlyroHealthReport.Phase.MISSING -> R.string.health_setup_missing
        KlyroHealthReport.Phase.INSPECTION_FAILED -> R.string.health_inspection_failed
        KlyroHealthReport.Phase.INSTALLING -> R.string.health_installing
        KlyroHealthReport.Phase.CHECKING -> R.string.health_checking
        KlyroHealthReport.Phase.UNCHECKED -> R.string.health_unchecked
        KlyroHealthReport.Phase.PROBE_FAILED -> R.string.health_probe_failed
        KlyroHealthReport.Phase.READY_WITH_WARNINGS -> R.string.health_warning
        KlyroHealthReport.Phase.READY -> R.string.health_ready
    }
    val details = when (phase) {
        KlyroHealthReport.Phase.MISSING -> R.string.health_setup_missing_help
        KlyroHealthReport.Phase.INSPECTION_FAILED -> R.string.health_inspection_failed_help
        KlyroHealthReport.Phase.INSTALLING -> R.string.health_installing_help
        KlyroHealthReport.Phase.CHECKING -> R.string.health_checking_help
        else -> R.string.health_scope
    }
    val locale = LocalConfiguration.current.locales[0]
    val checkedAt = remember(lastCheck, locale) {
        lastCheck?.let {
            java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT, java.text.DateFormat.SHORT, locale
            ).format(java.util.Date(it.completedAtMillis))
        }
    }
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium,
            color = if (phase == KlyroHealthReport.Phase.READY) colors.readyInk else colors.foreground)
        Text(stringResource(details), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        if (checkedAt != null) {
            Text(stringResource(R.string.health_last_check, checkedAt),
                style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}

@Composable
private fun SettingsRowLink(title: String, subtitle: String, icon: Int, onClick: () -> Unit) {
    KlyroActionRow(label = title, subtitle = subtitle, icon = icon, onClick = onClick,
        trailing = true, iconWell = false)
}

@Composable
private fun SettingsListDivider() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(start = 48.dp),
        color = LocalKlyroColors.current.muted.copy(alpha = .16f)
    )
}

@Composable
private fun klyroSegmentColors() = SegmentedButtonDefaults.colors(
    activeContainerColor = LocalKlyroColors.current.sheet,
    activeContentColor = LocalKlyroColors.current.foreground,
    activeBorderColor = LocalKlyroColors.current.accent,
    inactiveContainerColor = LocalKlyroColors.current.tile,
    inactiveContentColor = LocalKlyroColors.current.muted,
    inactiveBorderColor = LocalKlyroColors.current.muted.copy(alpha = .35f)
)
