"""The terminal keys share the available width without horizontal scrolling."""
from pathlib import Path
import unittest


class KeyLayoutTest(unittest.TestCase):
    def test_rows_fit_and_page_switch_is_explicit(self):
        root = Path(__file__).resolve().parents[1]
        pane = (root / "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
        keyboard = pane.split("// Portrait: two fixed rows", 1)[1].split(
            "HorizontalPager(state = keyboardPager", 1)[0]
        self.assertNotIn("horizontalScroll", keyboard)
        self.assertIn("userScrollEnabled = false", pane)
        self.assertEqual(pane.count("modifier = shortcutKeyModifier(), darkChrome = darkChrome"), 14)
        self.assertIn("terminalLayout.compactToolbar &&", pane)
        self.assertIn("maxWidth >= 736.dp || adaptiveToolbarActive", pane)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", pane)
        # The hidden dot row is gone: the tab strip now owns a labelled,
        # always-visible switch between terminal keys and pinned commands.
        switch = (root / "app/src/main/java/com/oryn/terminal/ui/"
                  "KlyroKeyboardModeSwitch.kt").read_text()
        self.assertIn("KlyroKeyboardModeSwitch(", pane)
        self.assertIn("terminal-keyboard-mode-switch", switch)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", switch)
        self.assertIn("role = Role.Tab", switch)
        self.assertIn('"Show pinned commands"', switch)
        self.assertIn('"Show terminal keys"', switch)
        # The label names the page currently shown, so TalkBack never
        # announces "Keys, selected" while the pinned page is visible.
        self.assertIn('val visibleLabel = if (pinnedVisible) "Pinned" else "Keys"', switch)
        self.assertIn('contentDescription = "Keyboard page: $pageDescription"', switch)


if __name__ == "__main__":
    unittest.main()
