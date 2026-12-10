import unittest
from pathlib import Path


UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"


class AnchoredMenusTest(unittest.TestCase):
    def test_short_app_owned_popups_share_one_shell(self):
        for name in ("TerminalPane.kt", "KlyroPinnedCommands.kt", "TerminalFrameBackdrop.kt"):
            with self.subTest(name=name):
                source = (UI / name).read_text()
                self.assertIn("KlyroAnchoredMenu(", source)
                self.assertNotIn("DropdownMenu(", source)

    def test_preferred_menu_is_scoped_to_available_window_and_dismissible(self):
        menu = UI / "KlyroAnchoredMenu.kt"
        self.assertTrue(menu.exists(), "Short menus need the shared positioned Material popup.")
        source = menu.read_text()
        for value in ("DropdownMenu(", "LocalConfiguration", "widthIn(", "heightIn(", "paneTitle = title",
                      "focusable = true", "dismissOnBackPress = true", "dismissOnClickOutside = true"):
            self.assertIn(value, source)

    def test_choice_row_not_just_an_action_or_an_accent(self):
        picker = (UI / "TerminalFrameBackdrop.kt").read_text()
        self.assertIn("KlyroMenuChoice(", picker)
        self.assertIn("selected = option == motif", picker)
        source = (UI / "KlyroAnchoredMenu.kt").read_text()
        self.assertIn("Role.RadioButton", source)
        self.assertIn("R.drawable.hugeicons_tick_01", source)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", source)
