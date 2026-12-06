"""Source contracts for the interaction diversity pass; device tests remain separate."""
from pathlib import Path
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"

class InteractionDiversity(unittest.TestCase):
    def test_settings_home_is_a_grouped_list(self):
        source = (UI / "KlyroSettingsSheet.kt").read_text()
        home = source.split('when (section) {', 1)[1].split('"appearance" ->', 1)[0]
        self.assertNotIn("SettingsBentoTile", home)
        for route in ("appearance", "keyboard", "files", "privacy", "diagnostics", "about"):
            self.assertIn(f'SettingsRowLink(settingsSectionTitle("{route}", false)', home)
        self.assertIn("R.string.settings_preferences_group", home)
        self.assertIn("R.string.settings_support_group", home)
        self.assertIn('SettingsRowLink(stringResource(R.string.updates_title)', home)

    def test_switch_and_keyboard_morph_are_state_driven(self):
        settings = (UI / "KlyroSettingsSheet.kt").read_text()
        dock = (UI / "KlyroTerminalKeyDock.kt").read_text()
        motion = (UI / "KlyroStateMotion.kt").read_text()
        self.assertIn("KlyroAnimatedSwitchRow(", settings)
        self.assertIn("KlyroKeyboardMorph(", dock)
        self.assertIn("Role.Switch", motion)
        self.assertIn("if (motionEnabled)", motion)
        self.assertIn("else snap()", motion)
        self.assertIn("KlyroUiMetrics.minTouch", motion)

if __name__ == "__main__":
    unittest.main()
