"""Source-level guard for Kivii's boxed input shape; not a screenshot test."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java"
UI = APP / "com/oryn/terminal/ui"


FIELD = re.compile(r"\b(?:OutlinedTextField|TextField)\s*\(")
LITERAL_OR_COMMENT = re.compile(
    r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/'
)
CALL_SHAPE = re.compile(r"\bshape\s*=")
SHARED_SHAPE = re.compile(r"\bshape\s*=\s*KlyroUiMetrics\.inputFieldShape\s*(?:,|$)")


def boxed_field_arguments(source):
    """Read direct named arguments only, not those inside a leadingIcon/lambda."""
    code = LITERAL_OR_COMMENT.sub(lambda match: " " * len(match.group()), source)
    closes = {"(": ")", "{": "}", "[": "]"}
    for match in FIELD.finditer(code):
        nested = []
        arguments = []
        for char in code[match.end():]:
            if char in closes:
                if not nested:
                    arguments.append(" ")
                nested.append(closes[char])
            elif char in closes.values():
                if not nested and char == ")":
                    yield "".join(arguments)
                    break
                if not nested or nested.pop() != char:
                    raise AssertionError("Mismatched delimiters in boxed field")
            elif not nested:
                arguments.append(char)
        else:
            raise AssertionError("Unclosed boxed field")


class KiviiInputShape(unittest.TestCase):
    def test_input_shape_reuses_the_existing_control_corner(self):
        tokens = (UI / "KlyroDesign.kt").read_text(encoding="utf-8")
        self.assertIn("val inputFieldShape = RoundedCornerShape(controlCorner)", tokens)

    def test_every_boxed_text_field_uses_the_shared_shape(self):
        fields = 0
        for path in APP.rglob("*.kt"):
            text = path.read_text(encoding="utf-8")
            for i, arguments in enumerate(boxed_field_arguments(text), 1):
                fields += 1
                with self.subTest(path=path.name, field=i):
                    self.assertEqual(len(CALL_SHAPE.findall(arguments)), 1, "Duplicate or missing direct shape")
                    self.assertRegex(arguments, SHARED_SHAPE)
        self.assertGreater(fields, 0)

    def test_argument_scanner_detects_the_legacy_shape_and_ignores_nested_shapes(self):
        sample = """
            OutlinedTextField(
                shape = KlyroUiMetrics.inputFieldShape,
                trailingIcon = { IconButton(shape = glyphShape) { Text("shape = label") } },
                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
            )
            // OutlinedTextField(shape = deadCode)
        """
        field, = boxed_field_arguments(sample)
        self.assertEqual(len(CALL_SHAPE.findall(field)), 2)
        self.assertRegex(field, SHARED_SHAPE)

    def test_compact_picker_input_keeps_the_shared_capsule(self):
        picker = (UI / "KlyroColorPickerDialog.kt").read_text(encoding="utf-8")
        compact = picker.split("val valueControl:", 1)[1].split(".testTag(\"kivii-picker-value\")", 1)[0]
        self.assertIn("PickerCapsule(modifier, panel,", compact)
        self.assertIn("BasicTextField(", compact)
        self.assertNotIn("inputFieldShape", compact)
