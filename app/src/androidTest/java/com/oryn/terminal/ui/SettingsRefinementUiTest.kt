package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroHealthReport
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalLayoutApi::class)
class SettingsRefinementUiTest {
    @get:Rule val ui = createComposeRule()

    @Composable private fun Fixture(
        initialSection: String,
        fontSize: Float = 13.5f,
        themeMode: String = "light",
        onThemeModeChange: (String) -> Unit = {},
        onFontChange: (Float) -> Unit = {},
        report: String = "Fixture report",
        healthPhase: KlyroHealthReport.Phase = KlyroHealthReport.Phase.UNCHECKED,
        lastEnvironmentCheck: KlyroHealthReport.Check? = null,
        onRecheckEnvironment: () -> Unit = {},
        onDismiss: () -> Unit = {},
        fromHome: Boolean = false,
        onSharedStorage: (() -> Boolean)? = null,
        onChooseFolder: () -> Boolean = { true },
        onImportFile: () -> Boolean = { true }
    ) {
        KlyroSettingsSheet(
            initialSection = initialSection, themeMode = themeMode, onThemeModeChange = onThemeModeChange,
            accentId = "cyan", onAccentIdChange = {}, fontSizeSp = fontSize,
            fontFamilyId = "system", onFontFamilyChange = {}, onFontChange = onFontChange,
            onResetFont = {}, onResetModifiers = {}, activeModifiers = emptySet(),
            onSetupStorage = onChooseFolder, onSetupSharedStorage = onSharedStorage, onImportStorageFolder = { true }, onImportFile = onImportFile, onExportFile = { true },
            diagnosticReport = report, healthPhase = healthPhase, lastEnvironmentCheck = lastEnvironmentCheck,
            onRecheckEnvironment = onRecheckEnvironment, onCopyDiagnostic = {},
            onShareDiagnostic = {}, onDismiss = onDismiss, fromHome = fromHome
        )
    }

    @Test fun privacyExplainsSharedStorageAndOffersAWorkingFileSettingsRoute() {
        var closes = 0
        ui.setContent { MaterialTheme { Fixture("privacy", onDismiss = { closes++ }) } }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.onNodeWithText(context.getString(R.string.settings_privacy_storage))
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.settings_privacy_files))
            .performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        ui.onNodeWithTag("klyro-settings-heading")
            .assertTextEquals(context.getString(R.string.settings_route_files))
        ui.runOnIdle { assertEquals(0, closes) }
    }

    @Test fun refusedStorageActionsKeepSettingsOpenAndAcceptedActionDismissesOnce() {
        var imports = 0
        var shared = 0
        var closes = 0
        val visible = mutableStateOf(true)
        ui.setContent { MaterialTheme {
            if (visible.value) Fixture(
                "files",
                onImportFile = { ++imports == 2 },
                onSharedStorage = { shared++; false },
                onDismiss = { closes++; visible.value = false }
            )
        } }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val direct = context.getString(com.oryn.terminal.R.string.shared_storage_title)
        val file = context.getString(com.oryn.terminal.R.string.klyro_import_label)
        ui.onNodeWithText(direct).performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText(file).performScrollTo().assertIsDisplayed().performClick()
        ui.runOnIdle {
            assertEquals(1, shared)
            assertEquals(1, imports)
            assertEquals(0, closes)
        }
        ui.onNodeWithText(file).assertIsDisplayed().performClick()
        ui.runOnIdle {
            assertEquals(2, imports)
            assertEquals(1, closes)
        }
    }

    @Test fun largeTextThemeChoicesStackAndRemainClickable() {
        var chosen = ""
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme {
                    Box(Modifier.width(280.dp)) {
                        KlyroSettingsChoiceGrid(columns = 3) {
                            listOf("system", "light", "dark").forEach { mode ->
                                KlyroThemePreviewCard(mode, mode, false, "cyan",
                                    modifier = Modifier.weight(1f), onClick = { chosen = mode })
                            }
                        }
                    }
                }
            }
        }
        val first = ui.onNodeWithTag("theme-preview-system").fetchSemanticsNode().boundsInRoot
        val second = ui.onNodeWithTag("theme-preview-light").fetchSemanticsNode().boundsInRoot
        assertTrue(second.top >= first.bottom)
        ui.onNodeWithTag("theme-preview-dark").assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals("dark", chosen) }
        assertEquals(0, ui.onAllNodesWithText("› _").fetchSemanticsNodes().size)
    }

    @Test fun scopedAndDirectStorageActionsStaySeparate() {
        var scoped = 0
        var direct = 0
        ui.setContent { MaterialTheme {
            Fixture("files", onSharedStorage = { direct++; true }, onChooseFolder = { scoped++; true })
        } }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val intent = com.oryn.terminal.termux.KlyroSharedStorage.manageAccessIntent(context)
            assertEquals(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, intent.action)
            assertEquals("package", intent.data?.scheme)
            assertEquals(context.packageName, intent.data?.schemeSpecificPart)
        }
        ui.onNodeWithText(context.getString(com.oryn.terminal.R.string.shared_storage_title))
            .performScrollTo().assertIsDisplayed().performClick()
        ui.runOnIdle {
            assertEquals(1, direct)
            assertEquals(0, scoped)
        }
    }

    @Test fun longSettingsPageExpandsAndCollapsesInPlace() {
        var dismissals = 0
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.65f)) {
                MaterialTheme { Fixture("appearance", fromHome = true, onDismiss = { dismissals++ }) }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val expand = ui.onNodeWithContentDescription(context.getString(R.string.settings_sheet_expand))
        val collapse = ui.onNodeWithContentDescription(context.getString(R.string.settings_sheet_collapse))
        val content = ui.onNodeWithTag("klyro-settings-content")
        val heading = ui.onNodeWithTag("klyro-settings-heading")
        fun sheetHeight() = content.getUnclippedBoundsInRoot().let { it.bottom - it.top }
        val compact = sheetHeight()
        ui.onNodeWithTag("klyro-settings-resize").assertDoesNotExist()
        ui.onNodeWithTag("klyro-settings-handle").assertHasClickAction()
        expand.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performTouchInput { click() }
        collapse.assertIsDisplayed()
        heading.assertTextEquals("Appearance").assertIsDisplayed()
        assertTrue(sheetHeight() > compact + 36.dp)
        collapse.performClick()
        expand.assertIsDisplayed()
        heading.assertTextEquals("Appearance").assertIsDisplayed()
        assertTrue(sheetHeight() <= compact + 1.dp)
        ui.runOnIdle { assertEquals(0, dismissals) }
    }

    @Test fun folderLoadingFailureEmptyAndConnectedAreDistinct() {
        val count = mutableStateOf(-1)
        ui.setContent { MaterialTheme { KlyroFolderAccessSummary(count.value) } }
        ui.onNodeWithText("Checking connected folders…").assertIsDisplayed()
        ui.onNodeWithText("No folder connected").assertDoesNotExist()
        ui.runOnIdle { count.value = -2 }
        ui.onNodeWithText("Folders unavailable; reconnect and retry").assertIsDisplayed()
        ui.onNodeWithText("No folder connected").assertDoesNotExist()
        ui.runOnIdle { count.value = 0 }
        ui.onNodeWithText("No folder connected").assertIsDisplayed()
        ui.runOnIdle { count.value = 1 }
        ui.onNodeWithText("1 folder connected").assertIsDisplayed()
    }

    @Test fun fontPresetUsesExistingChangeCallbackAndSelectedState() {
        val size = mutableStateOf(13.5f)
        ui.setContent {
            MaterialTheme { Fixture("appearance", fontSize = size.value, onFontChange = { size.value = it }) }
        }
        ui.onNodeWithContentDescription("Font size 16 sp").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Font size 16 sp").assertIsSelected()
        ui.runOnIdle { assertEquals(16f, size.value) }
    }

    @Test fun fontSizePresetsStackAtLargeTextScale() {
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme { Fixture("appearance", fontSize = 13.5f) }
            }
        }
        val bounds = listOf("12 sp", "13.5 sp", "16 sp").map { label ->
            ui.onNodeWithContentDescription("Font size $label")
                .performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        assertTrue(bounds[1].top >= bounds[0].bottom)
        assertTrue(bounds[2].top >= bounds[1].bottom)
    }

    @Test fun settingsCategoryButtonExposesTitleAndSubtitle() {
        ui.setContent { MaterialTheme { Fixture("home") } }
        val tile = ui.onNodeWithText("Appearance")
        tile.assertIsDisplayed().assertHasClickAction()
        val labels = tile.fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertTrue(labels.contains("Appearance"))
        assertTrue(labels.contains("Themes & type"))
    }

    @Test fun appUpdatesRowIsAFullWidthAccessibleSettingsAction() {
        ui.setContent { MaterialTheme { Fixture("home") } }
        val row = ui.onNodeWithText("App updates").performScrollTo()
            .assertIsDisplayed().assertHasClickAction()
        assertTrue("Update destination must keep a 48 dp touch target",
            row.fetchSemanticsNode().boundsInRoot.height >= with(ui.density) { 48.dp.toPx() })
        ui.onNodeWithText("Check and install Klyro updates").assertIsDisplayed()
    }

    @Test fun foldedMonochromeChoicesKeepExistingThemesAndCurrentValue() {
        val mode = mutableStateOf("light")
        ui.setContent {
            MaterialTheme {
                Fixture("appearance", themeMode = mode.value, onThemeModeChange = { mode.value = it })
            }
        }
        ui.onNodeWithTag("theme-preview-mono-black").assertDoesNotExist()
        ui.onNodeWithContentDescription("Monochrome themes").performScrollTo().performClick()
        ui.onNodeWithTag("theme-preview-mono-black").performScrollTo().performClick()
        ui.onNodeWithTag("theme-preview-mono-black").assertIsSelected()
        ui.runOnIdle { assertEquals("mono-black", mode.value) }
        ui.onNodeWithContentDescription("Monochrome themes").performScrollTo().performClick()
        ui.onNodeWithTag("theme-preview-mono-black").assertDoesNotExist()
        ui.onNodeWithText("Monochrome · OLED").assertIsDisplayed()
        ui.onNodeWithContentDescription("Choose custom accent").assertDoesNotExist()
    }

    @Test fun accentTargetsKeepTheirSizeInNarrowAppearance() {
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density * 2f, 1f)) {
                MaterialTheme { Fixture("appearance") }
            }
        }
        ui.onNodeWithText("Custom").performScrollTo().assertIsDisplayed()
        for (label in listOf("Electric blue accent", "Cyan accent", "Coral accent", "Orchid accent", "Choose custom accent")) {
            ui.onNodeWithContentDescription(label).performScrollTo()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test fun primaryThemesRemainInlineAtNormalPhoneWidth() {
        ui.setContent {
            val density = LocalDensity.current
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalDensity provides Density(density.density * maxWidth.value / 393f, 1f)) {
                    MaterialTheme { Fixture("appearance") }
                }
            }
        }
        val system = ui.onNodeWithTag("theme-preview-system").fetchSemanticsNode().boundsInRoot
        val light = ui.onNodeWithTag("theme-preview-light").fetchSemanticsNode().boundsInRoot
        val dark = ui.onNodeWithTag("theme-preview-dark").fetchSemanticsNode().boundsInRoot
        assertEquals(system.top, light.top, .5f)
        assertEquals(system.top, dark.top, .5f)
        assertTrue(system.right <= light.left)
    }

    @Test fun fontSizeLabelAndValueShareTheSameRow() {
        ui.setContent { MaterialTheme { Fixture("appearance", fontSize = 14f) } }
        ui.onNodeWithText("Font size").performScrollTo()
        val label = ui.onNodeWithText("Font size").fetchSemanticsNode().boundsInRoot
        val value = ui.onNodeWithText("14 sp").fetchSemanticsNode().boundsInRoot
        assertTrue("Font size and value must align vertically",
            kotlin.math.abs(label.center.y - value.center.y) < 2f)
        assertTrue("The value must follow the label", value.left >= label.right)
    }

    @Test fun enlargedTextFontSizeHeaderStacksWithoutLosingControls() {
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density * 2f, 2f)) {
                MaterialTheme { Fixture("appearance", fontSize = 14f) }
            }
        }
        ui.onNodeWithText("Font size").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("14 sp").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Reset").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val label = ui.onNodeWithText("Font size").getUnclippedBoundsInRoot()
        val value = ui.onNodeWithText("14 sp").getUnclippedBoundsInRoot()
        assertTrue("The label must retain measurable width", label.right > label.left)
        assertTrue("Large text must stack the value below its label", value.top >= label.bottom)
    }

    @Test fun homeAppearanceSurfacesMascotAndIllustrationWithoutTerminalControls() {
        ui.setContent { MaterialTheme { Fixture("appearance", fromHome = true) } }
        ui.onNodeWithText("Home illustration").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Home mascot").performScrollTo().assertIsDisplayed()
        ui.onNodeWithTag("terminal-theme-picker").assertDoesNotExist()
        ui.onNodeWithText("Font size").assertDoesNotExist()
        ui.onNodeWithText("Terminal controls").assertDoesNotExist()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.onNodeWithText(context.getString(R.string.appearance_advanced)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.launcher_icon_page)).performScrollTo().assertIsDisplayed()
    }

    @Test fun launcherIconGalleryHasItsOwnPageAndBackReturnsToAppearance() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = context.getString(R.string.launcher_icon_page)
        val advanced = context.getString(R.string.appearance_advanced)
        val fromHome = mutableStateOf(false)
        ui.setContent { MaterialTheme { Fixture("appearance", fromHome = fromHome.value) } }
        ui.onNodeWithText("Terminal controls").assertDoesNotExist()
        ui.onNodeWithText(advanced).performScrollTo().performClick()
        ui.onNodeWithText("Terminal controls").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Compact key bar").performScrollTo().assertIsDisplayed().assertHasClickAction()
        ui.onNodeWithTag("launcher-choice-ribbon").assertDoesNotExist()
        ui.onNodeWithText(title).performScrollTo().performClick()
        ui.onNodeWithTag("klyro-settings-heading").assertTextEquals(title).assertIsDisplayed()
        ui.onNodeWithText("App theme").assertDoesNotExist()
        ui.onNodeWithTag("launcher-choice-b").performScrollTo().assertIsDisplayed().assertHasClickAction()
        ui.onNodeWithTag("launcher-choice-ribbon").performScrollTo().assertIsDisplayed().assertHasClickAction()
        ui.onNodeWithTag("launcher-choice-a").performScrollTo().assertIsDisplayed().assertHasClickAction()
        ui.onNodeWithContentDescription(context.getString(R.string.launcher_icon_back_to_appearance))
            .assertWidthIsAtLeast(48.dp).performClick()
        ui.onNodeWithTag("klyro-settings-heading").assertTextEquals("Appearance").assertIsDisplayed()
        ui.onNodeWithTag("launcher-choice-ribbon").assertDoesNotExist()
        ui.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        ui.runOnIdle { fromHome.value = true }
        ui.onNodeWithText(advanced).assertDoesNotExist()
        ui.onNodeWithText("Terminal controls").assertDoesNotExist()
        assertEquals(1, ui.onAllNodesWithText(title).fetchSemanticsNodes().size)
        ui.onNodeWithText(title).performScrollTo().performClick()
        ui.onNodeWithTag("klyro-settings-heading").assertTextEquals(title).assertIsDisplayed()
    }

    @Test fun launcherIconAppliesOnceAndReportsOnlyVerifiedSuccess() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val before = KlyroBrandChoice.confirmedSelection(context) ?: KlyroBrandChoice.DEFAULT
        val ribbonMono = KlyroBrandChoice.monochrome(KlyroBrandChoice.RIBBON)
        val choice = if (before == ribbonMono) KlyroBrandChoice.monochrome(KlyroBrandChoice.ALTERNATIVE) else ribbonMono
        val selected = ui.onNodeWithTag("launcher-choice-$choice")
        val status = ui.onNodeWithText(context.getString(R.string.launcher_icon_changed))
        try {
            ui.setContent { MaterialTheme { Fixture("launcher-icons") } }
            val original = ui.onNodeWithTag("launcher-choice-$before")
            ui.waitUntil(5_000) {
                original.fetchSemanticsNode().config.getOrElse(SemanticsProperties.Selected) { false }
            }
            status.assertDoesNotExist()
            original.performClick()
            status.assertDoesNotExist()
            selected.performScrollTo().assertIsNotSelected().performClick()
            ui.waitUntil(5_000) { KlyroBrandChoice.confirmedSelection(context) == choice }
            status.performScrollTo().assertIsDisplayed()
            selected.performScrollTo().assertIsSelected().performClick()
            status.assertExists()
            ui.onNodeWithTag("launcher-icon-confirmation").assertDoesNotExist()
        } finally {
            assertTrue(KlyroBrandChoice.select(context, before))
        }
    }

    @Test fun ribbonGalleryWinkOccursOnlyOnceAndRespectsReducedMotion() {
        val event = mutableStateOf(0)
        val motion = mutableStateOf(true)
        ui.mainClock.autoAdvance = false
        ui.setContent {
            MaterialTheme {
                KlyroLauncherIconGallery(
                    selectedBrand = KlyroBrandChoice.RIBBON, brandReady = true, enabled = true,
                    checking = false, updating = false, failed = false, changed = false,
                    ribbonWinkEvent = event.value, motionEnabled = motion.value,
                    onRetry = {}, onChoose = {}
                )
            }
        }
        val wink = ui.onNodeWithTag("launcher-ribbon-wink", useUnmergedTree = true)
        ui.onNodeWithTag("launcher-choice-ribbon").assertIsSelected()
        wink.assertDoesNotExist()
        ui.runOnIdle { event.value = 1 }
        ui.mainClock.advanceTimeBy(180)
        wink.assertIsDisplayed()
        ui.onNodeWithTag("launcher-choice-ribbon").assertIsSelected()
        ui.mainClock.advanceTimeBy(600)
        wink.assertDoesNotExist()
        ui.runOnIdle { motion.value = false; event.value = 2 }
        ui.mainClock.advanceTimeBy(180)
        wink.assertDoesNotExist()
        ui.runOnIdle { motion.value = true }
        ui.mainClock.advanceTimeBy(180)
        wink.assertDoesNotExist()
    }

    @Test fun labelledBackReturnsToRootAndCloseDismissesExactlyOnce() {
        var closes = 0
        val visible = mutableStateOf(true)
        ui.setContent {
            MaterialTheme { if (visible.value) Fixture("home", onDismiss = { closes++; visible.value = false }) }
        }
        ui.onNodeWithText("Appearance").performClick()
        ui.onNodeWithText("App theme").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back to Settings").performClick()
        ui.onNodeWithText("Appearance").assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()
        ui.runOnIdle { assertEquals(1, closes) }
        ui.onNodeWithTag("klyro-modal-sheet").assertDoesNotExist()
    }

    @Test fun diagnosticsLeadsWithReadinessAndDoesNotHideReportActionsPermanently() {
        val report = "KLYRO HEALTH SNAPSHOT\nEnvironment check: READY"
        ui.setContent { MaterialTheme {
            Fixture("diagnostics", report = report, healthPhase = KlyroHealthReport.Phase.READY)
        } }
        ui.onNodeWithTag("klyro-settings-heading").assertIsDisplayed()
        ui.onNodeWithText("Environment ready").assertIsDisplayed()
        ui.onNodeWithText("Recheck environment").assertIsDisplayed()
        ui.onNodeWithText("Copy").assertDoesNotExist()
        ui.onNodeWithText("Diagnostic report").performScrollTo().performClick()
        ui.onNodeWithText("Copy").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Share").assertIsDisplayed()
        ui.onNodeWithText("Diagnostic report").performScrollTo().performClick()
        ui.onNodeWithText("Copy").assertDoesNotExist()
        ui.onNodeWithTag("klyro-settings-heading").assertIsDisplayed()
    }

    @Test fun diagnosticRecheckIsUnavailableUntilTheRuntimeCanBeProbedAndReportsCompletion() {
        val phase = mutableStateOf(KlyroHealthReport.Phase.MISSING)
        val check = mutableStateOf<KlyroHealthReport.Check?>(null)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var checksStarted = 0
        ui.setContent { MaterialTheme {
            Fixture("diagnostics", healthPhase = phase.value, lastEnvironmentCheck = check.value,
                onRecheckEnvironment = {
                    checksStarted++
                    phase.value = KlyroHealthReport.Phase.CHECKING
                })
        } }
        val action = ui.onNodeWithTag("diagnostics-recheck")
        ui.onNodeWithText(context.getString(R.string.health_setup_missing)).assertIsDisplayed()
        action.assertIsNotEnabled()
        ui.runOnIdle { phase.value = KlyroHealthReport.Phase.INSTALLING }
        action.assertIsNotEnabled()
        ui.runOnIdle { phase.value = KlyroHealthReport.Phase.UNCHECKED }
        action.assertIsEnabled().performClick()
        action.assertIsNotEnabled()
        ui.runOnIdle {
            assertEquals(1, checksStarted)
            check.value = KlyroHealthReport.Check.failed(1_000L)
            phase.value = KlyroHealthReport.Phase.PROBE_FAILED
        }
        action.assertIsEnabled()
        ui.onNodeWithText(context.getString(R.string.health_probe_failed)).assertIsDisplayed()
        val timestamp = context.getString(R.string.health_last_check, "").trim()
        ui.onNodeWithText(timestamp, substring = true).assertIsDisplayed()
    }

    @Test fun captureDiagnosticActionHierarchy() {
        val dark = mutableStateOf(false)
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(dark.value, "cyan")) {
                    Fixture("diagnostics", report = "KLYRO HEALTH SNAPSHOT\nEnvironment check: READY",
                        healthPhase = KlyroHealthReport.Phase.READY)
                }
            }
        }
        fun capture(theme: String) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val automation = instrumentation.uiAutomation
            automation.waitForIdle(500, 5_000)
            val bitmap = checkNotNull(automation.takeScreenshot())
            try {
                instrumentation.targetContext.openFileOutput("settings-$theme.png", android.content.Context.MODE_PRIVATE).use {
                    check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally {
                bitmap.recycle()
            }
        }
        ui.onNodeWithText("Diagnostic report").assertIsDisplayed()
        capture("light")
        ui.runOnIdle { dark.value = true }
        ui.onNodeWithText("Diagnostic report").performClick()
        ui.onNodeWithText("Copy").performScrollTo().assertIsDisplayed()
        capture("dark")
    }

    @Test fun updateCheckHasNoDuplicateActionOnceItIsRunning() {
        val checking = mutableStateOf(false)
        var calls = 0
        ui.setContent { MaterialTheme {
            KlyroUpdateCenter(
                installedVersion = "1.0", channel = com.oryn.terminal.updates.UpdateChannel.STABLE,
                result = null, checking = checking.value, downloading = false, verifying = false, installing = false,
                progress = 0f, lastChecked = null, downloaded = false, error = null, installMessage = null,
                stale = false, onChannel = {}, onRefresh = { calls++; checking.value = true },
                onCancel = {}, onAction = {}
            )
        } }
        ui.onNodeWithText("Check for updates").assertIsDisplayed().performClick()
        ui.onNodeWithText("Checking for updates…").assertIsDisplayed()
        ui.onNodeWithText("Check for updates").assertDoesNotExist()
        ui.onNodeWithText("Recheck available version").assertDoesNotExist()
        ui.runOnIdle { assertEquals(1, calls) }
    }

    @Test fun keyboardSettingsKeepModifierAndAdaptiveLayoutControls() {
        ui.setContent { MaterialTheme { Fixture("keyboard") } }
        ui.onNodeWithText("All modifiers released").assertIsDisplayed()
        ui.onNodeWithText("Adaptive header").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Adaptive toolbar").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Session drawer").performScrollTo().assertIsDisplayed()
    }

    @Test fun aboutSectionKeepsBuildAndLicenseEntriesVisible() {
        ui.setContent { MaterialTheme { Fixture("about") } }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.onNodeWithText(context.getString(R.string.app_name)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Termux TerminalView / TerminalSession").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("JetBrains Mono licence").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Hugeicons licence").performScrollTo().assertIsDisplayed()
    }
}
