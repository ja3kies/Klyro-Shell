import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main"
KOTLIN = APP / "java/com/oryn/terminal"


class HomeLineWaveContractTest(unittest.TestCase):
    def test_wave_replaces_gradient_and_migrates_storage(self):
        src = (KOTLIN / "KlyroHomeIllustrations.kt").read_text()
        self.assertIn('if (value == "GRADIENT") return LINE_WAVE', src)
        self.assertNotIn("Animated gradient", src)
        self.assertNotIn("drawHomeGradient", src)

    def test_wave_uses_home_policy_and_its_own_edge_fade(self):
        cover = (KOTLIN / "KlyroHomePixelCover.kt").read_text()
        self.assertIn("animate && motionEnabled && started", cover)
        self.assertRegex(cover, r"(?s)illustration.kind == HomeIllustration.LINE_WAVE.*?phase.*?return")
        sheet = (KOTLIN / "ui/KlyroSettingsSheet.kt").read_text()
        self.assertIn("stringResource(R.string.home_line_wave_title)", sheet)
        for folder, title in (("values", "Line wave"), ("values-fr", "Vague de lignes")):
            xml = (APP / "res" / folder / "home_line_wave.xml").read_text()
            self.assertIn(f">{title}</string>", xml)
