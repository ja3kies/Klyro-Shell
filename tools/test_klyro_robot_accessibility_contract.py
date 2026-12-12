"""Static accessibility contract for routes used by the Pixel 9 QA robot."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
DESTINATIONS = (ROOT / "ui/KlyroHomeDestinations.kt").read_text(encoding="utf-8")
SETTINGS = read_settings_sources(ROOT / "ui")

class RobotAccessibleRoutesTests(unittest.TestCase):
    def test_home_route_text_and_button_semantics_remain_stable(self):
        for title, action in (("Plugins", "Open Kopa plugins"), ("Settings", "Open Kopa settings")):
            with self.subTest(title=title):
                start = DESTINATIONS.index(f'HomeDestination("{title}"')
                self.assertIn(f'"{action}"', DESTINATIONS[start:start + 155])
        self.assertIn('Text(title, style = MaterialTheme.typography.titleSmall)', DESTINATIONS)
        self.assertIn('clickable(role = Role.Button, onClickLabel = onClickLabel', DESTINATIONS)

    def test_settings_section_tiles_merge_both_visible_labels(self):
        function = SETTINGS.split("internal fun SettingsRowLink(", 1)[1]
        fragment = function.split("private fun ", 1)[0]
        self.assertIn('label = title', fragment)
        self.assertIn('subtitle = subtitle', fragment)
        self.assertIn('KlyroActionRow(', fragment)
        self.assertNotIn('contentDescription = title', fragment)

    def test_icon_only_custom_accent_has_accessible_semantic_description(self):
        anchor = 'contentDescription = stringResource(R.string.appearance_custom_accent)'
        self.assertIn(anchor, SETTINGS)
        scope = SETTINGS.split(anchor, 1)[0].rsplit("IconButton(", 1)[1]
        self.assertIn("onShowColorPickerChange(true)", scope)
        self.assertIn("Modifier.size(KlyroUiMetrics.minTouch)", scope)
        self.assertIn("R.drawable.hugeicons_plus_sign", scope)

    def test_settings_close_and_back_actions_exist(self):
        self.assertIn('Text(stringResource(R.string.settings_sheet_close))', SETTINGS)
        self.assertIn('section == "freeze" -> R.string.settings_back_to_diagnostics', SETTINGS)
        self.assertIn("else -> R.string.settings_back_to_settings", SETTINGS)
        self.assertIn('section == "updates" && showingUpdateHistory -> R.string.updates_back', SETTINGS)
        scope = SETTINGS.split("onClick = ::navigateBack,", 1)[1].split("KlyroSheetTitle", 1)[0]
        self.assertIn("contentDescription = stringResource", scope)
        self.assertIn("Modifier.size(KlyroUiMetrics.minTouch)", scope)

if __name__ == "__main__":
    unittest.main()
