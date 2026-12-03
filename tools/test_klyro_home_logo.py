"""Home logo must not be larger than its clipping container."""
from pathlib import Path
import unittest
MAIN = (Path(__file__).resolve().parents[1] /
        "app/src/main/java/com/oryn/terminal/HomeSessionSurface.kt").read_text()
class HomeLogoTest(unittest.TestCase):
    def test_logo_does_not_overshoot_header_bounds_or_force_dark_fill(self):
        self.assertIn(".background(ui.tile, CircleShape)", MAIN)
        self.assertIn("Modifier.size(diameter)", MAIN)
        self.assertIn("Image(painterResource(R.drawable.klyro_home_fox), null", MAIN)
        self.assertNotIn(".clickable", MAIN)
        self.assertIn("if (motion && greeting != null)", MAIN)

if __name__ == "__main__":
    unittest.main()
