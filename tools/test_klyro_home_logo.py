"""Home avatar preserves the approved launcher geometry across greeting frames."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = (ROOT / "app/src/main/java/com/oryn/terminal/HomeSessionSurface.kt").read_text()
DRAWABLE = ROOT / "app/src/main/res/drawable"
A = "{http://schemas.android.com/apk/res/android}"

class HomeLogoTest(unittest.TestCase):
    def test_portrait_stays_clipped_accessible_and_respects_reduced_motion(self):
        self.assertIn("Modifier.size(diameter)", MAIN)
        self.assertIn('testTag("home-mascot-avatar")', MAIN)
        self.assertIn(".clip(CircleShape)", MAIN)
        self.assertIn("val enabled = mascotEnabled && canGreet && !hasError", MAIN)
        self.assertIn("role = Role.Button", MAIN)
        self.assertIn("onClickLabel = stringResource(R.string.home_mascot_say_hello)", MAIN)
        self.assertIn("if (motion && visibleGreeting != null)", MAIN)
        self.assertIn("else EnterTransition.None", MAIN)
        self.assertIn("else ExitTransition.None", MAIN)
        self.assertNotIn("rotationZ", MAIN)

    def test_only_the_terminal_expression_changes_during_the_greeting(self):
        def read(name):
            root = ET.parse(DRAWABLE / (name + ".xml")).getroot()
            return root.find("group")
        original = read("ic_klyro_brand_ribbon")
        body = read("ic_klyro_ribbon_body")
        self.assertEqual(original.attrib, body.attrib)
        self.assertEqual(len(body), len(original) - 1)
        for base, kept in zip(original, body):
            self.assertEqual(ET.canonicalize(ET.tostring(base), strip_text=True),
                             ET.canonicalize(ET.tostring(kept), strip_text=True))
        roles = ["ic_klyro_ribbon_rest", "ic_klyro_ribbon_hello", "ic_klyro_ribbon_error"]
        prompts = []
        for role in roles:
            face = read(role)
            self.assertEqual(face.attrib, body.attrib)
            self.assertEqual(len(face), 1)
            self.assertEqual(face[0].get(A + "name"), "terminal_prompt")
            prompts.append(face[0].get(A + "pathData"))
        self.assertEqual(original[-1].get(A + "pathData"), prompts[0])
        self.assertEqual(len(set(prompts)), 3)
        self.assertIn("remember(ui.accentId, ui.accent, hasError)", MAIN)
        self.assertIn("hasError -> palette.error", MAIN)

    def test_blue_logo_and_neutral_mask_share_fold_geometry(self):
        for name in ("ic_klyro_launcher_foreground", "ic_klyro_brand_a",
                     "ic_klyro_brand_ribbon", "ic_klyro_ribbon_body"):
            vector = (DRAWABLE / (name + ".xml")).read_text()
            self.assertIn("#0007FF", vector)
            for retired in ("#A3D72B", "#D8F653", "#E8F878", "#D6EB52", "#F1FC83", "#BDCC64"):
                self.assertNotIn(retired, vector)
        body, mask = [
            ET.parse(DRAWABLE / (name + ".xml")).getroot().find("group")
            for name in ("ic_klyro_ribbon_body", "ic_klyro_ribbon_tint_mask")
        ]
        self.assertEqual(body.attrib, mask.attrib)
        self.assertEqual([p.get(A + "pathData") for p in body],
                         [p.get(A + "pathData") for p in mask])
        for node in mask.iter():
            for color in (node.get(A + "color"), node.get(A + "strokeColor")):
                if color:
                    self.assertEqual(color[1:3], color[3:5])
                    self.assertEqual(color[3:5], color[5:7])

    def test_only_confirmed_home_failures_override_the_greeting(self):
        app = (ROOT / "app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
        state = app.split("val homeMascotError", 1)[1].split("val greeting", 1)[0]
        self.assertIn("!installing && !verifyingRuntime && !launchingBash", state)
        self.assertIn("badge.severity == KlyroRuntimeBadgeSeverity.ERROR", state)
        self.assertIn("homeStatus.terminalFailure != null", state)
        self.assertNotIn("KlyroRuntimeBadgeSeverity.WARNING", state)
        self.assertIn("hasError = homeMascotError", app)
        self.assertLess(MAIN.index("hasError -> R.drawable.ic_klyro_ribbon_error"),
                        MAIN.index("smiling -> R.drawable.ic_klyro_ribbon_hello"))

if __name__ == "__main__":
    unittest.main()
