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
        self.assertIn("userScrollEnabled = true", keyboard)
        self.assertEqual(pane.count("modifier = Modifier.weight(1f), darkChrome"), 15)
        self.assertIn("Modifier.width(dockWidth)", dock)
        self.assertIn("requiredWithRail", dock)
        self.assertIn("maxWidth - 8.dp", dock)
        self.assertIn("sideRail = dockWidth >= requiredWithRail", dock)
        self.assertNotIn('terminal-dock-pins', dock)
        self.assertNotIn('terminal-dock-more', dock)
        self.assertIn('testTag("terminal-dock-page-track")', dock)
        self.assertIn("keyboardPager.currentPageOffsetFraction", pane)
        self.assertIn("(pageProgress() / (pageCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)", dock)
        self.assertIn("escapeKey(); tabKey(); ctrlKey(); altKey(); homeKey(); lineEndKey(); pasteKey()", pane)
        self.assertIn("shiftKey(); fnKey(); leftKey(); upKey(); downKey(); rightKey(); clearKey()", pane)
        self.assertIn("pageUpKey(); pageDownKey()", pane)
        self.assertIn("findKey(); selectKey()", pane)
        self.assertIn("splitDock = true", pane)
        self.assertIn("compact && maxWidth >= 784.dp", pane)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", pane)
