"""Navigation titles must match their destinations and use the user's locale."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import re
import unittest
from xml.etree import ElementTree

APP = Path(__file__).resolve().parents[1] / "app/src/main"
SETTINGS = read_settings_sources(APP / "java/com/oryn/terminal/ui")


class SettingsNavigationLanguage(unittest.TestCase):
    def test_root_uses_the_same_localized_titles_as_its_destinations(self):
        for route in ("appearance", "keyboard", "files", "privacy", "diagnostics", "about"):
            self.assertIn(f'SettingsRowLink(settingsSectionTitle("{route}", false)', SETTINGS)
            self.assertIn(f'"{route}" -> R.string.settings_route_{route}', SETTINGS)
        self.assertIn("Text(stringResource(R.string.settings_sheet_close))", SETTINGS)

    def test_french_and_english_keep_the_same_strings_and_format_arguments(self):
        def read(locale):
            path = APP / "res" / locale / "settings_navigation.xml"
            return {node.get("name"): node.text for node in ElementTree.parse(path).getroot()}
        english, french = read("values"), read("values-fr")
        self.assertEqual(english.keys(), french.keys())
        for key in english:
            self.assertTrue(english[key].strip() and french[key].strip())
            self.assertEqual(re.findall(r"%\d+\$s", english[key]), re.findall(r"%\d+\$s", french[key]))
        self.assertEqual(french["settings_route_files"], "Stockage")
        self.assertEqual(french["settings_sheet_close"], "Fermer")
