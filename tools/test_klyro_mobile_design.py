"""Adversarial Compose UI architecture checks (not a substitute for device screenshots)."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/oryn/terminal/ui"
APP = ROOT / "app/src/main/java/com/oryn/terminal"


def src(path):
    return Path(path).read_text(encoding="utf-8")


class KlyroMobileDesignAudit(unittest.TestCase):
    def test_one_settings_information_architecture_across_build_types(self):
        settings = read_settings_sources(UI)
        gradle = src(ROOT / "app/build.gradle.kts")
        self.assertNotIn("KlyroExperimentalBento(", settings)
        self.assertNotIn("klyro_experimental_bento", gradle)
        self.assertFalse((UI / "KlyroExperimentalBento.kt").exists())
        self.assertIn('"appearance" -> {', settings)
        for section in ("keyboard", "files", "privacy"):
            self.assertIn('"' + section + '" -> Klyro' + section.title() + 'SettingsSection(', settings)
        self.assertIn('"diagnostics" -> KlyroDiagnosticsSettingsSection(', settings)
        self.assertIn('"about" -> KlyroAboutSettingsSection(', settings)
        self.assertNotIn("SettingsTile(", settings)

    def test_terminal_font_switcher_shows_one_live_specimen(self):
        settings = read_settings_sources(UI)
        typography = settings.split('KlyroAppearanceGroup("Terminal text")', 1)[1].split(
            'KlyroAppearanceGroup("Launcher icon")', 1)[0]
        self.assertIn("SingleChoiceSegmentedButtonRow(", typography)
        self.assertIn("selected = selectedFont == option.id", typography)
        self.assertIn("contentDescription = option.label", typography)
        self.assertIn("FontFamily(KlyroTerminalFonts.load(context, selectedFont))", typography)
        self.assertEqual(typography.count('"0O 1l"'), 1)
        self.assertIn("fontFamily = previewFont", typography)
        self.assertIn('fontFeatureSettings = "tnum"', typography)
        self.assertIn("val fontSizeLabel = displayedFontSize.toInt().toString()", typography)
        self.assertIn("onClick = onResetFont", typography)
        self.assertIn("onFontFamilyChange(option.id)", typography)
        self.assertIn("onFontChange(KlyroTerminalFonts.normalizeSize(it))", typography)
        self.assertNotIn("Terminal text preview", typography)
        self.assertNotIn('Text("Terminal font"', typography)

    def test_slider_thumb_is_solid_without_losing_feedback(self):
        thumb = src(UI / "KlyroUiComponents.kt").split("internal fun KlyroThinSlider(", 1)[1].split("track =", 1)[0]
        self.assertNotIn("Modifier.size(8.dp).background(colors.chrome, CircleShape)", thumb)
        self.assertIn(".background(colors.foreground, CircleShape)", thumb)
        self.assertIn("valueLabel != null && (dragging || pressed || focused)", thumb)
        self.assertIn("scaleX = thumbScale", thumb)

    def test_typography_controls_use_slider_not_oversized_steppers(self):
        settings = read_settings_sources(UI)
        self.assertIn("KlyroThinSlider(", settings)
        self.assertIn("valueRange = KlyroTerminalFonts.MIN_SIZE.toFloat()..KlyroTerminalFonts.MAX_SIZE.toFloat()", settings)
        self.assertIn("steps = KlyroTerminalFonts.MAX_SIZE - KlyroTerminalFonts.MIN_SIZE - 1", settings)
        shared = src(UI / "KlyroUiComponents.kt")
        self.assertIn("SliderDefaults.colors(", shared)
        self.assertIn("thumb = {", shared)
        self.assertIn("KlyroUiMetrics.iosSliderTrack", shared)
        self.assertNotIn('Text("A−")', settings)
        self.assertNotIn('Text("A+")', settings)
        self.assertIn("KlyroAccentSwatch(", settings)
        swatch = src(UI / "KlyroAccentSwatch.kt")
        self.assertIn("KlyroUiMetrics.accentSwatch", swatch)
        self.assertIn("Role.RadioButton", swatch)
        self.assertIn("Role.RadioButton", settings)

    def test_workspaces_use_compact_left_aligned_rows_with_contextual_actions(self):
        sheet = src(UI / "KlyroWorkspaceSheet.kt")
        self.assertIn("KlyroUiMetrics.workspaceRow", sheet)
        self.assertIn("KlyroUiMetrics.minTouch", sheet)
        self.assertIn("textAlign = TextAlign.Start", sheet)
        self.assertNotIn("DropdownMenu(", sheet)
        self.assertIn("hugeicons_folder_01", sheet)
        self.assertNotIn('Text("Create project")', sheet)
        self.assertIn("onDeleteProject", sheet)
        self.assertIn("onRenameProject", sheet)

    def test_responsive_sheet_geometry_and_ime(self):
        for name in ("KlyroSettingsSheet.kt", "KlyroWorkspaceSheet.kt",
                     "KlyroCommandPalette.kt"):
            content = src(UI / name)
            with self.subTest(name=name):
                self.assertIn("KlyroUiMetrics.sheetContentWidth", content)
                self.assertIn("KlyroModalTheme", content)
                self.assertIn("imePadding()", content)
                self.assertIn("LocalKlyroColors", content)

    def test_command_palette_does_not_auto_run_storage_commands(self):
        catalog = src(UI / "KlyroCommandCatalog.java")
        pane = src(UI / "TerminalPane.kt")
        self.assertIn('"termux-setup-storage", "klyro-setup-storage"', catalog)
        self.assertIn('!emulator.isAlternateBufferActive', pane)
        self.assertIn('TerminalActionPolicy.insertCommandIfCurrent(activeTabId, currentSessionId(), promptAvailable, snippet)', pane)
        self.assertIn("TerminalActionPolicy.insertCommandIfCurrent(activeTabId, currentSessionId(), promptAvailable, snippet)", pane)
        self.assertIn("val promptAvailable = session.isRunning() && activeTabId !in finishedTabIds", pane)
        self.assertNotIn('session.write("klyro-setup-storage\\n")', pane)

    def test_storage_bridge_keeps_saf_separate_from_explicit_terminal_access(self):
        manifest = src(ROOT / "app/src/main/AndroidManifest.xml")
        activity = src(APP / "MainActivity.kt")
        bridge = src(APP / "termux/KlyroStorageCommandBridge.java")
        installer = src(APP / "termux/TermuxBootstrapInstaller.java")
        self.assertIn('android.permission.MANAGE_EXTERNAL_STORAGE', manifest)
        self.assertIn('android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="28"', manifest)
        self.assertIn('android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28"', manifest)
        self.assertIn('onClick = ::requestSharedStorageAccess', activity)
        self.assertIn('settings', src(APP / "termux/KlyroSharedStorage.java").lower())
        self.assertIn('Environment.isExternalStorageManager()', src(APP / "termux/KlyroSharedStorage.java"))
        self.assertIn('if (pendingStorageRequestShared) showSharedStorageSetup = true', activity)
        self.assertIn('else if (!chooseStorageFolder()) completeStorageRequest("DENIED")', activity)
        self.assertIn('buildCommand(null, OrynPaths.TERMUX_VIRTUAL_HOME, null)', installer)
        self.assertIn("ActivityResultContracts.OpenDocumentTree()", activity)
        self.assertIn('uri, Intent.FLAG_GRANT_READ_URI_PERMISSION', activity)
        self.assertIn('completeStorageRequest("CANCELLED")', activity)
        self.assertIn('completeStorageRequest("OK")', activity)
        self.assertIn("Files.isSymbolicLink", bridge)
        self.assertIn("KlyroStorageCommandBridge.installHelper", installer)

    def test_legacy_actions_not_duplicated_in_palette_or_settings(self):
        palette = src(UI / "KlyroCommandPalette.kt")
        settings = read_settings_sources(UI)
        self.assertNotIn('"Copy output"', palette)
        self.assertNotIn('"Clear display"', palette)
        self.assertNotIn('"sessions" -> {', settings)
        self.assertNotIn("ActionTile(", settings)
        self.assertNotIn("Preview each typeface before choosing.", settings)


    def test_home_and_terminal_copy_avoid_repeated_runtime_metadata(self):
        home = src(APP / "MainActivity.kt")
        pane = src(UI / "TerminalPane.kt")
        commands = src(UI / "KlyroCommandPalette.kt")
        self.assertIn('stateLabel,', home)
        self.assertIn('homeStatus.runtimeMessage.substringAfter(', home)
        self.assertNotIn('Text("PRIVATE ENVIRONMENT"', home)
        self.assertNotIn('A standalone Android shell with its own private environment', home)
        self.assertNotIn('Text("ARM64"', pane)
        menu = src(UI / "KlyroAnchoredMenu.kt")
        self.assertIn("KlyroAnchoredMenu(", pane)
        self.assertIn("KlyroUiMetrics.menuWidth", menu)
        self.assertIn("containerColor = colors.sheet", menu)
        self.assertNotIn("DropdownMenuItem(", pane)
        self.assertIn('Built-ins insert without Enter; press Enter to run.', commands)
        self.assertIn('Recent items are not Bash history.', commands)
        self.assertNotIn('"Not available · " + entry.note', commands)
        self.assertNotIn('ModalBottomSheet(', commands)

    def test_home_workspace_route_and_settings_back_are_always_available(self):
        home = src(APP / "MainActivity.kt")
        # Workspaces must be reachable from Home before a second workspace
        # exists; otherwise the only route to "New workspace" is the terminal.
        self.assertNotIn("if (workspaces.size > 1) {", home)
        destinations = src(UI / "KlyroHomeDestinations.kt")
        self.assertIn('onWorkspaces = { showHomeWorkspaces = true }', home)
        self.assertIn('onClickLabel = "Open workspaces"', destinations)
        self.assertIn('title = "Workspaces"', destinations)

        settings = read_settings_sources(UI)
        # System Back must walk the same one-level-up path as the visible
        # Back control instead of dismissing the whole sheet.
        self.assertIn("BackHandler(enabled = canDismissSheet) { navigateBack() }",
                      settings)
        self.assertIn("KlyroSettingsBackPolicy.sectionForBack(section)", settings)

        devtools = src(UI / "KlyroDevToolsSection.kt")
        confirm = devtools.split("fun confirmArgument(", 1)[1].split(
            "fun onEntryClicked(", 1)[0]
        # Cancelling the confirmation dialog must keep the typed argument.
        self.assertNotIn('argumentInput = ""', confirm)
        dispatch = devtools.split("fun dispatch(", 1)[1].split(
            "fun requestConfirmationOrDispatch(", 1)[0]
        self.assertIn('argumentInput = ""', dispatch)

    def test_palette_quick_access_does_not_collide_with_terminal_pins(self):
        palette = src(UI / "KlyroCommandPalette.kt")
        # "Pinned" names the terminal's four executable slots. The palette's
        # eight saved commands must not reuse the same word, or users expect
        # palette pins on the terminal Pinned page.
        self.assertNotIn('Text("Pinned ${pinnedIds.size}/8")', palette)
        self.assertIn('Text("Quick access ${pinnedIds.size}/8")', palette)
        self.assertIn('"Remove ${entry.command} from quick access"', palette)
        self.assertIn('"Add ${entry.command} to quick access"', palette)
        self.assertIn('prefs.edit().remove("recent_inserts").commit()', palette)
        self.assertNotIn('"Unpin ${entry.command}"', palette)

        switch = src(UI / "KlyroKeyboardModeSwitch.kt")
        self.assertIn('if (pinnedVisible) "Pinned" else "Keys"', switch)

    def test_devtools_read_failure_offers_retry_and_home_sheet_keeps_active_session(self):
        devtools = src(UI / "KlyroDevToolsSection.kt")
        # A read failure cannot be fixed by "Clear filters"; give it its own
        # recovery action instead of a misleading one.
        self.assertIn("onRetry: () -> Unit = {}", devtools)
        self.assertIn('Text("Retry developer tools")', devtools)
        self.assertIn('title = "Developer tools unavailable"', devtools)
        self.assertIn('actionLabel = "Retry"', devtools)
        self.assertIn('onAction = onRetry', devtools)
        self.assertNotIn(
            'detail = "Clear filters, rescan Klyro\'s private runtime, or import a custom collection.",',
            devtools)

        palette = src(UI / "KlyroCommandPalette.kt")
        self.assertIn("onRetryDevTools: () -> Unit = {}", palette)
        self.assertIn("onRetry = onRetryDevTools,", palette)

        pane = src(UI / "TerminalPane.kt")
        self.assertIn("onRetryDevTools = {", pane)
        self.assertIn("devToolRevision += 1", pane)

        home = src(APP / "MainActivity.kt")
        # Home opens the same workspace sheet; passing a null active tab hid
        # the Current badge and removed "Move current session here".
        self.assertNotIn("tabWorkspaces = tabWorkspaces, activeTabId = null,", home)
        self.assertIn("tabWorkspaces = tabWorkspaces, activeTabId = activeTabId,", home)
        self.assertIn("onAssignCurrentTab = onAssignWorkspace,", home)

    def test_shared_sheet_menu_action_and_license_components_prevent_style_drift(self):
        shared = src(UI / "KlyroUiComponents.kt")
        for component in ("KlyroSheet(", "KlyroSectionHeading(",
                          "KlyroActionRow(", "KlyroMenuItem(",
                          "KlyroLicenseDialog("):
            self.assertIn(component, shared)
        self.assertEqual(shared.count("ModalBottomSheet("), 1)
        self.assertEqual(shared.count("DropdownMenuItem("), 1)
        self.assertIn("internal fun KlyroSheetTitle(", shared)
        for page, expected in (("KlyroSettingsSheet.kt", 1),
                               ("KlyroCommandPalette.kt", 1),
                               ("KlyroWorkspaceSheet.kt", 1),
                               ("KlyroSessionSheets.kt", 1)):
            self.assertEqual(src(UI / page).count("KlyroSheetTitle("),
                             expected, page)
        for name, count in (("KlyroSettingsSheet.kt", 1),
                            ("KlyroWorkspaceSheet.kt", 1),
                            ("KlyroCommandPalette.kt", 1),
                            ("KlyroSessionSheets.kt", 1)):
            page = src(UI / name)
            with self.subTest(page=name):
                self.assertEqual(page.count("KlyroSheet("), count)
                self.assertNotIn("ModalBottomSheet(", page)
        settings = read_settings_sources(UI)
        self.assertEqual(settings.count("KlyroLicenseDialog("), 3)
        self.assertIn('"licenses/home-illustrations-MIT.txt"', settings)
        self.assertNotIn("private fun SectionHeading(", settings)
        self.assertNotIn("Klyro SAF access · no Unix mount", settings)
        self.assertNotIn("Terminal settings and Android integration", settings)
        self.assertIn("KlyroActionRow(", settings)
        self.assertNotIn("SliderDefaults.colors(", settings)
        picker = src(UI / "KlyroColorPickerDialog.kt")
        self.assertEqual(picker.count("ReferencePickerSlider("), 3)  # two calls and one shared implementation
        self.assertEqual(picker.replace("ReferencePickerSlider(", "").count("Slider("), 1)
        self.assertIn("CornerRadius(size.height / 2f)", picker)
        self.assertIn("checker = true", picker)
        workspace = src(UI / "KlyroWorkspaceSheet.kt")
        self.assertNotIn("KlyroMenuItem(", workspace)
        self.assertIn('contentDescription = "Edit " + entry.displayName', workspace)
        self.assertIn('contentDescription = "Delete " + entry.displayName', workspace)
        self.assertIn('contentDescription = stringResource(R.string.workspace_session_rename, sessionName)', workspace)
        self.assertIn('Text(if (allSelected) "Deselect all" else "Select all",', workspace)
        self.assertIn('triStateToggleable(state = selectionState, role = Role.Checkbox', workspace)
        self.assertIn('else -> ToggleableState.Indeterminate', workspace)
        self.assertIn('closeReview = selectedToClose.toLongArray()', workspace)
        self.assertNotIn("editingSessions", workspace)
        self.assertIn('rememberInfiniteTransition(label = "Session editing")', workspace)
        self.assertIn("motionEnabled && renameSessionId == null && canChangeSessionMode", workspace)
        self.assertNotIn("Sessions · ", workspace)
        sessions = src(UI / "KlyroSessionSheets.kt")
        self.assertEqual(sessions.count("KlyroActionRow("), 4)
        self.assertNotIn("private fun SheetAction(", sessions)
        picker = src(UI / "KlyroColorPickerDialog.kt")
        self.assertNotIn('Text("Preview")', picker)
        self.assertIn('stringResource(R.string.accent_edit_named, favorite.label)', picker)

    def test_operational_release_gates_for_storage_clipboard_and_workspace_accessibility(self):
        activity = src(APP / "MainActivity.kt")
        terminal = src(UI / "TerminalPane.kt")
        settings = read_settings_sources(UI)
        workspace = src(UI / "KlyroWorkspaceSheet.kt")

        # One inaccessible provider may not abort remaining SAF grants.
        self.assertIn("if (imported >= 30 || scanned >= KlyroFileSafety.MAX_BATCH_ROWS", activity)
        self.assertIn("readableFolders == 0", activity)
        self.assertIn("skippedFolders++", activity)
        self.assertIn('KlyroCounts.of(skipped, "folder")} unavailable; reconnect and retry', activity)
        self.assertIn("Copy up to 30 files", settings)
        self.assertIn("Export a private file", settings)

        # The Select all action must never be a paste alias.
        self.assertIn('TerminalExtraKey("SELECT", description = "Select terminal output"', terminal)
        self.assertIn("selectTerminalOutput(expectedSelection = true)", terminal)
        self.assertIn("pasteClipboard()", terminal)
        # User can always paste irrespective of terminal transcript state.
        self.assertEqual(terminal.count('TerminalExtraKey("PASTE"'), 1)
        self.assertIn("enabled = canSelect", terminal)
        self.assertNotIn('KlyroMenuItem("Select output"', terminal)
        self.assertIn('pasteClipboard()', terminal)
        self.assertNotIn("sessionClient.setOutputObserver(observer)", terminal)

        # Selection and direct Edit/Delete are independent TalkBack targets.
        self.assertEqual(workspace.count('onClickLabel = "Select workspace "'), 1)
        self.assertIn("role = Role.RadioButton", workspace)
        self.assertIn('contentDescription = "Edit " + entry.displayName', workspace)
        self.assertIn('contentDescription = "Delete " + entry.displayName', workspace)
        self.assertIn('if (!themeMode.startsWith("mono-"))', settings)

    def test_adversarial_visual_semantics_and_screen_readability(self):
        settings = read_settings_sources(UI)
        workspace = src(UI / "KlyroWorkspaceSheet.kt")
        terminal = src(UI / "TerminalPane.kt")
        drawable = ROOT / "app/src/main/res/drawable"

        # A route restores its own body scroll without pushing fixed Back/title out of view.
        self.assertIn("sectionContentState.SaveableStateProvider(sizeKey)", settings)
        self.assertIn(".verticalScroll(scroll)", settings)
        self.assertLess(settings.index('testTag("klyro-settings-heading")'),
                        settings.index(".verticalScroll(scroll)"))
        self.assertIn("KlyroSheetTitle(settingsSectionTitle(section, showingUpdateHistory)", settings)
        self.assertIn('section == "freeze" -> R.string.settings_back_to_diagnostics', settings)
        self.assertIn("else -> R.string.settings_back_to_settings", settings)
        self.assertIn('section == "updates" && showingUpdateHistory -> R.string.updates_back', settings)
        self.assertNotIn("prominent = true", settings)
        self.assertIn('R.drawable.hugeicons_palette', settings)
        self.assertIn('R.drawable.hugeicons_keyboard', settings)
        self.assertIn('R.drawable.hugeicons_pulse_rectangle_01', settings)
        self.assertIn("KlyroThemePreviewCard(", settings)
        self.assertNotIn('Text("9 sp"', settings)
        self.assertNotIn('Text("24 sp"', settings)
        for glyph in ('"◩"', '"●"', '"○"'):
            self.assertNotIn(glyph, settings)
        self.assertNotIn('Text("Selected: " + chosen', settings)
        self.assertTrue((drawable / "hugeicons_keyboard.xml").is_file())
        keyboard = ET.parse(drawable / "hugeicons_keyboard.xml").getroot()
        self.assertEqual(keyboard.tag, "vector")
        self.assertGreaterEqual(len(keyboard.findall("path")), 3)

        # Distinct destination icons: search, workspace grid, home and gear.
        menu = terminal.split("val toolsMenu: @Composable () -> Unit =", 1)[1].split(
            "\n    Column(", 1
        )[0]
        for label, icon in (("Command Palette", "search_01"),
                            ("Workspaces", "grid2x2"),
                            ("Settings", "settings_01"),
                            ("Home", "home_03")):
            self.assertIn('KlyroMenuItem("' + label +
                          '", R.drawable.hugeicons_' + icon, menu)
        self.assertNotIn(
            'KlyroMenuItem("Home", R.drawable.hugeicons_terminal)', menu)

        # Icon-only CTAs have TalkBack names and explicit interaction states.
        self.assertNotIn("Text(label, fontSize = KlyroUiMetrics.shortcutCaption", terminal)
        self.assertIn("ShortcutState.HOLD", terminal)
        self.assertIn("stateDescription = spokenState", terminal)
        self.assertIn('KlyroShortcutTone.SELECT -> "Selection available"', terminal)
        self.assertIn('TerminalExtraKey("CLEAR"', terminal)
        self.assertNotIn('KlyroMenuItem("Select output"', terminal)
        self.assertEqual(terminal.count('TerminalExtraKey("PASTE"'), 1)
        self.assertIn('pasteClipboard()', terminal)
        self.assertNotIn('sessionClient.setOutputObserver(observer)', terminal)
        self.assertNotIn(' · Selected', workspace)
        self.assertIn('textAlign = TextAlign.Start', workspace)
        self.assertIn('Text("Sessions"', workspace)
        self.assertNotIn('"Sessions (" + projectTabs.size', workspace)

    def test_hugeicons_assets_are_vectorized_and_ui_actions_use_real_icons(self):
        drawable = ROOT / "app/src/main/res/drawable"
        names = (
            "colors", "keyboard", "folder_01", "shield_01",
            "download_01", "upload_01", "chevron_right",
            "more_vertical", "pen_01", "trash", "plus_sign", "arrow_left_01",
            "arrow_up_right_01", "cancel_circle", "terminal",
            "palette", "pulse_rectangle_01", "home_03", "grid2x2",
            "contrast", "moon_01", "file_01", "search_01",
            "checkmark_circle_01",
        )
        ns = "{http://schemas.android.com/apk/res/android}"
        for name in names:
            with self.subTest(icon=name):
                path = drawable / ("hugeicons_" + name + ".xml")
                self.assertTrue(path.is_file(), str(path))
                vector = ET.parse(path).getroot()
                self.assertEqual(vector.tag, "vector")
                paths = vector.findall("path")
                self.assertGreaterEqual(len(paths), 1)
                self.assertTrue(all(p.get(ns + "pathData") for p in paths))

        settings = read_settings_sources(UI)
        self.assertIn("internal fun SettingsRowLink(", settings)
        self.assertIn("icon: Int,", settings)
        self.assertIn("Icon(painterResource(icon)", src(UI / "KlyroUiComponents.kt"))
        for token in ('"⌨"', '"▣"', '"◇"', 'glyph = "↓"', 'glyph = "↑"'):
            self.assertNotIn(token, settings)
        self.assertNotIn('Text("‹  Settings")', settings)
        self.assertIn("hugeicons_arrow_left_01", settings)
        self.assertIn("hugeicons-MIT.txt", settings)
        self.assertTrue((ROOT / "app/src/main/assets/licenses/hugeicons-MIT.txt").is_file())

        workspaces = src(UI / "KlyroWorkspaceSheet.kt")
        self.assertIn("R.drawable.hugeicons_pen_01", workspaces)
        self.assertIn("R.drawable.hugeicons_trash", workspaces)
        self.assertIn("R.drawable.hugeicons_pen_01", workspaces)
        self.assertIn("R.drawable.hugeicons_trash", workspaces)
        self.assertNotIn('leadingIcon = { Text(', workspaces)
        self.assertNotIn('Text("+ New")', workspaces)

        sessions = src(UI / "KlyroSessionSheets.kt")
        self.assertIn("R.drawable.hugeicons_plus_sign", sessions)
        self.assertIn("R.drawable.hugeicons_cancel_circle", sessions)
        self.assertNotIn('SheetAction("×"', sessions)
        self.assertNotIn('Text("←")', sessions)

        pane = src(UI / "TerminalPane.kt")
        menu = pane.split("val toolsMenu: @Composable () -> Unit =", 1)[1].split(
            "\n    Column(", 1
        )[0]
        # Page switching is a visible labelled control in the tab strip, not a
        # hidden overflow item plus a non-interactive dot row.
        self.assertNotIn('"Show pinned commands" else "Show terminal keys"', menu)
        self.assertNotIn("KlyroKeyboardModeSwitch(", pane)
        switch = src(UI / "KlyroKeyboardModeSwitch.kt")
        self.assertIn("role = Role.Tab", switch)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", switch)
        # .selectable() has incompatible overloads in this Compose version;
        # .clickable(role = Role.Tab) is the accessible equivalent.
        if ".clickable(" in switch:
            self.assertIn("role = Role.Tab", switch)
        self.assertNotIn('KlyroMenuItem("Manage active session"', menu)
        self.assertIn("activeSession != null", menu)
        self.assertNotIn('KlyroMenuItem("Paste clipboard"', menu)
        self.assertIn('enabled = canSendKeys && clipboardAvailable && pendingMultilinePaste == null', pane)
        shared = src(UI / "KlyroUiComponents.kt")
        self.assertEqual(shared.count("DropdownMenuItem("), 1)
        self.assertIn("leadingIcon =", shared)
        devtools = src(UI / "KlyroDevToolsSection.kt")
        self.assertIn("KlyroUiMetrics.minTouch", devtools)
        self.assertIn("Role.Button", devtools)
        self.assertIn("contentDescription", devtools)
        self.assertIn("KlyroUiMetrics.controlCorner", devtools)
        self.assertIn("R.drawable.hugeicons_more_vertical", menu)
        self.assertNotIn('Text("+", fontSize', pane)
        palette = src(UI / "KlyroCommandPalette.kt")
        self.assertIn("R.drawable.hugeicons_terminal", palette)
        self.assertNotIn('Text(">_"', palette)

if __name__ == "__main__":
    unittest.main()
