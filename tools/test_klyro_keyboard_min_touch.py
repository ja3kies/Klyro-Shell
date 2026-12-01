"""Keys fit without scrolling when possible; narrow widths preserve touch targets."""
from pathlib import Path
import unittest


class KeyLayoutTest(unittest.TestCase):
    def test_rows_fit_and_page_switch_is_explicit(self):
        root = Path(__file__).resolve().parents[1]
        pane = (root / "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
        keyboard = pane.split("HorizontalPager(state = keyboardPager", 1)[1].split(
            "// The native More item", 1)[0]
        self.assertNotIn("horizontalScroll", keyboard)
        dock = (root / "app/src/main/java/com/oryn/terminal/ui/KlyroTerminalKeyDock.kt").read_text()
        self.assertIn("if (maxWidth < requiredWidth)", dock)
        self.assertIn("Modifier.horizontalScroll(rememberScrollState()).width(requiredWidth)", dock)
        self.assertIn("48f * maxOf(1f, fontScale / 1.15f)", dock)
        self.assertIn("KlyroTerminalKeyRow(keyCount = 7)", keyboard)
        self.assertNotIn("KlyroKeyboardPagerIndicator(", keyboard)
        self.assertIn("userScrollEnabled = false", keyboard)
        self.assertEqual(pane.count("modifier = Modifier.weight(1f), darkChrome"), 14)
        self.assertIn("Modifier.width(dockWidth)", dock)
        self.assertIn("350.dp", dock)
        self.assertIn('testTag("terminal-dock-pins")', dock)
        self.assertIn('testTag("terminal-dock-more")', dock)
        self.assertIn("homeKey(); upKey(); lineEndKey(); pageUpKey(); findKey()", pane)
        self.assertIn("ctrlKey(); altKey(); leftKey(); downKey(); rightKey(); pageDownKey(); smartKey()", pane)
        self.assertIn("compact && maxWidth >= 736.dp", pane)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", pane)
