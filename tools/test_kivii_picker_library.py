"""Saved colors are a route inside the modern picker, with a non-committing Back."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PICKER = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroColorPickerDialog.kt").read_text()


class PickerLibraryTest(unittest.TestCase):
    def test_library_uses_one_picker_and_keeps_back_local(self):
        self.assertIn("if (showAdvanced) PickerSavedColors(", PICKER)
        self.assertIn("if (showAdvanced) closeLibrary()", PICKER)
        self.assertIn("dismissOnBackPress = showAdvanced || !hasUnsavedColor", PICKER)
        self.assertNotIn('Text("My colors"', PICKER)
        self.assertNotIn('title = { Text(stringResource(R.string.accent_library)) }', PICKER)

    def test_every_new_library_label_has_french_and_english(self):
        names = [set(node.attrib["name"] for node in ET.parse(
            ROOT / f"app/src/main/res/{directory}/picker_strings.xml"
        ).getroot()) for directory in ("values", "values-fr")]
        self.assertEqual(*names)
        self.assertIn("picker_library_save", names[0])
        self.assertIn("picker_library_delete_title", names[0])
