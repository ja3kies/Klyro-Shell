"""Regression contracts for the anchored terminal action menu."""
from pathlib import Path
import unittest

PANE = (Path(__file__).resolve().parents[1] /
        "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
MENU = PANE.split("val toolsMenu:", 1)[1].split("val tabStripScroll", 1)[0]


class TerminalMoreMenuTest(unittest.TestCase):
    def test_terminal_actions_precede_navigation(self):
        actions = ["Command Palette"]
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
        self.assertNotIn("openSessionSheet(", MENU)

    def test_popup_preserves_native_dismissal_and_bounds(self):
        self.assertIn("KlyroAnchoredMenu(", MENU)
        self.assertIn("onDismissRequest = { showToolsMenu = false }", MENU)
        scope = PANE.split("val toolsMenu:", 1)[0]
        self.assertIn("val toolsMenuMaxWidth = maxWidth - KlyroUiMetrics.spaceXl", scope)
        self.assertIn("val toolsMenuMaxHeight = maxHeight - KlyroUiMetrics.minTouch", scope)
        self.assertIn("maxWidth = toolsMenuMaxWidth", MENU)
        self.assertIn("maxHeight = toolsMenuMaxHeight", MENU)
        self.assertNotIn("hideKeyboard", MENU)

    def test_more_menu_does_not_duplicate_clipboard_or_tab_controls(self):
        self.assertNotIn('KlyroMenuItem("Paste clipboard"', MENU)
        self.assertNotIn('KlyroMenuItem("Manage active session"', MENU)
        self.assertNotIn("pasteClipboard()", MENU)
