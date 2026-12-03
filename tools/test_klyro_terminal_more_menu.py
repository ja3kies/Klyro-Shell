"""Regression contracts for the anchored terminal action menu."""
from pathlib import Path
import unittest

PANE = (Path(__file__).resolve().parents[1] /
        "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
MENU = PANE.split("val toolsMenu:", 1)[1].split("val tabStripScroll", 1)[0]


class TerminalMoreMenuTest(unittest.TestCase):
    def test_terminal_actions_precede_navigation(self):
        actions = ["Command Palette", "Paste clipboard", "Manage active session"]
        destinations = ["Workspaces", "Settings", "Home"]
        separator = MENU.index("HorizontalDivider")
        before = [MENU.index(f'KlyroMenuItem("{label}"') for label in actions]
        after = [MENU.index(f'KlyroMenuItem("{label}"') for label in destinations]
        self.assertEqual(sorted(before), before)
        self.assertEqual(sorted(after), after)
        self.assertLess(max(before), separator)
        self.assertLess(separator, min(after))

    def test_context_is_from_active_tab_not_selected_workspace_filter(self):
        self.assertIn("tabWorkspaces[activeSession.first]", MENU)
        self.assertIn("Text(activeSession.second", MENU)
        self.assertIn("activeSession.first in finishedTabIds", MENU)
        self.assertIn("currentSessionId() == activeSession.first", MENU)

    def test_popup_preserves_native_dismissal_and_bounds(self):
        self.assertIn("DropdownMenu(", MENU)
        self.assertIn("onDismissRequest = { showToolsMenu = false }", MENU)
        self.assertIn("Modifier.width(width).heightIn(max = height)", MENU)
        self.assertIn("maxWidth -", MENU)
        self.assertIn("maxHeight -", MENU)
        self.assertNotIn("hideKeyboard", MENU)

    def test_clipboard_cannot_overlap_native_clipboard_review(self):
        row = MENU.split('KlyroMenuItem("Paste clipboard"', 1)[1].split(
            'KlyroMenuItem("Manage active session"', 1)[0]
        self.assertIn("nativePasteRequest == null", row)
        self.assertIn("pendingMultilinePaste == null", row)
        self.assertIn("pasteClipboard()", row)
