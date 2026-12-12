"""Settings layout/state contracts; real rendering still requires Android QA."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / 'app/src/main/java/com/oryn/terminal/ui'
S = read_settings_sources(UI)
P = (UI / 'KlyroThemePreviewCard.kt').read_text()
B = (UI / 'KlyroBrandChoice.kt').read_text()
G = (UI / 'KlyroLauncherIconGallery.kt').read_text()


class SettingsRefinement(unittest.TestCase):
    def test_frequent_appearance_controls_precede_launcher_identity(self):
        appearance = (UI / "KlyroAppearanceThemeSection.kt").read_text() + S.split('"appearance" -> {', 1)[1].split('"launcher-icons" -> {', 1)[0]
        self.assertLess(appearance.index('KlyroAppearanceGroup("App theme"'), appearance.index('KlyroAppearanceGroup("Terminal text"'))
        self.assertLess(appearance.index('KlyroAppearanceGroup("Terminal text"'),
                        appearance.index("R.string.launcher_icon_page"))

    def test_appearance_hierarchy_exposes_common_controls_and_folds_advanced(self):
        appearance = (UI / "KlyroAppearanceThemeSection.kt").read_text() + S.split('"appearance" -> {', 1)[1].split('"launcher-icons" -> {', 1)[0]
        self.assertIn("rememberSaveable { mutableStateOf(false) }", appearance)
        self.assertLess(appearance.index("appearance_application_section"), appearance.index("appearance_terminal_section"))
        self.assertLess(appearance.index("KlyroTerminalThemeSettings()"), appearance.index("if (advancedAppearance)"))
        advanced = appearance.split("if (advancedAppearance)", 1)[1]
        self.assertIn('KlyroAppearanceGroup("Terminal controls")', advanced)
        self.assertLess(appearance.index("R.string.launcher_icon_page"), appearance.index("if (advancedAppearance)"))
        self.assertIn("val colors = LocalKlyroColors.current", S)
        self.assertNotIn("neutralAppearance()", S)

    def test_home_and_terminal_show_relevant_appearance_controls(self):
        appearance = (UI / "KlyroAppearanceThemeSection.kt").read_text() + S.split('"appearance" -> {', 1)[1].split('"launcher-icons" -> {', 1)[0]
        self.assertIn('if (!fromHome) {', appearance)
        self.assertIn('KlyroSectionHeading(stringResource(R.string.appearance_home_section))', appearance)
        self.assertIn('R.string.home_mascot', appearance)
        heading = "appearance_home_illustration_heading"
        localized = f"KlyroAppearanceGroup(stringResource(R.string.{heading}))"
        self.assertLess(appearance.index(localized), appearance.index("if (advancedAppearance)"))
        for folder, label in (("values", "Home illustration"), ("values-fr", "Illustration de l’accueil")):
            resources = ElementTree.parse(ROOT / "app/src/main/res" / folder / "picker_strings.xml")
            self.assertEqual(resources.findtext(f".//string[@name='{heading}']"), label)
        home = UI.parent / "MainActivity.kt"
        self.assertIn('fromHome = true', home.read_text())

    def test_settings_sections_have_actionable_subheadings(self):
        for label in ("modifiers", "layout", "access", "transfers", "local_data",
                      "permissions", "environment", "reports", "build", "credits"):
            self.assertIn(f"KlyroSectionHeading(stringResource(R.string.settings_{label}_heading)", S)


    def test_extracted_theme_section_receives_state_through_explicit_callbacks(self):
        component = (UI / "KlyroAppearanceThemeSection.kt").read_text()
        parent = (UI / "KlyroSettingsSheet.kt").read_text()
        self.assertIn("onShowMonochromeThemesChange(!showMonochromeThemes)", component)
        self.assertIn("onEditingAccentPaletteChange(!editingAccentPalette)", component)
        self.assertIn("onShowColorPickerChange(true)", component)
        self.assertIn("KlyroAppearanceThemeSection(", parent)
        self.assertIn("onShowColorPickerChange = { showColorPicker = it }", parent)
        self.assertIn("rotationContent = { KlyroAccentRotationSetting(accentRotation) }", parent)

    def test_updates_uses_labelled_channels_without_a_redundant_subheading(self):
        updates = (UI / "KlyroUpdateCenter.kt").read_text()
        self.assertIn("R.string.updates_channel_a11y", updates)
        self.assertIn("SingleChoiceSegmentedButtonRow", updates)
        self.assertNotIn("KlyroSectionHeading(stringResource(R.string.settings_release_channel_heading)", S)

    def test_same_responsive_layout_serves_all_choice_groups(self):
        self.assertGreaterEqual((S + G).count('KlyroSettingsChoiceGrid('), 4)
        home = S.split('when (section) {', 1)[1].split('"appearance" ->', 1)[0]
        self.assertNotIn('KlyroSettingsChoiceGrid(', home)
        grid = UI / 'KlyroSettingsChoiceGrid.kt'
        self.assertTrue(grid.exists())
        source = grid.read_text()
        self.assertIn('maxWidth < minimumInlineWidth || LocalDensity.current.fontScale >= 1.3f', source)
        self.assertIn('maxItemsInEachRow = if (stacked) 1 else columns', source)
        self.assertIn('minimumInlineWidth: Dp = 340.dp', source)
        self.assertNotIn('maxLines = 1', P)

    def test_accent_presets_are_exposed_as_one_radio_group(self):
        appearance = (UI / "KlyroAppearanceThemeSection.kt").read_text() + S.split('"appearance" -> {', 1)[1].split('"launcher-icons" -> {', 1)[0]
        swatches = appearance.split('itemsIndexed(accents, key = { _, swatch -> swatch.id }) { index, swatch ->', 1)
        self.assertEqual(len(swatches), 2)
        self.assertIn('Modifier.selectableGroup()', swatches[0][-600:])
        self.assertIn('LazyRow(', swatches[0][-600:])
        self.assertNotIn('label = swatch.label', swatches[1])
        self.assertIn('editing = editingAccentPalette', swatches[1])
        swatch_component = (UI / 'KlyroAccentSwatch.kt').read_text()
        self.assertIn('role = if (editing) Role.Button else Role.RadioButton', swatch_component)
        self.assertIn('if (!editing) selected = active', swatch_component)

    def test_font_size_is_rounded_and_slider_remains_accessible(self):
        appearance = (UI / "KlyroAppearanceThemeSection.kt").read_text() + S.split('"appearance" -> {', 1)[1].split('"launcher-icons" -> {', 1)[0]
        self.assertIn('KlyroTerminalFonts.normalizeSize(fontSizeSp)', appearance)
        self.assertIn('valueLabel = fontSizeLabel', appearance)
        self.assertIn('contentDescription = "Terminal font size"', appearance)
        self.assertNotIn('val fontPresets', appearance)

    def test_settings_category_destination_keeps_title_and_context_in_button_semantics(self):
        row = S.split('internal fun SettingsRowLink', 1)[1].split('internal fun SettingsListDivider', 1)[0]
        self.assertIn('label = title', row)
        self.assertIn('subtitle = subtitle', row)
        self.assertIn('KlyroActionRow(', row)
        shared = (UI / 'KlyroUiComponents.kt').read_text().split('internal fun KlyroActionRow(', 1)[1].split('internal fun KlyroMenuItem(', 1)[0]
        self.assertIn('role = Role.Button', shared)
        self.assertIn('Text(label', shared)
        self.assertIn('Text(subtitle', shared)
        self.assertIn('$label. $subtitle', shared)

    def test_unknown_launcher_state_is_not_selected_as_default(self):
        self.assertIn('fun confirmedSelection(context: Context): String?', B)
        self.assertIn('brandReady = actual != null', S)
        self.assertIn('active = brandReady && selectedBrand == choice', G)
        self.assertIn('R.string.launcher_icon_retry', G)

    def test_storage_loading_and_failure_are_not_reported_as_zero(self):
        self.assertIn('.getOrDefault(-2)', S)
        self.assertIn('"Checking connected folders…"', S)
        self.assertIn('"Folders unavailable; reconnect and retry"', S)
        self.assertIn('Text("Retry folder check")', S)

    def test_diagnostics_title_precedes_report_navigation(self):
        diagnostics = (UI / 'KlyroSettingsInfoSections.kt').read_text()
        header = S.split('.verticalScroll(scroll)', 1)[0]
        self.assertIn('KlyroSheetTitle(settingsSectionTitle(section, showingUpdateHistory)', header)
        self.assertIn('"diagnostics" -> R.string.settings_route_diagnostics', S)
        self.assertLess(diagnostics.index('KlyroEnvironmentVerdict'),
                        diagnostics.index('SettingsRowLink("Freeze reports"'))


if __name__ == '__main__':
    unittest.main()
