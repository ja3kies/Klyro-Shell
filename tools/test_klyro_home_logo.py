"""Home logo must not be larger than its clipping container."""
from pathlib import Path
import unittest
MAIN = (Path(__file__).resolve().parents[1] /
        "app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
class HomeLogoTest(unittest.TestCase):
    def test_logo_does_not_overshoot_header_bounds_or_force_dark_fill(self):
        home = MAIN.split("// One scrollable dashboard", 1)[1].split("// A live", 1)[0]
        self.assertIn(".background(ui.tile)", home)
        self.assertEqual(2, home.count("Modifier.size(KlyroUiMetrics.minTouch)"))
        self.assertIn("contentDescription = null", home)
        self.assertIn('modifier = Modifier.semantics { heading() }', home)

if __name__ == "__main__":
    unittest.main()
