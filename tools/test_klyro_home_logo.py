"""Home avatar preserves the approved launcher geometry across greeting frames."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = (ROOT / "app/src/main/java/com/oryn/terminal/HomeSessionSurface.kt").read_text()
DRAWABLE = ROOT / "app/src/main/res/drawable"
A = "{http://schemas.android.com/apk/res/android}"

class HomeLogoTest(unittest.TestCase):
    def test_portrait_stays_clipped_decorative_and_respects_reduced_motion(self):
        self.assertIn("Modifier.size(diameter)", MAIN)
        self.assertIn('testTag("home-mascot-avatar")', MAIN)
        self.assertIn(".clip(CircleShape)", MAIN)
        self.assertNotIn(".clickable", MAIN)
        self.assertIn("if (motion && greeting != null)", MAIN)
        self.assertNotIn("rotationZ", MAIN)

    def test_only_the_terminal_expression_changes_during_the_greeting(self):
        def read(name):
            root = ET.parse(DRAWABLE / (name + ".xml")).getroot()
            return root.find("group")
        rest, hello = read("ic_klyro_brand_ribbon"), read("ic_klyro_ribbon_hello")
        self.assertEqual(rest.attrib, hello.attrib)
        self.assertEqual(len(rest), len(hello))
        for base, changed in zip(rest, hello):
            name = base.get(A + "name")
            self.assertEqual(name, changed.get(A + "name"))
            if name == "terminal_prompt":
                self.assertNotEqual(base.get(A + "pathData"), changed.get(A + "pathData"))
                self.assertEqual(base.get(A + "fillColor"), changed.get(A + "fillColor"))
            else:
                self.assertEqual(ET.tostring(base), ET.tostring(changed))

if __name__ == "__main__":
    unittest.main()
