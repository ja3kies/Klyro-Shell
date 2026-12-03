"""Guard the quiet Home hierarchy and one-measure session reveal."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
PANE = (ROOT / "ui/TerminalPane.kt").read_text()
HOME = (ROOT / "MainActivity.kt").read_text()
DESTINATIONS = (ROOT / "ui/KlyroHomeDestinations.kt").read_text()


class QuietLayoutTest(unittest.TestCase):
    def test_terminal_rail_fades_without_animated_height(self):
        rail = PANE.split("// With more than two sessions", 1)[1].split("val finishedMessage", 1)[0]
        self.assertIn("fadeIn", rail)
        self.assertNotIn("expandVertically", rail)
        self.assertNotIn("shrinkVertically", rail)
        self.assertNotIn(".padding(vertical", rail)
        self.assertIn(".horizontalScroll(tabStripScroll)", rail)

    def test_frost_is_optional_and_does_not_blur_the_keys(self):
        dock = (ROOT / "ui/KlyroTerminalKeyDock.kt").read_text()
        frost = (ROOT / "ui/KlyroDockFrost.kt").read_text()
        self.assertIn("if (glassEnabled) Modifier.klyroDockFrost(colors) else Modifier", dock)
        self.assertIn("if (glassEnabled) Color.Transparent else colors.chrome", dock)
        self.assertIn("onDrawBehind", frost)
        self.assertIn("drawWithCache", frost)
        self.assertIn("drawPoints", frost)
        self.assertNotIn("RenderEffect", frost)

    def test_tall_home_uses_existing_destinations_instead_of_spacers(self):
        self.assertIn("KlyroHomeLayoutPolicy.coverHeightDp", HOME)
        self.assertIn("KlyroHomeLayoutPolicy.stackDestinations", DESTINATIONS)


if __name__ == "__main__":
    unittest.main()
