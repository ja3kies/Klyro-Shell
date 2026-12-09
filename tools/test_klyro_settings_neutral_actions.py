"""Secondary Settings actions must use theme neutrals, not primary CTA accent."""
import unittest
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
UI=Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui"
S=read_settings_sources(UI)
class SecondarySettingsHierarchyTest(unittest.TestCase):
    def test_release_modifiers_is_neutral_non_destructive(self):
        block=S.split('onClick = onResetModifiers,',1)[1].split('All modifiers released',1)[0]
        self.assertIn("accentAction = false",block)
        self.assertNotIn("BorderStroke",block)
        self.assertIn("enabled = activeModifiers.isNotEmpty()",block)
    def test_settings_decorative_icons_neutral(self):
        fragment=S.split('internal fun SettingsRowLink',1)[1].split('internal fun SettingsListDivider',1)[0]
        self.assertIn("KlyroActionRow(",fragment)
        self.assertIn("iconWell = false",fragment)
        self.assertNotIn("colors.accent",fragment)
if __name__=="__main__": unittest.main()
