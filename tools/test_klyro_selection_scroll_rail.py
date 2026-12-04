"""Contract: the real Select preview routes gestures to its scroll controller."""
from pathlib import Path
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"


class SelectScrollRailContract(unittest.TestCase):
    def test_select_uses_an_interactive_rail_instead_of_a_native_indicator(self):
        pane = (UI / "TerminalPane.kt").read_text()
        select = pane.split('title = { Text("Select terminal output") }', 1)[1]
        self.assertIn("KlyroSelectionPreview(activityContext)", select)
        self.assertNotIn("applyKlyroSelectionScrollbar", select)

    def test_touch_and_accessibility_scroll_the_same_read_only_text(self):
        preview = (UI / "KlyroSelectionPreview.java").read_text()
        self.assertIn("onTouchEvent(MotionEvent event)", preview)
        self.assertIn("ACTION_SET_PROGRESS", preview)
        self.assertIn("textView.scrollTo(", preview)
        self.assertIn("setTextIsSelectable(true)", preview)
