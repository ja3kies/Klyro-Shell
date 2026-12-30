"""Cross-surface adversarial UX checks. Not a substitute for physical device QA."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/oryn/terminal"
UI = APP / "ui"
READ = lambda path: path.read_text(encoding="utf-8")


class KlyroCrossSurfaceUxAudit(unittest.TestCase):
    def test_home_uses_launcher_identity_and_plugins_have_system_back(self):
        home = READ(APP / "MainActivity.kt")
        plugins = READ(UI / "KlyroPluginsPage.kt")
        self.assertNotIn('ic_klyro_launcher_foreground', home)
        self.assertIn("HomeSessionSurface(", home)
        self.assertIn('hugeicons_puzzle', READ(UI / "KlyroHomeDestinations.kt"))
        self.assertIn('rememberSaveable { mutableStateOf(false) }', home)
        self.assertIn("KlyroInstallablePluginsPage(", home)
        catalog = READ(UI / "KlyroInstallablePluginsPage.kt")
        self.assertIn('BackHandler { if (!busy)', catalog)
        self.assertNotIn('KlyroPluginsPage(', catalog)
        self.assertIn('Text("Manage command packs")', READ(UI / "KlyroCommandPalette.kt"))
        self.assertIn("BackHandler {", plugins)
        self.assertIn("pendingImport != null || pendingImportUri != null -> {", plugins)
        self.assertIn("var pendingImportUri by rememberSaveable", plugins)
        self.assertIn("removeId != null -> { removeId = null; confirmedRemovalId = null; error = null }", plugins)
        self.assertIn("var confirmedRemovalId by rememberSaveable", plugins)
        self.assertIn("else -> onBack()", plugins)
        self.assertIn('var page by rememberSaveable', plugins)

    def test_plugins_confirm_import_and_protect_against_unsafe_commands(self):
        plugins = READ(UI / "KlyroPluginsPage.kt")
        manager = READ(APP / "plugins/KlyroPluginManager.kt")
        palette = READ(UI / "KlyroCommandPalette.kt")
        self.assertIn("manager.previewManifest(Uri.parse(selectedUri))", plugins)
        self.assertIn("withContext(Dispatchers.IO)", plugins)
        self.assertIn("manager.installPreview(record)", plugins)
        self.assertIn("pendingImport?.let", plugins)
        self.assertIn('Text("Install")', plugins)
        self.assertIn("distinctBy { it.label to it.insert }", manager)
        self.assertIn("readOnlyCommands.contains(value)", manager)
        self.assertIn("safePackageSearch.matches(value)", manager)
        self.assertIn('"git diff --stat"', manager)
        self.assertNotIn('value.startsWith("$it ")', manager)
        self.assertIn("KlyroPluginManager.safeInsertion(command.insert)", palette)
        self.assertIn("!emulator.isAlternateBufferActive", READ(UI / "TerminalPane.kt"))
        self.assertIn("val promptAvailable = session.isRunning() && activeTabId !in finishedTabIds", READ(UI / "TerminalPane.kt"))

    def test_plugins_and_settings_screen_reader_navigation(self):
        plugins = READ(UI / "KlyroPluginsPage.kt")
        components = READ(UI / "KlyroUiComponents.kt")
        palette = READ(UI / "KlyroCommandPalette.kt")
        workspaces = READ(UI / "KlyroWorkspaceSheet.kt")
        self.assertIn("this.selected = selected", plugins)
        self.assertIn('if (plugin.enabled) "Disable " else "Enable "', plugins)
        self.assertIn('role = Role.Switch', plugins)
        self.assertIn('modifier = Modifier.clearAndSetSemantics { })', plugins)
        self.assertIn("maxLines = 2, overflow = TextOverflow.Ellipsis", components)
        self.assertIn("modifier = Modifier.weight(1f)", palette)
        self.assertIn('KlyroSheetTitle("Workspaces", modifier = Modifier.weight(1f))', workspaces)
        self.assertIn('R.drawable.hugeicons_folder_01', plugins)
        self.assertIn('R.drawable.hugeicons_pulse_rectangle_01', plugins)
        self.assertIn('R.drawable.hugeicons_puzzle', plugins)

    def test_terminal_selection_is_read_only_and_never_pastes(self):
        pane = READ(UI / "TerminalPane.kt")
        selection = pane.split("fun selectTerminalOutput(expectedSelection: Boolean)", 1)[1].split("val singleKeyRow =", 1)[0]
        self.assertIn("selectedOutput = TerminalActionPolicy.selectionTail(output)", selection)
        self.assertNotIn(".paste(", selection)
        self.assertIn('TerminalExtraKey("SELECT", description = "Select terminal output"', pane)
        self.assertIn("selectTerminalOutput(expectedSelection = true)", pane)
        self.assertNotIn('"PASTE", description = "Paste clipboard text"', pane)
        self.assertIn("KlyroSelectionPreview(activityContext)", pane)
        self.assertIn("ui.terminalInk.toArgb()", pane)
        self.assertIn("setTextIsSelectable(true)", READ(UI / "KlyroSelectionPreview.java"))
        self.assertNotIn('KlyroMenuItem("Select output"', pane)

    def test_native_paste_and_clipboard_are_consistently_guarded(self):
        pane = READ(UI / "TerminalPane.kt")
        section = pane.split("LaunchedEffect(nativePasteRequest, session)", 1)[1].split(
            "var activeTerminalView", 1
        )[0]
        self.assertIn("ClipboardPastePolicy.canPaste(incoming)", section)
        self.assertIn("ClipboardPastePolicy.requiresConfirmation(incoming)", section)
        self.assertIn("pendingMultilinePaste = TerminalPasteReview(request.tabId, incoming)", section)
        self.assertIn("request.tabId != currentSessionId()", section)
        self.assertIn("TerminalActionPolicy.pasteIfCurrent(", section)
        self.assertIn("activeTabId, currentSessionId(), session.isRunning(), incoming", section)
        self.assertIn("onNativePasteConsumed(request)", section)
        self.assertIn("ClipboardPastePolicy.requiresConfirmation(content)", pane)

    def test_terminal_toolbar_and_shortcuts_share_identity_and_states(self):
        pane = READ(UI / "TerminalPane.kt")
        self.assertNotIn("R.drawable.ic_klyro_launcher_foreground", pane)
        self.assertIn('onClickLabel = "Choose workspace"', pane)
        self.assertIn("ShortcutState { ACTIVE, HOLD, INACTIVE, DEFAULT }", pane)
        self.assertIn("collectIsPressedAsState()", pane)
        self.assertIn("stateDescription = spokenState", pane)
        self.assertIn('KlyroShortcutTone.PASTE -> "Clipboard available"', pane)
        self.assertIn("TerminalDisplayActions.clearSafely(", pane)
        self.assertIn('R.drawable.hugeicons_eraser', pane)

    def test_search_checkbox_has_single_full_width_toggle_target(self):
        pane = READ(UI / "TerminalPane.kt")
        self.assertIn(".toggleable(value = findMatchCase, role = Role.Checkbox)", pane)
        self.assertIn("Checkbox(checked = findMatchCase, onCheckedChange = null)", pane)
        self.assertIn('Text(stringResource(R.string.search_case)', pane)
        self.assertIn("TranscriptSearch.scanPage(", pane)

    def test_settings_are_compact_without_losing_scroll_escape(self):
        settings = read_settings_sources(UI)
        design = READ(UI / "KlyroDesign.kt")
        spaces = READ(UI / "KlyroWorkspaceSheet.kt")
        self.assertIn("minOf(expandedMax * .78f, KlyroUiMetrics.sheetContentMax)", settings)
        self.assertIn(".heightIn(max = cap)", settings)
        self.assertIn("scroll.maxValue in 1 until Int.MAX_VALUE", settings)
        self.assertIn(".weight(1f, fill = false)", settings)
        self.assertIn(".verticalScroll(scroll)", settings)
        self.assertIn("heightIn(max = 260.dp)", settings)
        self.assertIn(".verticalScroll(workspaceScroll)", spaces)
        self.assertIn(".weight(1f, fill = false)", spaces)
        self.assertIn("dismissEnabled = editorId == null", spaces)
        self.assertIn("val bentoMinHeight = 86.dp", design)
        self.assertIn("val minTouch = 48.dp", design)

    def test_keyboard_and_privacy_actions_are_meaningful(self):
        settings = read_settings_sources(UI)
        terminal = READ(UI / "TerminalPane.kt")
        self.assertIn("activeModifiers: Set<String>", settings)
        self.assertIn("activeModifiers = buildSet", terminal)
        self.assertIn("onClick = onResetModifiers", settings)
        self.assertIn("enabled = activeModifiers.isNotEmpty()", settings)
        self.assertIn('"All modifiers released"', settings)
        self.assertIn('stateDescription = if (active) "Active" else "Inactive"', settings)
        self.assertIn('Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)', settings)
        self.assertIn('Uri.parse("package:', settings)
        self.assertIn("if (cannotOpenPermissions)", settings)

    def test_theme_cards_are_distinct_and_six_modes_persist(self):
        settings = read_settings_sources(UI)
        design = READ(UI / "KlyroDesign.kt")
        previews = READ(UI / "KlyroThemePreviewCard.kt")
        main = READ(APP / "MainActivity.kt")
        self.assertEqual(settings.count("KlyroThemePreviewCard("), 2)
        self.assertIn('if (mode == "system")', previews)
        self.assertIn('"mono-contrast"', previews)
        self.assertIn('"mono-black"', previews)
        self.assertIn('"mono-paper"', previews)
        self.assertIn("normalizedThemeMode(", main)
        self.assertIn("selected in KlyroColors.themeModes", main)
        self.assertIn("val themeModes = setOf(", design)
        self.assertIn("KlyroThinSlider(", settings)
        self.assertNotIn('Text("9 sp"', settings)
        self.assertNotIn('Text("24 sp"', settings)

    def test_color_picker_is_responsive_and_talkback_adjustable(self):
        picker = READ(UI / "KlyroColorPickerDialog.kt")
        for direction in ("more", "less"):
            for channel in ("saturation", "brightness"):
                self.assertIn(f"R.string.picker_{direction}_{channel}", picker)
        self.assertIn("CustomAccessibilityAction(label)", picker)
        self.assertIn("density.fontScale > 1.3f", picker)
        self.assertIn('stateDescription =', picker)
        main_dialog = picker.split(") Dialog(", 1)[1].split("photo?.let", 1)[0]
        self.assertIn("decorFitsSystemWindows = false", main_dialog)
        self.assertIn("windowInsetsPadding(WindowInsets.safeDrawing)", main_dialog)
        self.assertIn("semantics { paneTitle = chooserTitle }", main_dialog)
        self.assertIn("Modifier.weight(1f, fill = false)", picker)
        self.assertIn("onUse(archived)", picker)
        self.assertIn("KlyroHexInput.isComplete(hexInput)", picker)

    def test_diagnostics_privacy_and_about_show_truthful_actions(self):
        settings = read_settings_sources(UI)
        pane = READ(UI / "TerminalPane.kt")
        self.assertIn("R.string.settings_privacy_terminal", settings)
        strings = READ(ROOT / "app/src/main/res/values/settings_hierarchy.xml")
        self.assertIn("swipe the key bar left and use Select output", strings)
        self.assertIn("by default", strings)
        self.assertIn('R.string.settings_privacy_files_summary', settings)
        self.assertIn('{ section = "files" }', settings)
        self.assertNotIn("Select output in the terminal menu", settings)
        self.assertIn('R.drawable.ic_klyro_launcher_foreground', (UI / 'KlyroLauncherIconGallery.kt').read_text())
        self.assertIn('Text("Copy")', settings)
        self.assertIn('Text("Share")', settings)
        self.assertIn("if (copied) \"Report copied\" else \"Clipboard unavailable\"", pane)
        self.assertIn('Toast.makeText(context, "No sharing app available"', pane)

    def test_android_backup_and_device_migration_cannot_export_shell_data(self):
        a = "{http://schemas.android.com/apk/res/android}"
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        app = manifest.find("application")
        self.assertEqual(app.attrib[a + "allowBackup"], "false")
        self.assertEqual(app.attrib[a + "fullBackupContent"], "false")
        self.assertEqual(app.attrib[a + "dataExtractionRules"],
                         "@xml/klyro_data_extraction_rules")
        path = ROOT / "app/src/main/res/xml/klyro_data_extraction_rules.xml"
        root = ET.parse(path).getroot()
        self.assertEqual(root.tag, "data-extraction-rules")
        for transfer in ("cloud-backup", "device-transfer"):
            rules = root.find(transfer)
            self.assertIsNotNone(rules)
            excluded = {(e.attrib.get("domain"), e.attrib.get("path"))
                        for e in rules.findall("exclude")}
            self.assertIn(("root", "."), excluded)
            self.assertIn(("device_root", "."), excluded)

    def test_session_creation_and_launcher_remain_safe(self):
        sessions = READ(UI / "KlyroSessionSheets.kt")
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        dialog = READ(UI / "KlyroCloseSessionDialog.kt")
        self.assertIn('Text("Keep session")', dialog)
        self.assertIn("KlyroCloseSessionDialog(", sessions)
        self.assertIn('TerminalActionPolicy.runIfCurrent(expected, sessionId, true, onCloseSession)', sessions)
        self.assertIn('KlyroActionRow("New terminal"', sessions)
        self.assertIn("onNewTerminal", sessions)
        self.assertNotIn("KlyroChooseShellSheet", sessions)
        app_tag = manifest.find("application")
        a = "{http://schemas.android.com/apk/res/android}"
        self.assertEqual(app_tag.attrib[a + "icon"], "@mipmap/ic_launcher")
        plugin = ET.parse(ROOT / "app/src/main/res/drawable/hugeicons_puzzle.xml").getroot()
        self.assertEqual(plugin.tag, "vector")


    def test_all_dialogs_use_klyro_surface_and_touch_targets(self):
        """Every AlertDialog stays on the Klyro sheet surface with themed corners."""
        raw_dialog_hosts = set()
        for path in sorted(APP.rglob("*.kt")):
            source = READ(path)
            index = 0
            while True:
                start = source.find("AlertDialog(", index)
                if start < 0:
                    break
                raw_dialog_hosts.add(path.name)
                depth = 0
                end = start + len("AlertDialog")
                while end < len(source):
                    if source[end] == "(":
                        depth += 1
                    elif source[end] == ")":
                        depth -= 1
                        if depth == 0:
                            end += 1
                            break
                    end += 1
                call = source[start:end]
                self.assertIn("containerColor", call,
                              f"{path.name} has an unthemed AlertDialog")
                self.assertIn("shape", call,
                              f"{path.name} has an uncornered AlertDialog")
                index = end
        self.assertEqual(raw_dialog_hosts, {"KlyroDialog.kt"})
        dialog = READ(UI / "KlyroDialog.kt")
        picker = READ(UI / "KlyroColorPickerDialog.kt")
        # Dialogs and the picker own their windows and can safely stroke them.
        # The native sliding sheet draws its own rounded boundary.
        for host in (dialog, picker):
            self.assertIn("colors.modalOutline", host)
            self.assertIn("KlyroUiMetrics.modalOutlineWidth", host)
        self.assertIn("KlyroModalPrimaryButton(enabled = validDraft", picker)
        self.assertIn("KlyroModalQuietButton(onClick = onDismiss)", picker)

    def test_generic_reset_actions_carry_context_for_screen_readers(self):
        settings = read_settings_sources(UI)
        self.assertIn('contentDescription = "Reset font size"', settings)
        self.assertIn('contentDescription = "Reset home animation speed"', settings)

    def test_destructive_repair_dialog_is_styled_and_guarded(self):
        home = READ(APP / "MainActivity.kt")
        repair = home.split("if (showRepairConfirmation)", 1)[1].split(
            "private fun", 1)[0]
        self.assertIn("KlyroModalTheme", repair)
        self.assertIn("containerColor = ui.sheet", repair)
        self.assertIn("KlyroDialog(", repair)
        dialog = READ(APP / "ui" / "KlyroDialog.kt")
        self.assertIn("RoundedCornerShape(KlyroUiMetrics.modalCorner)", dialog)
        self.assertIn("heading()", dialog)
        self.assertIn("enabled = !hasLiveSessions", repair)
        self.assertIn("/usr.previous", repair)
        self.assertIn("KlyroModalDangerButton(", repair)
        danger = dialog.split("fun KlyroModalDangerButton(", 1)[1]
        self.assertIn("containerColor = colors.dangerContainer, contentColor = colors.danger", danger)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", repair)


if __name__ == "__main__":
    unittest.main()
