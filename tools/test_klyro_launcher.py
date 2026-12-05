"""Deterministic Android adaptive launcher identity smoke tests.

Run by the existing GitHub Actions python3 unittest discovery.
"""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"
AAPT = "{http://schemas.android.com/aapt}"


class KlyroLauncherIdentityTest(unittest.TestCase):
    def test_min_sdk_adaptive_icon_aliases(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text()
        self.assertIn("minSdk = 26", gradle)
        for name in ("ic_launcher", "ic_launcher_round", "ic_launcher_brand_b"):
            file = RES / "mipmap-anydpi-v26" / (name + ".xml")
            root = ET.parse(file).getroot()
            self.assertEqual(root.tag, "adaptive-icon")
            for tag, suffix in (
                ("background", "ic_klyro_launcher_background"),
                ("foreground", "ic_klyro_launcher_foreground"),
                ("monochrome", "ic_klyro_mark_monochrome"),
            ):
                child = root.find(tag)
                self.assertIsNotNone(child)
                self.assertEqual(child.attrib[ANDROID + "drawable"], "@drawable/" + suffix)

    def test_vectors_are_scalable_full_resolution_layers(self):
        for name in ("ic_klyro_launcher_background",
                     "ic_klyro_launcher_foreground",
                     "ic_klyro_mark_monochrome"):
            root = ET.parse(RES / "drawable" / (name + ".xml")).getroot()
            self.assertEqual(root.tag, "vector")
            self.assertEqual(root.attrib[ANDROID + "width"], "108dp")
            self.assertEqual(root.attrib[ANDROID + "height"], "108dp")
            self.assertEqual(root.attrib[ANDROID + "viewportWidth"], "108")
            self.assertEqual(root.attrib[ANDROID + "viewportHeight"], "108")
            self.assertTrue(root.findall(".//path"))
        self.assertTrue(
            ET.parse(RES / "drawable/ic_klyro_launcher_foreground.xml")
            .getroot().findall(".//" + AAPT + "attr")
        )

    def test_manifest_references_launcher_resources(self):
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        application = manifest.find("application")
        self.assertEqual(application.attrib[ANDROID + "icon"], "@mipmap/ic_launcher")
        self.assertEqual(application.attrib[ANDROID + "roundIcon"], "@mipmap/ic_launcher_round")

    def test_monochrome_uses_solid_fill_not_gradients(self):
        root = ET.parse(RES / "drawable/ic_klyro_mark_monochrome.xml").getroot()
        self.assertFalse(root.findall(".//" + AAPT + "attr"))
        self.assertEqual(root.findall(".//path")[0].attrib[ANDROID + "fillColor"], "#FFFFFFFF")

    def test_default_launcher_alias_points_to_themed_neon_obsidian(self):
        app = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot().find("application")
        enabled = [a for a in app.findall("activity-alias")
                   if a.attrib.get(ANDROID + "enabled") == "true"]
        self.assertEqual(len(enabled), 1)
        self.assertEqual(enabled[0].attrib[ANDROID + "icon"], "@mipmap/ic_launcher_brand_b")
        self.assertEqual(enabled[0].attrib[ANDROID + "roundIcon"], "@mipmap/ic_launcher_brand_b")

    def test_compact_picker_saved_color_position_and_menu_order(self):
        ui = ROOT / "app/src/main/java/com/oryn/terminal/ui"
        picker = (ui / "KlyroColorPickerDialog.kt").read_text()
        terminal = (ui / "TerminalPane.kt").read_text()
        self.assertLess(picker.index('Text("Hue ·'), picker.index('Text(stringResource(R.string.accent_library)'))
        self.assertNotIn('Text("Saturation ·', picker)
        self.assertNotIn('Text("Brightness ·', picker)
        self.assertNotIn('Text("Paste", color = MaterialTheme.colorScheme.onSurface)', terminal)
        # Files/diagnostics now belong to Settings only; keep menu concise.
        self.assertNotIn('text = { Text("Files & storage"', terminal)
        self.assertNotIn('text = { Text("Diagnostics") }', terminal)
        # The shared menu item still preserves the same four-action order.
        ordered = [terminal.index('KlyroMenuItem("' + label + '"')
                   for label in ("Command Palette", "Workspaces", "Settings", "Home")]
        self.assertEqual(ordered, sorted(ordered))


if __name__ == "__main__":
    unittest.main()
