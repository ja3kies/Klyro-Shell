"""Source-level guards for the third Klyro UX cycle.

These contracts do not replace hands-on TalkBack and press/hold testing.
"""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"


class CycleThreeUX(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.pane = (UI / "TerminalPane.kt").read_text()
        cls.plugins = (UI / "KlyroPluginsPage.kt").read_text()
        cls.picker = (UI / "KlyroColorPickerDialog.kt").read_text()
        cls.sessions = (UI / "KlyroSessionSheets.kt").read_text()
        cls.workspaces = (UI / "KlyroWorkspaceSheet.kt").read_text()
        cls.palette = (UI / "KlyroCommandPalette.kt").read_text()
        cls.settings = read_settings_sources(UI)

    def test_tooltip_appears_only_during_enabled_press(self):
        self.assertIn("if (held && enabled)", self.pane)

    def test_tooltip_does_not_capture_focus(self):
        self.assertIn("PopupProperties(focusable = false)", self.pane)

    def test_tooltip_uses_long_press_action_name(self):
        self.assertIn("longClickDescription ?: description ?: label", self.pane)

    def test_tooltip_uses_modal_semantic_colors(self):
        self.assertIn("color = colors.sheet", self.pane)
        self.assertIn("contentColor = colors.foreground", self.pane)

    def test_paste_label_and_select_icon_are_explicit(self):
        paste = self.pane.split("val pasteKey:", 1)[1].split("val selectKey:", 1)[0]
        self.assertNotIn("glyph =", paste)
        select = self.pane.split("val selectKey:", 1)[1].split("val leftKey:", 1)[0]
        self.assertIn('TerminalExtraKey("SELECT"', select)
        self.assertIn("glyph = R.drawable.klyro_select_output", select)

    def test_action_colors_remain_neutral(self):
        paste = self.pane.split("val pasteKey:", 1)[1].split("val selectKey:", 1)[0]
        self.assertNotIn("tone =", paste)
        self.assertNotIn("active =", paste)
        self.assertIn("KlyroShortcutTonePolicy.resolve(colors, tone, restingKeyState)", self.pane)
        self.assertNotIn("pasteTone", self.pane)

    def test_distinct_action_behavior_is_preserved(self):
        self.assertIn("selectTerminalOutput(expectedSelection = true)", self.pane)
        self.assertIn("pasteClipboard()", self.pane)

    def test_end_and_arrow_navigation_kept(self):
        self.assertIn('TerminalExtraKey("END"', self.pane)
        self.assertIn('longClickDescription = "Go to end of line"', self.pane)

    def test_plugin_dialogs_share_radius(self):
        self.assertEqual(self.plugins.count("AlertDialog("),
                         self.plugins.count("shape = RoundedCornerShape(KlyroUiMetrics.modalCorner)"))

    def test_plugin_add_confirmation_retained(self):
        self.assertIn('pendingBundledId = plugin.id', self.plugins)
        self.assertIn('Text("Add pack")', self.plugins)

    def test_picker_input_and_pipette_have_full_touch_regions(self):
        self.assertIn("decorationBox = { input ->", self.picker)
        self.assertIn("Modifier.fillMaxWidth().heightIn(min = 40.dp)", self.picker)
        self.assertIn("Modifier.size(48.dp).clip(CircleShape)", self.picker)

    def test_hex_invalid_state_has_live_feedback(self):
        self.assertIn("LiveRegionMode.Polite", self.picker)

    def test_favorite_name_limit_is_discoverable(self):
        self.assertIn("R.string.picker_library_name_count", self.picker)

    def test_favorite_management_buttons_are_large(self):
        self.assertIn("modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)", self.picker)

    def test_workspace_empty_modal_is_rounded(self):
        self.assertEqual(self.workspaces.count("AlertDialog("),
                         self.workspaces.count("shape = RoundedCornerShape(KlyroUiMetrics.modalCorner)"))

    def test_external_dismiss_protects_workspace_editor(self):
        self.assertIn("dismissEnabled = editorId == null", self.workspaces)
        self.assertIn("editorId = null", self.workspaces)

    def test_external_dismiss_closes_palette_from_guide(self):
        self.assertIn("KlyroSheet(onDismissRequest = onDismiss,", self.palette)

    def test_appearance_sections_can_scroll(self):
        self.assertIn('.weight(1f, fill = false)', self.settings)
        self.assertIn('.verticalScroll(rememberScrollState())', self.settings)

    def test_appearance_font_reset_is_accessible(self):
        self.assertIn("onClick = onResetFont,", self.settings)
        self.assertIn("modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)", self.settings)

    def test_launcher_selected_state_has_visual_border(self):
        launcher = (UI / "KlyroLauncherIconGallery.kt").read_text()
        self.assertIn("val active = brandReady && selectedBrand == choice", launcher)
        self.assertIn(".selectable(selected = active", launcher)
        self.assertIn("KlyroUiMetrics.selectedBorder, colors.accent", launcher)
        self.assertIn("R.drawable.hugeicons_tick_01", launcher)

    def test_accent_selected_state_has_2dp_border_without_glyph(self):
        self.assertIn("KlyroAccentSwatch(", self.settings)
        swatch = (UI / "KlyroAccentSwatch.kt").read_text()
        self.assertNotIn("hugeicons_tick_01", swatch)
        self.assertNotIn("Icon(", swatch)
        self.assertIn("val stroke = 2.dp.toPx() * p", swatch)
        self.assertIn("style = Stroke(width = stroke)", swatch)
        self.assertIn("val border = accentSelectionBorder(colors.dark)", swatch)
        self.assertIn("val gap = 1.dp.toPx() * p", swatch)
        self.assertIn("accent-swatch-selection", swatch)
        self.assertIn("rotationZ = 45f * (1f - selection)", swatch)
        self.assertIn("if (editing) .32f - .02f * p else .5f - .2f * p", swatch)
        self.assertIn("animationSpec = if (motion)", swatch)
        self.assertIn("selected = active", swatch)
        self.assertIn("Modifier.size(KlyroUiMetrics.minTouch)", swatch)
        self.assertTrue((UI.parents[4] / "res/drawable/hugeicons_tick_01.xml").is_file())

    def test_launcher_error_can_recover_on_verified_choice(self):
        self.assertIn("val alreadySelected = KlyroBrandChoice.isVerifiedSelection(context, choice)", self.settings)
        self.assertIn("KlyroBrandChoice.select(context, choice)", self.settings)
        self.assertIn("brandSwitchError = !ok", self.settings)

    def test_terminal_errors_are_announced(self):
        self.assertGreaterEqual(self.pane.count("liveRegion = LiveRegionMode.Polite"), 2)

    def test_terminal_find_has_large_navigation_targets(self):
        self.assertIn("searchIndex = TranscriptSearch.nextIndex(position, -1", self.pane)
        self.assertIn("searchIndex = TranscriptSearch.nextIndex(position, 1", self.pane)

    def test_plugin_tabs_are_large(self):
        self.assertIn("modifier = Modifier.weight(1f)\n                        .heightIn(min = KlyroUiMetrics.minTouch)", self.plugins)

    def test_plugin_dialog_cancel_resets_error(self):
        self.assertIn("pendingImport = null; pendingImportUri = null; error = null", self.plugins)
        self.assertIn("removeId = null; error = null", self.plugins)

    def test_session_sheet_keeps_new_terminal_action(self):
        self.assertIn('KlyroActionRow("New terminal"', self.sessions)
        self.assertIn("onNewTerminal", self.sessions)

    def test_session_sheet_actions_use_shared_touch_targets(self):
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)",
                      (UI / "KlyroUiComponents.kt").read_text())


if __name__ == "__main__":
    unittest.main()
