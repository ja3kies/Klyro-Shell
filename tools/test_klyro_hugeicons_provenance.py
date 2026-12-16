"""Offline guard for reviewed functional icon sources; branding and OS-owned controls are not icon-library assets."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main"
DRAWABLE = APP / "res/drawable"
# All reviewed against github.com/hugeicons/hugeicons, icons/<name>.svg.
VERIFIED = set("""
arrow_left_01 arrow_left_02 arrow_right_02 arrow_up_02 arrow_down_02 arrow_up_right_01
cancel_circle checkmark_circle_01 chevron_right clipboard_list clipboard_paste colors color_picker copy_01
contrast download_01 drag_drop_vertical eraser file_01 folder_01 grid2x2 home_03 information_square
keyboard moon_01 more_vertical palette pen_01 plus_sign pulse_rectangle_01
search_01 settings_01 shield_01 sidebar_left_01 terminal trash upload_01 puzzle tick_01
""".split())
BRAND = {"klyro_home_fox", "ic_klyro_brand_a", "ic_klyro_brand_ribbon", "ic_klyro_ribbon_hello", "ic_klyro_ribbon_error", "ic_klyro_ribbon_body", "ic_klyro_ribbon_tint_mask", "ic_klyro_ribbon_rest", "ic_klyro_launcher_foreground", "ic_klyro_launcher_background", "ic_klyro_mark_monochrome", "ic_klyro_ribbon_monochrome", "ic_klyro_animal_monochrome"}

# Original Klyro vector, not a third-party Hugeicons asset.
ORIGINAL = {"klyro_select_output"}

class HugeiconsProvenanceTest(unittest.TestCase):
    def test_functional_drawable_references_use_reviewed_hugeicons(self):
        for path in (APP / "java").rglob("*"):
            if path.suffix not in {".kt", ".java"}:
                continue
            source = path.read_text()
            with self.subTest(path=str(path.relative_to(APP))):
                for name in re.findall(r"(?<!android\.)\bR\.drawable\.(\w+)", source):
                    self.assertTrue(name in BRAND or name in ORIGINAL or
                        (name.startswith("hugeicons_") and name[10:] in VERIFIED),
                        "Unreviewed drawable: " + name)
                self.assertNotRegex(source, r"\bIcons\.(Default|Filled|Outlined|Rounded|Sharp|TwoTone)\.")
                self.assertNotRegex(source, r"\bImageVector\.Builder\(")

    def test_reviewed_assets_are_attributed_vectors(self):
        for name in VERIFIED:
            path = DRAWABLE / ("hugeicons_" + name + ".xml")
            with self.subTest(icon=name):
                self.assertTrue(path.is_file())
                source = path.read_text()
                self.assertIn("hugeicons/hugeicons", source.lower())
                vector = ET.fromstring(source)
                self.assertEqual("vector", vector.tag)
                self.assertTrue(vector.findall("path"))
        self.assertTrue((APP / "assets/licenses/hugeicons-MIT.txt").is_file())

    def test_original_select_vector_is_present(self):
        vector = ET.parse(DRAWABLE / "klyro_select_output.xml").getroot()
        self.assertEqual("vector", vector.tag)
        self.assertTrue(vector.findall("path"))

    def test_removed_custom_functional_icons_are_not_shipped(self):
        for name in ("ic_klyro_dock_pin", "ic_klyro_keyboard_keys", "ic_klyro_plugins"):
            self.assertFalse((DRAWABLE / (name + ".xml")).exists())

if __name__ == "__main__":
    unittest.main()
