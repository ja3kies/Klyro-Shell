"""Klyro touch cues stay soft, consistent and respectful of system haptics."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/oryn/terminal/ui"


def src(path):
    return Path(path).read_text(encoding="utf-8")


class SoftHapticsContract(unittest.TestCase):
    def test_shared_helper_prefers_the_light_tick(self):
        haptics = src(UI / "KlyroHaptics.kt")
        self.assertIn("KlyroHapticCue.TAP", haptics)
        self.assertIn("KlyroHapticCue.TOGGLE", haptics)
        self.assertIn("HapticFeedbackType.TextHandleMove", haptics)
        self.assertIn("KlyroHapticCue.LONG_PRESS -> HapticFeedbackType.LongPress", haptics)
        # Klyro must never force haptics past the user's system setting.
        self.assertNotIn("FLAG_IGNORE_GLOBAL_SETTING", haptics)
        self.assertNotIn("Vibrator", haptics)

    def test_terminal_keys_tick_once_and_keep_long_press_distinct(self):
        pane = src(UI / "TerminalPane.kt")
        key = pane.split("internal fun TerminalExtraKey(", 1)[1].split(
            "private fun writeToRunningSession(", 1)[0]
        self.assertIn("val haptic = LocalHapticFeedback.current", key)
        self.assertIn("KlyroHaptics.perform(haptic, KlyroHapticCue.TAP)", key)
        self.assertIn("KlyroHaptics.perform(haptic, KlyroHapticCue.LONG_PRESS)", key)
        # The long-press cue belongs to onLongClick, not to the tap handler.
        tap = key.split("onClick = {", 1)[1].split("}\n", 1)[0]
        self.assertNotIn("LONG_PRESS", tap)

    def test_page_switch_and_pinned_shortcuts_share_the_same_cue(self):
        switch = src(UI / "KlyroKeyboardModeSwitch.kt")
        self.assertIn("KlyroHaptics.perform(haptic, KlyroHapticCue.TOGGLE)", switch)
        pinned = src(UI / "KlyroPinnedCommands.kt")
        self.assertIn("KlyroHaptics.perform(haptic, KlyroHapticCue.TAP)", pinned)
        self.assertIn("KlyroHaptics.perform(haptic, KlyroHapticCue.LONG_PRESS)", pinned)

    def test_session_drawer_ticks_only_on_real_navigation(self):
        drawer = src(UI / "KlyroSessionDrawer.kt")
        self.assertIn("KlyroHaptics.perform(haptic, KlyroHapticCue.TAP)", drawer)
        # Dismissing the scrim must not buzz; it is not a selection.
        dismiss = drawer.split('onClickLabel = "Dismiss session drawer"', 1)[1].split(")", 1)[0]
        self.assertNotIn("KlyroHaptics", dismiss)

    def test_compose_surfaces_do_not_use_the_heavier_keyboard_tap(self):
        for name in ("TerminalPane.kt", "KlyroPinnedCommands.kt",
                     "KlyroKeyboardModeSwitch.kt", "KlyroHaptics.kt"):
            self.assertNotIn("HapticFeedbackType.KeyboardTap", src(UI / name))

    def test_terminal_bell_uses_the_light_clock_tick(self):
        client = src(ROOT / "app/src/main/java/com/oryn/terminal/session/OrynTerminalSessionClient.java")
        self.assertIn("HapticFeedbackConstants.CLOCK_TICK", client)
        self.assertNotIn("HapticFeedbackConstants.KEYBOARD_TAP", client)
        # The platform's touch-feedback setting must still be able to mute it.
        self.assertNotIn("FLAG_IGNORE_GLOBAL_SETTING", client)
        self.assertNotIn("Vibrator", client)


if __name__ == "__main__":
    unittest.main()
