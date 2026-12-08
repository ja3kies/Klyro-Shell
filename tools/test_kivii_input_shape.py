"""Source-level guard for Kivii's boxed input shape; not a screenshot test."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java"
UI = APP / "com/oryn/terminal/ui"


class KiviiInputShape(unittest.TestCase):
    def test_input_shape_reuses_the_existing_control_corner(self):
        tokens = (UI / "KlyroDesign.kt").read_text(encoding="utf-8")
        self.assertIn("val inputFieldShape = RoundedCornerShape(controlCorner)", tokens)

    def test_every_boxed_text_field_uses_the_shared_shape(self):
        field = re.compile(r"\b(?:OutlinedTextField|TextField)\(")
        fields = 0
        for path in APP.rglob("*.kt"):
            text = path.read_text(encoding="utf-8")
            fragments = field.split(text)[1:]
            fields += len(fragments)
            for i, fragment in enumerate(fragments, 1):
                with self.subTest(path=path.name, field=i):
                    # Break on the next field, so one field cannot pass for two.
                    self.assertEqual(fragment.count("shape = KlyroUiMetrics.inputFieldShape"), 1)
        self.assertGreater(fields, 0)

    def test_compact_picker_input_keeps_the_shared_capsule(self):
        picker = (UI / "KlyroColorPickerDialog.kt").read_text(encoding="utf-8")
        compact = picker.split("val valueControl:", 1)[1].split(".testTag(\"kivii-picker-value\")", 1)[0]
        self.assertIn("PickerCapsule(modifier, panel,", compact)
        self.assertIn("BasicTextField(", compact)
        self.assertNotIn("inputFieldShape", compact)
