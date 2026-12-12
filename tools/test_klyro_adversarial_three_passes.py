"""Three static adversarial regression passes. Runtime CI and device QA are separate gates."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/oryn/terminal"
UI = APP / "ui"
READ = lambda p: p.read_text(encoding="utf-8")


class KlyroThreePassAdversarialAudit(unittest.TestCase):
    def test_pass_one_untrusted_plugin_file_cannot_execute_code(self):
        registry = READ(APP / "plugins/KlyroPluginManager.kt")
        page = READ(UI / "KlyroPluginsPage.kt")
        palette = READ(UI / "KlyroCommandPalette.kt")
        self.assertIn("MAX_MANIFEST_BYTES = 16 * 1024", registry)
        self.assertIn("output.size() + n <= MAX_MANIFEST_BYTES", registry)
        self.assertIn("MAX_PLUGINS = 12", registry)
        self.assertIn("MAX_COMMANDS = 8", registry)
        self.assertIn("safeInsertion(insert)", registry)
        self.assertIn("readOnlyCommands.contains(value)", registry)
        self.assertIn("safePackageSearch.matches(value)", registry)
        self.assertIn("manager.previewManifest(Uri.parse(selectedUri))", page)
        self.assertIn("withContext(Dispatchers.IO)", page)
        self.assertIn("manager.installPreview(record)", page)
        self.assertIn("pendingImport?.let", page)
        self.assertIn("ActivityResultContracts.OpenDocument()", page)
        self.assertIn("manager.setEnabled(plugin.id, checked)", page)
        self.assertIn("manager.uninstall(id)", page)
        self.assertIn("KlyroPluginManager.safeInsertion(command.insert)", palette)
        self.assertIn("onInsert(command.insert)", palette)
        self.assertNotIn("Runtime.getRuntime()", registry)
        self.assertNotIn("ProcessBuilder(", registry)
        self.assertNotIn("evaluateJavascript", registry)
        self.assertNotIn("WebView(", page)

    def test_pass_two_shortcuts_preserve_selection_without_accidental_paste(self):
        terminal = READ(UI / "TerminalPane.kt")
        actions = terminal.split("val escapeKey:", 1)[1].split("val firstRow:", 1)[0]
        paste = actions.split("val pasteKey:", 1)[1].split("val selectKey:", 1)[0]
        select = actions.split("val selectKey:", 1)[1].split("val leftKey:", 1)[0]
        self.assertNotIn("glyph =", paste)
        self.assertIn("pasteClipboard()", paste)
        self.assertIn('TerminalExtraKey("SELECT"', select)
        self.assertIn("glyph = R.drawable.klyro_select_output", select)
        self.assertIn("selectTerminalOutput(expectedSelection = true)", select)
        self.assertNotIn("pasteClipboard()", select)
        self.assertIn("pasteClipboard()", terminal)
        self.assertNotIn('KlyroMenuItem("Select output"', terminal)
        selection = terminal.split("fun selectTerminalOutput(expectedSelection: Boolean)", 1)[1].split(
            "val singleKeyRow =", 1
        )[0]
        self.assertIn("selectedOutput = TerminalActionPolicy.selectionTail(output)", selection)
        self.assertNotIn("paste(", selection)
        self.assertIn("ShortcutState { ACTIVE, HOLD, INACTIVE, DEFAULT }", terminal)
        self.assertIn("collectIsPressedAsState()", terminal)
        self.assertIn("color = stateBackground", terminal)
        self.assertIn("enabled = enabled", terminal.split("internal fun TerminalExtraKey(", 1)[1])
        self.assertIn("KlyroShortcutTonePolicy.resolve(colors, tone, restingKeyState)", terminal)
        self.assertIn("stateDescription = spokenState", terminal)
        self.assertIn('ShortcutState.INACTIVE -> "Unavailable"', terminal)
        self.assertIn("TerminalDisplayActions.clearSafely(", terminal)
        self.assertIn("ClipboardPastePolicy.requiresConfirmation(content)", terminal)

    def test_pass_three_compact_layout_and_launcher_consistency(self):
        settings = read_settings_sources(UI)
        design = READ(UI / "KlyroDesign.kt")
        previews = READ(UI / "KlyroThemePreviewCard.kt")
        workspaces = READ(UI / "KlyroWorkspaceSheet.kt")
        home = READ(APP / "MainActivity.kt")
        self.assertIn(".weight(1f, fill = false)", settings)
        self.assertIn(".verticalScroll(rememberScrollState())", settings)
        self.assertNotIn('section == "files" || section == "diagnostics"', settings)
        self.assertIn("heightIn(max = 260.dp)", settings)
        self.assertIn("verticalScroll(rememberScrollState())", settings)
        self.assertNotIn("fontScale = density.fontScale", settings)
        self.assertIn(".verticalScroll(workspaceScroll)", workspaces)
        self.assertIn(".weight(1f, fill = false)", workspaces)
        self.assertIn("KlyroUiMetrics.minTouch", settings)
        self.assertIn("val bentoMinHeight = 86.dp", design)
        self.assertEqual(settings.count("KlyroThemePreviewCard("), 2)
        for key in ("mono-black", "mono-paper", "mono-contrast", "light", "dark"):
            self.assertIn('"' + key + '"', previews)
        self.assertIn('"system" to "System"', settings)
        # Monochrome previews must use the real theme palette, not hardcoded
        # black/white literals in the component.
        self.assertIn('KlyroColors.monochrome(mode)', previews)
        self.assertIn('KlyroThemePreviewPalette.systemPair(accentId)', previews)
        self.assertNotIn('Color.Black', previews)
        self.assertNotIn('Color.White', previews)
        self.assertNotIn('Text("9 sp"', settings)
        self.assertNotIn('Text("24 sp"', settings)
        self.assertIn("KlyroInstallablePluginsPage(", home)
        catalog = READ(UI / "KlyroInstallablePluginsPage.kt")
        self.assertIn('BackHandler { if (!busy)', catalog)
        self.assertNotIn('KlyroPluginsPage(', catalog)
        self.assertIn('Text("Manage command packs")', READ(UI / "KlyroCommandPalette.kt"))
        self.assertNotIn("ic_klyro_brand_b", home)
        self.assertIn("HomeSessionSurface(", home)
        fg = ROOT / "app/src/main/res/drawable/ic_klyro_launcher_foreground.xml"
        root = ET.parse(fg).getroot()
        android = "{http://schemas.android.com/apk/res/android}"
        self.assertEqual(root.attrib[android + "width"], "108dp")
        self.assertEqual(root.attrib[android + "height"], "108dp")


if __name__ == "__main__":
    unittest.main()
