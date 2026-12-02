package com.oryn.terminal.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.oryn.terminal.R
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.platform.LocalContext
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
    onSetupStorage: () -> Unit,
    onImportStorageFolder: () -> Unit,
    onImportFile: () -> Unit,
    onExportFile: () -> Unit,
    diagnosticReport: String,
    onRecheckEnvironment: () -> Unit,
    verifyingRuntime: Boolean = false,
    onCopyDiagnostic: () -> Unit,
    onShareDiagnostic: () -> Unit,
    onDismiss: () -> Unit
) {
    var section by rememberSaveable(initialSection) {
        mutableStateOf(initialSection.takeIf {
            it in setOf("home", "appearance", "keyboard", "files",
                "privacy", "diagnostics", "freeze", "about", "updates")
        } ?: "home")
    }
    DisposableEffect(Unit) {
        com.oryn.terminal.diagnostics.FreezeRecorder.settingsVisible.value = true
        onDispose { com.oryn.terminal.diagnostics.FreezeRecorder.settingsVisible.value = false }
    }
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
    val illustration by rememberHomeIllustrationSettings()
    val illustrationPrefs = remember(context) { homeIllustrationPrefs(context) }
    val updatePreferences = remember(context) {
        context.getSharedPreferences("klyro_updates", Context.MODE_PRIVATE)
    }
    var updateChannel by rememberSaveable {
        mutableStateOf(com.oryn.terminal.updates.UpdateChannel.fromStorage(
            updatePreferences.getString("channel", "stable")))
    }
    var updateChecking by remember { mutableStateOf(false) }
    var updateInstalling by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateStalePreview by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<com.oryn.terminal.updates.UpdateLookup?>(null) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableFloatStateOf(0f) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadedUpdate by remember { mutableStateOf<java.io.File?>(null) }
    var selectedBrand by remember { mutableStateOf(KlyroBrandChoice.DEFAULT) }
    var brandSwitchError by rememberSaveable { mutableStateOf(false) }
    var brandReady by remember { mutableStateOf(false) }
    var brandChecking by remember { mutableStateOf(true) }
    var brandRevision by remember { mutableStateOf(0) }
    var brandUpdating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val colors = LocalKlyroColors.current
    val motionEnabled = rememberHomeMotionEnabled()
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
        if (section != "appearance") return@LaunchedEffect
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
            showColorPicker -> showColorPicker = false
            showFontLicense -> showFontLicense = false
            showHugeiconsLicense -> showHugeiconsLicense = false
            showIllustrationLicense -> showIllustrationLicense = false
            cannotOpenPermissions -> cannotOpenPermissions = false
            section != "home" -> section =
                KlyroSettingsBackPolicy.sectionForBack(section) ?: "home"
            else -> onDismiss()
        }
    }
    // System Back follows the same one-level-up path as the visible Back
    // control; only the Settings root dismisses the sheet. Keeping the two
    // routes different stranded users who expected Back to return to the
    // section list.
    val canDismissSheet = !showColorPicker && !showFontLicense &&
        !showHugeiconsLicense && !showIllustrationLicense && !brandUpdating &&
        !updateInstalling
    BackHandler(enabled = canDismissSheet) { navigateBack() }
    val version = com.oryn.terminal.BuildConfig.VERSION_NAME
    val installedUpdateVersion = remember {
        com.oryn.terminal.updates.KlyroVersion(
            com.oryn.terminal.BuildConfig.VERSION_CODE.toLong(), version)
    }
    fun checkForUpdates() {
        if (!com.oryn.terminal.updates.KlyroUpdatePolicy.operationsIdle(
                updateChecking, updateDownloading, updateInstalling)) return
        val downloadedCandidate = (updateResult as? com.oryn.terminal.updates.UpdateLookup.Available)
            ?.candidate
        updateChecking = true
        updateError = null
        scope.launch {
            try {
                val latest = withContext(Dispatchers.IO) {
                    com.oryn.terminal.updates.KlyroUpdateRepository(context).check(
                        updateChannel,
                        installedUpdateVersion
                    )
                }
                if (downloadedUpdate != null && !com.oryn.terminal.updates.keepDownloadedUpdate(
                        downloadedCandidate, latest)) {
                    downloadedUpdate?.delete()
                    downloadedUpdate = null
                }
                updateStalePreview = false
                updateResult = latest
            } catch (failure: Exception) {
                updateError = failure.message ?: "Could not check for updates. Try again."
            } finally { updateChecking = false }
        }
    }
    LaunchedEffect(section) {
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.SETTINGS,
            listOf("home", "appearance", "keyboard", "files", "privacy", "diagnostics", "freeze", "about", "updates").indexOf(section).toLong())
    }
    LaunchedEffect(section, updateChannel) {
        if (section == "updates") checkForUpdates()
    }

    // Use actual measured overflow instead of guessing page height from row counts.
    KlyroModalTheme {
        KlyroSheet(onDismissRequest = onDismiss, dismissEnabled = canDismissSheet) {
            Column(
                modifier = Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth)
                    .fillMaxWidth()
                    .heightIn(max = KlyroUiMetrics.sheetContentMax)
                    .imePadding()
                    // Keep bottom actions above gesture navigation. On Pixel 9
                    // the Diagnostics recheck button was partly cropped.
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
                    if (section == "home") {
                        KlyroSheetTitle("Settings", modifier = Modifier.weight(1f))
                    } else {
                        TextButton(
                            onClick = ::navigateBack,
                            modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.hugeicons_arrow_left_01),
                                    contentDescription = null, tint = colors.muted,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                Text(if (section == "freeze") "Diagnostics" else "Settings")
                            }
                        }
                    }
                    TextButton(onClick = onDismiss, enabled = canDismissSheet,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text("Close")
                    }
                }
                if (section == "appearance") KlyroSectionHeading("Appearance")
                // Keep Back and Close reachable while large Settings sections scroll.
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(remember(section) { ScrollState(0) }),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.bentoGridGap)
                ) {
                when (section) {
                    "home" -> {
                        KlyroSettingsChoiceGrid(columns = 2, selectionGroup = false) {
                            Box(Modifier.weight(1f)) {
                                SettingsBentoTile("Appearance", "Themes & type", R.drawable.hugeicons_palette) { section = "appearance" }
                            }
                            Box(Modifier.weight(1f)) {
                                SettingsBentoTile("Keyboard", "Keys & modifiers", R.drawable.ic_klyro_keyboard_keys) {
                                    section = "keyboard"
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                SettingsBentoTile("Storage", "Files & folders", R.drawable.hugeicons_folder_01) {
                                    section = "files"
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                SettingsBentoTile("Privacy", "Local controls", R.drawable.hugeicons_shield_01) {
                                    section = "privacy"
                                }
                            }
                        }
                        SettingsRowLink("Diagnostics", "Environment checks and reports",
                            R.drawable.hugeicons_pulse_rectangle_01) {
                            section = "diagnostics"
                        }
                        SettingsRowLink("App updates", "Check and install Klyro updates",
                            R.drawable.hugeicons_download_01) { section = "updates" }
                        SettingsRowLink("About", "Build information and licences",
                            R.drawable.hugeicons_information_square) {
                            section = "about"
                        }
                    }
                    "appearance" -> {
                        val appearanceInlineWidth = 240.dp
                        Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceLg)) {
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
                                    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                        Text("Accent", color = colors.muted,
                                            style = MaterialTheme.typography.bodyMedium)
                                    FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
                                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                                        ) {
                                            Row(
                                                modifier = Modifier.selectableGroup(),
                                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                KlyroColors.primary.forEach { preset ->
                                                    KlyroAccentSwatch(
                                                        accent = KlyroColors.create(true, preset.id).accent,
                                                        active = accentId == preset.id,
                                                        description = preset.label + " accent",
                                                        onClick = { onAccentIdChange(preset.id) }
                                                    )
                                                }
                                            }
                                            Surface(
                                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                                    .clickable(
                                                        role = Role.Button,
                                                        onClickLabel = "Choose custom accent"
                                                    ) { showColorPicker = true }
                                                    .semantics {
                                                        contentDescription = "Choose custom accent"
                                                    },
                                                color = Color.Transparent,
                                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                                border = BorderStroke(
                                                    1.dp, colors.muted.copy(alpha = .35f)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(
                                                        horizontal = KlyroUiMetrics.spaceMd
                                                    ),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        painterResource(R.drawable.hugeicons_plus_sign),
                                                        contentDescription = null,
                                                        tint = colors.accent,
                                                        modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                                    )
                                                    Spacer(Modifier.width(KlyroUiMetrics.spaceXs))
                                                    Text("Custom", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            KlyroAppearanceGroup("Terminal text") {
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
                            KlyroAppearanceGroup("Launcher icon") {
                                if (brandChecking) {
                                    KlyroInlineNotice("Checking current launcher icon…")
                                } else if (brandUpdating) {
                                    KlyroInlineNotice("Updating launcher icon…")
                                }
                                KlyroSettingsChoiceGrid(columns = 2, minimumInlineWidth = appearanceInlineWidth) {
                                    listOf(
                                        KlyroBrandChoice.DEFAULT to "B · Default",
                                        KlyroBrandChoice.ALTERNATIVE to "A · Animal"
                                    ).forEach { (choice, title) ->
                                        Surface(
                                            modifier = Modifier.weight(1f)
                                                .heightIn(min = KlyroUiMetrics.minTouch)
                                                .clickable(
                                                    enabled = !brandUpdating && !brandChecking,
                                                    role = Role.RadioButton,
                                                    onClickLabel = "Select launcher icon $title"
                                                ) {
                                                    brandUpdating = true
                                                    brandSwitchError = false
                                                    scope.launch {
                                                        val (ok, actual) = withContext(Dispatchers.IO) {
                                                            val succeeded = runCatching {
                                                                KlyroBrandChoice.isVerifiedSelection(context, choice) ||
                                                                    KlyroBrandChoice.select(context, choice)
                                                            }.getOrDefault(false)
                                                            succeeded to KlyroBrandChoice.confirmedSelection(context)
                                                        }
                                                        if (actual != null) selectedBrand = actual
                                                        brandReady = actual != null
                                                        brandSwitchError = !ok || actual == null
                                                        brandUpdating = false
                                                    }
                                                }.semantics {
                                                    contentDescription = "Launcher icon $title"
                                                    selected = brandReady && selectedBrand == choice
                                                    stateDescription = when {
                                                        brandChecking -> "Checking launcher icon"
                                                        brandUpdating -> "Updating launcher icon"
                                                        !brandReady -> "Current icon unconfirmed"
                                                        selectedBrand == choice -> "Selected"
                                                        else -> "Not selected"
                                                    }
                                                },
                                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                            color = if (brandReady && selectedBrand == choice)
                                                colors.sheet else Color.Transparent,
                                            border = if (brandReady && selectedBrand == choice) BorderStroke(1.dp, colors.accent) else null
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    painterResource(
                                                        if (choice == KlyroBrandChoice.DEFAULT)
                                                            R.drawable.ic_klyro_brand_b
                                                        else R.drawable.ic_klyro_brand_a
                                                    ),
                                                    contentDescription = null,
                                                    tint = Color.Unspecified,
                                                    modifier = Modifier.size(48.dp)
                                                )
                                                Text(title, color = colors.foreground,
                                                    style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                                if (brandSwitchError && !brandChecking && !brandUpdating) {
                                    KlyroInlineNotice(if (brandReady)
                                        "The icon change could not be completed. The confirmed selection is shown. Choose an icon to try again."
                                        else "The current launcher icon could not be confirmed. Choose an icon or retry the check.",
                                        isError = true)
                                    if (!brandReady) {
                                        TextButton(onClick = { brandRevision += 1 },
                                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                            Text("Retry icon check")
                                        }
                                    }
                                }
                                Text("Reopen your launcher if the icon has not refreshed.",
                                    color = colors.muted, style = MaterialTheme.typography.labelSmall)
                            }
                            KlyroAppearanceGroup("Home illustration") {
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
                                            color = if (active) colors.sheet else Color.Transparent,
                                            border = BorderStroke(1.dp, if (active) colors.accent else colors.muted.copy(alpha = .24f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(KlyroUiMetrics.spaceSm),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(option.label, color = colors.foreground,
                                                        style = MaterialTheme.typography.bodyMedium)
                                                    Text(option.description, color = colors.muted,
                                                        style = MaterialTheme.typography.labelSmall)
                                                }
                                                if (active) Text("Selected", color = colors.accent,
                                                    style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .heightIn(min = KlyroUiMetrics.minTouch)
                                        .toggleable(illustration.advanced, role = Role.Switch) { enabled ->
                                            illustrationPrefs.edit().putBoolean("advanced", enabled).apply()
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Advanced settings", color = colors.foreground,
                                            style = MaterialTheme.typography.bodyMedium)
                                        Text("Customize animation behavior", color = colors.muted,
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                    Switch(checked = illustration.advanced, onCheckedChange = null,
                                        modifier = Modifier.clearAndSetSemantics { })
                                }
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
                    "keyboard" -> {
                        KlyroSectionHeading("Keyboard")
                        Text("Modifier status", color = colors.muted,
                            style = MaterialTheme.typography.labelMedium)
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
                        OutlinedButton(
                            onClick = onResetModifiers,
                            enabled = activeModifiers.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().heightIn(
                                min = KlyroUiMetrics.minTouch
                            ),
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.foreground,
                                disabledContentColor = colors.muted
                            ),
                            border = BorderStroke(1.dp, colors.muted.copy(alpha = .35f))
                        ) {
                            Text(if (activeModifiers.isEmpty()) "All modifiers released"
                                else "Release active modifiers")
                        }
                        Text("Hold a direction key for its extended action.",
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        KlyroSectionHeading("Terminal layout", "Optional; defaults preserve current layout")
                        val terminalPrefs = remember(context) {
                            context.getSharedPreferences(KlyroTerminalUiPreferences.FILE, android.content.Context.MODE_PRIVATE)
                        }
                        var adaptiveHeader by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, false)) }
                        var adaptiveToolbar by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, false)) }
                        var sessionDrawer by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, false)) }
                        var shortcutLayout by remember {
                            mutableStateOf(KlyroTerminalShortcutLayout.fromStored(
                                terminalPrefs.getString(KlyroTerminalUiPreferences.SHORTCUT_LAYOUT, null)).storageValue)
                        }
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
                            Column(Modifier.weight(1f)) { Text("Adaptive toolbar"); Text("Compact chrome while keyboard open", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = adaptiveToolbar, onCheckedChange = null)
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            sessionDrawer, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, it) { value -> sessionDrawer = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Session drawer"); Text("Optional session switcher", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = sessionDrawer, onCheckedChange = null)
                        }
                        KlyroSettingsChoiceGrid(columns = 3, selectionGroup = true) {
                            KlyroTerminalShortcutLayout.entries.forEach { layout ->
                                val selected = shortcutLayout == layout.storageValue
                                Surface(modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).clickable(
                                    role = androidx.compose.ui.semantics.Role.RadioButton,
                                    onClickLabel = "Use ${layout.name.lowercase()} shortcuts",
                                    onClick = {
                                        shortcutLayout = layout.storageValue
                                        terminalPrefs.edit().putString(KlyroTerminalUiPreferences.SHORTCUT_LAYOUT, layout.storageValue).apply()
                                    }).semantics { this.selected = selected },
                                    color = if (selected) colors.accent.copy(alpha = .17f) else colors.key,
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) { Text(layout.name.lowercase().replaceFirstChar { it.titlecase() }) }
                                }
                            }
                        }
                    }
                    "files" -> {
                        val authorized = authorizedFolderCount > 0
                        KlyroSectionHeading("Files & storage")
                        KlyroFolderAccessSummary(authorizedFolderCount)
                        if (authorizedFolderCount == -2) {
                            TextButton(onClick = { folderRevision += 1 },
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                Text("Retry folder check")
                            }
                        }
                        Button(
                            onClick = { onDismiss(); onSetupStorage() },
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = KlyroUiMetrics.optionRow),
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent, contentColor = colors.onAccent
                            )
                        ) { Text(if (authorized) "Add another folder" else "Choose a folder") }
                        SettingsRowLink("Import from folder",
                            "Copy up to 30 files into ~/storage-imports.",
                            R.drawable.hugeicons_folder_01) {
                            onDismiss()
                            onImportStorageFolder()
                        }
                        SettingsRowLink("Import a file",
                            "Choose a document through Android's file picker.",
                            R.drawable.hugeicons_download_01) {
                            onDismiss()
                            onImportFile()
                        }
                        SettingsRowLink("Export a private file",
                            "Choose a file in HOME and save it with Android's picker.",
                            R.drawable.hugeicons_upload_01) {
                            onDismiss()
                            onExportFile()
                        }
                        Text("Android restricts the Download root. Use Import a file for downloads; SAF does not mount ~/storage/downloads.",
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    "privacy" -> {
                        KlyroSectionHeading("Privacy")
                        Text("Terminal output may contain secrets. Use the ALL shortcut to select and copy it. Multiline pastes require confirmation; diagnostics exclude transcripts.",
                            style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                        Surface(color = colors.tile,
                            shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceMd),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                            ) {
                                Icon(painterResource(R.drawable.hugeicons_shield_01),
                                    contentDescription = null, tint = colors.accent,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
                                Text("Shell files stay inside Klyro's private app storage.",
                                    modifier = Modifier.weight(1f),
                                    color = colors.foreground,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        SettingsRowLink("Android permissions",
                            "Review app access in Android system settings.",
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
                                "Android settings could not be opened. You can open App info from " +
                                    "the Android Settings app instead.",
                                isError = true
                            )
                            TextButton(onClick = { cannotOpenPermissions = false },
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                Text("Dismiss")
                            }
                        }
                    }
                    "freeze" -> FreezeReportsPane(onStabilityTestStarted = onDismiss)
                    "diagnostics" -> {
                        KlyroSectionHeading("Diagnostics", "Local checks; no commands run automatically.")
                        Surface(
                            color = colors.tile,
                            shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
                        ) {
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
                        }
                        if (verifyingRuntime) {
                            KlyroInlineNotice(
                                "Checking the private environment. The current report " +
                                    "will refresh when verification finishes."
                            )
                        }
                        Button(
                            onClick = onRecheckEnvironment,
                            enabled = !verifyingRuntime,
                            modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Text(if (verifyingRuntime) "Checking environment…" else "Recheck environment")
                        }
                        KlyroSettingsChoiceGrid(columns = 2, selectionGroup = false) {
                            OutlinedButton(
                                onClick = onCopyDiagnostic,
                                modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.foreground),
                                border = BorderStroke(1.dp, colors.muted.copy(alpha = .35f))
                            ) {
                                Icon(painterResource(R.drawable.hugeicons_clipboard_list),
                                    contentDescription = null,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                Spacer(Modifier.width(KlyroUiMetrics.spaceSm))
                                Text("Copy")
                            }
                            OutlinedButton(
                                onClick = onShareDiagnostic,
                                modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.foreground),
                                border = BorderStroke(1.dp, colors.muted.copy(alpha = .35f))
                            ) {
                                Icon(painterResource(R.drawable.hugeicons_upload_01),
                                    contentDescription = null,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                                Spacer(Modifier.width(KlyroUiMetrics.spaceSm))
                                Text("Share")
                            }
                        }
                        Text("Review before sharing. Raw errors and terminal transcripts are excluded.",
                            color = colors.muted, style = MaterialTheme.typography.labelSmall)
                        SettingsRowLink("Freeze reports", "Inspect saved reports and stability checks",
                            R.drawable.hugeicons_pulse_rectangle_01) { section = "freeze" }
                    }
                    "about" -> {
                        KlyroSectionHeading("About Klyro Shell")
                        Surface(shape = RoundedCornerShape(KlyroUiMetrics.cardCorner), color = colors.tile) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                                ) {
                                    Text("Klyro Shell", fontWeight = FontWeight.Bold,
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
                        KlyroSectionHeading("App updates", "Updates are checked inside Klyro.")
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics {
                            contentDescription = "Update channel"
                        }) {
                            com.oryn.terminal.updates.UpdateChannel.entries.forEachIndexed { index, channel ->
                                SegmentedButton(
                                    colors = klyroSegmentColors(),
                                    selected = updateChannel == channel,
                                    enabled = com.oryn.terminal.updates.KlyroUpdatePolicy.operationsIdle(
                                        updateChecking, updateDownloading, updateInstalling),
                                    onClick = {
                                        if (updateChannel != channel) {
                                            updateChannel = channel
                                            updatePreferences.edit().putString("channel", channel.storageValue).apply()
                                            updateResult = null
                                            downloadedUpdate?.delete()
                                            downloadedUpdate = null
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index,
                                        com.oryn.terminal.updates.UpdateChannel.entries.size),
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                ) { Text(channel.label) }
                            }
                        }
                        Surface(color = colors.tile,
                            shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                            Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                Text("Installed version", color = colors.muted,
                                    style = MaterialTheme.typography.labelMedium)
                                Text("$version · ARM64", color = colors.foreground,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold)
                                Text(if (updateChannel == com.oryn.terminal.updates.UpdateChannel.STABLE)
                                    "Stable releases · signed APK" else "Preview · cumulative signed updates",
                                    color = colors.muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        when (val result = updateResult) {
                            is com.oryn.terminal.updates.UpdateLookup.Available -> Surface(
                                color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                    Text("Update available", color = colors.readyInk,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    Text(result.candidate.version.name, color = colors.foreground,
                                        style = MaterialTheme.typography.bodyLarge)
                                    result.candidate.sourceBranch?.takeIf {
                                        result.candidate.channel == com.oryn.terminal.updates.UpdateChannel.PREVIEW
                                    }?.let { source ->
                                        if (source != com.oryn.terminal.updates.KlyroUpdatePolicy.branchOrMain(
                                                com.oryn.terminal.BuildConfig.UPDATE_BRANCH)) {
                                            KlyroInlineNotice("This Preview switches to the cumulative update channel and may not contain all installed features.")
                                        }
                                    }
                                    if (result.candidate.notes.isNotBlank()) {
                                        Text("What's new", color = colors.foreground,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold)
                                        Text(result.candidate.notes.take(2_000), color = colors.muted,
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (updateDownloading) {
                                        LinearProgressIndicator(progress = { updateProgress },
                                            modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                        Text(if (updateProgress > 0f)
                                            "Downloading ${(updateProgress * 100).toInt()}%" else "Preparing secure download…",
                                            color = colors.muted,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                        TextButton(onClick = { updateDownloadJob?.cancel() },
                                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                            Text("Cancel download", color = colors.muted)
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            val readyFile = downloadedUpdate
                                            if (readyFile != null) {
                                                if (!updateInstalling) scope.launch {
                                                    updateInstalling = true
                                                    try {
                                                        val canInstall = withContext(Dispatchers.IO) {
                                                            com.oryn.terminal.updates.KlyroUpdateInstaller.validate(
                                                                context, readyFile, result.candidate)
                                                            com.oryn.terminal.updates.KlyroUpdateInstaller
                                                                .canInstallPackages(context)
                                                        }
                                                        if (canInstall) {
                                                            com.oryn.terminal.updates.KlyroUpdateInstaller
                                                                .openInstaller(context, readyFile)
                                                        } else {
                                                            com.oryn.terminal.updates.KlyroUpdateInstaller
                                                                .requestPackageInstallPermission(context)
                                                            updateError = "Allow Klyro to install updates in Android settings, then tap Install again."
                                                        }
                                                    } catch (failure: CancellationException) {
                                                        throw failure
                                                    } catch (failure: Exception) {
                                                        if (failure is com.oryn.terminal.updates.UpdateException) {
                                                            downloadedUpdate?.delete()
                                                            downloadedUpdate = null
                                                        }
                                                        updateStalePreview = (failure as? com.oryn.terminal.updates.UpdateException)
                                                            ?.stalePreview == true
                                                        updateError = failure.message ?: "The APK could not be verified."
                                                    } finally {
                                                        updateInstalling = false
                                                    }
                                                }
                                            } else if (!updateDownloading) {
                                                updateDownloading = true
                                                updateProgress = 0f
                                                updateError = null
                                                updateStalePreview = false
                                                updateDownloadJob = scope.launch {
                                                    var unverifiedDownload: java.io.File? = null
                                                    try {
                                                        val file = withContext(Dispatchers.IO) {
                                                            com.oryn.terminal.updates.KlyroUpdateRepository(context)
                                                                .download(result.candidate) { received, total ->
                                                                    if (updateDownloadJob?.isActive == false)
                                                                        throw CancellationException("Download cancelled")
                                                                    if (total > 0) updateProgress = (received.toFloat() / total).coerceIn(0f, 1f)
                                                                }
                                                        }
                                                        unverifiedDownload = file
                                                        withContext(Dispatchers.IO) {
                                                            com.oryn.terminal.updates.KlyroUpdateInstaller.validate(
                                                                context, file, result.candidate)
                                                        }
                                                        downloadedUpdate = file
                                                        unverifiedDownload = null
                                                    } catch (failure: CancellationException) {
                                                        unverifiedDownload?.delete()
                                                        updateError = "Download cancelled. You can try again."
                                                    } catch (failure: Exception) {
                                                        unverifiedDownload?.delete()
                                                        updateStalePreview = (failure as? com.oryn.terminal.updates.UpdateException)
                                                            ?.stalePreview == true
                                                        updateError = failure.message ?: "Download or verification failed."
                                                    } finally {
                                                        updateDownloading = false
                                                        updateDownloadJob = null
                                                    }
                                                }
                                            }
                                        },
                                        enabled = com.oryn.terminal.updates.KlyroUpdatePolicy.operationsIdle(
                                            updateChecking, updateDownloading, updateInstalling) &&
                                            !updateStalePreview,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
                                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent,
                                            contentColor = colors.onAccent)
                                    ) {
                                        Text(when {
                                            updateDownloading -> "Downloading…"
                                            updateInstalling -> "Verifying update…"
                                            downloadedUpdate != null -> "Install update"
                                            else -> "Download update"
                                        })
                                    }
                                }
                            }
                            com.oryn.terminal.updates.UpdateLookup.Current -> KlyroInlineNotice(
                                "Klyro is up to date on the ${updateChannel.label} channel.")
                            com.oryn.terminal.updates.UpdateLookup.NonePublished -> KlyroInlineNotice(
                                if (updateChannel == com.oryn.terminal.updates.UpdateChannel.STABLE)
                                    "No Stable release is published yet. Preview builds may be available on the Preview channel."
                                else "No signed Preview build has been published yet.")
                            null -> if (updateChecking) KlyroInlineNotice("Checking ${updateChannel.label} updates…")
                        }
                        updateError?.let { error ->
                            KlyroInlineNotice(error, isError = true)

                        }
                        OutlinedButton(
                            onClick = ::checkForUpdates,
                            enabled = com.oryn.terminal.updates.KlyroUpdatePolicy.operationsIdle(
                                updateChecking, updateDownloading, updateInstalling),
                            modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.foreground),
                            border = BorderStroke(1.dp, colors.muted.copy(alpha = .35f))
                        ) { Text(when {
                            updateChecking -> "Checking…"
                            updateStalePreview -> "Find a newer Preview"
                            else -> "Check for updates"
                        }) }
                    }
                }
                }
            }
        }
        if (showColorPicker) {
            val initialColor = remember(accentId) {
                val hex = if (accentId.startsWith("custom:#")) accentId.removePrefix("custom:")
                    else (KlyroColors.selectedOption(accentId)?.sourceHex ?: "#BDCC64")
                AndroidColor.parseColor(hex)
            }
            KlyroColorPickerDialog(
                initialArgb = initialColor,
                onApply = { onAccentIdChange(it); showColorPicker = false },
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
        failed -> "Folder status unavailable"
        count == 0 -> "No folder connected"
        count == 1 -> "1 folder connected"
        else -> "$count folders connected"
    }
    Surface(
        color = if (failed) colors.dangerContainer else if (connected)
            colors.readyInk.copy(alpha = .10f) else colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceMd),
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
}

@Composable
private fun SettingsRowLink(title: String, subtitle: String, icon: Int, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    Surface(
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
    ) {
        KlyroActionRow(
            label = title, subtitle = subtitle, icon = icon, onClick = onClick,
            trailing = true, iconWell = true
        )
    }
}

@Composable
private fun SettingsBentoTile(
    title: String,
    subtitle: String,
    icon: Int,
    onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.bentoMinHeight)
            .clickable(role = Role.Button, onClickLabel = "Open " + title, onClick = onClick),
        shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner),
        color = colors.tile
    ) {
        Column(Modifier.padding(KlyroUiMetrics.bentoInnerPadding),
            verticalArrangement = Arrangement.SpaceBetween) {
            Box(
                modifier = Modifier.size(KlyroUiMetrics.iconWell)
                    .background(colors.sheet, RoundedCornerShape(KlyroUiMetrics.controlCorner)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(icon), contentDescription = null,
                    tint = colors.muted, modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
            }
            Column {
                Text(title, color = colors.foreground,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall)
                Text(subtitle, color = colors.muted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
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
