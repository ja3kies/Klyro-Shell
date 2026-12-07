"""Contracts for the Marching Sessions / Home / Select Preview follow-up."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
PANE = (ROOT / "ui/TerminalPane.kt").read_text()


class PreviewFollowupTest(unittest.TestCase):
    def test_select_does_not_read_an_uninitialized_native_scrollbar(self):
        self.assertNotIn(".verticalScrollbarThumbDrawable as?", PANE)
        self.assertNotIn("applyKlyroSelectionScrollbar", PANE)
        self.assertIn("KlyroSelectionPreview(activityContext)", PANE)

    def test_standard_header_uses_one_rail_when_overflow_appears(self):
        self.assertIn("scopedTabs.take(inlineSessionCount)", PANE)
        self.assertIn("scopedTabs.drop(inlineSessionCount)", PANE)
        self.assertIn("fadeIn(tween(145)", PANE)

    def test_home_draws_against_active_chrome_instead_of_always_black(self):
        cover = (ROOT / "KlyroHomePixelCover.kt").read_text()
        self.assertNotIn("drawRect(Color.Black)", cover)
        self.assertIn("drawRect(screenChrome)", cover)


if __name__ == "__main__":
    unittest.main()
