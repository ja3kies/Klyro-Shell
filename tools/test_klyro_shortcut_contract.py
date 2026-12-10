#!/usr/bin/env python3
"""Source wiring contracts for Clear and Select/Paste.

These guard against the exact regression observed on the Pixel. They do not
claim to replace instrumented Android UI tests.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PANE = (ROOT / "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
CLEAR = (ROOT / "app/src/main/java/com/oryn/terminal/ui/TerminalDisplayActions.java").read_text()
POLICY = (ROOT / "app/src/main/java/com/oryn/terminal/ui/TerminalActionPolicy.java").read_text()


class ShortcutRegressionContracts(unittest.TestCase):
    def test_clear_accepts_partial_prompt_without_writing_to_shell(self):
        self.assertIn("emulator.getScreen().clearTranscript()", CLEAR)
        self.assertIn("!session.isRunning()", CLEAR)
        self.assertIn("ClearResult.SCROLLBACK_ONLY", CLEAR)
        self.assertNotIn("emulator.append(", CLEAR)
        self.assertNotIn("session.write(", CLEAR)
        self.assertNotIn("session.writeCodePoint(", CLEAR)

    def test_clear_refreshes_local_transcript_action_mode(self):
        self.assertIn("terminalActionRevision++", PANE)
        self.assertIn("remember(session, outputRevision, terminalActionRevision)", PANE)
        self.assertIn("TerminalDisplayActions.clearSafely(", PANE)

    def test_clear_warns_when_only_history_was_removed(self):
        self.assertIn("Scrollback cleared; current program and input preserved", PANE)
        self.assertNotIn("only at an idle Klyro prompt", PANE)

    def test_swap_paste_select_positions_and_appearance(self):
        self.assertIn("TerminalPackKey.END -> lineEndKey()", PANE)
        self.assertIn("TerminalPackKey.SELECT -> selectKey()", PANE)
        pack = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/plugins/KlyroTerminalPacks.kt"
        self.assertIn("TerminalPackKey.HOME, TerminalPackKey.END, TerminalPackKey.SELECT)", pack.read_text())
        self.assertIn("findKey(); pasteKey()", PANE)
        self.assertIn("glyph = R.drawable.klyro_select_output", PANE)
        self.assertNotIn("sendCodePointIfRunning(session, 12)", PANE)

    def test_paste_available_when_selection_mode_appears(self):
        paste = PANE.split("val pasteKey:", 1)[1].split("val selectKey:", 1)[0]
        select = PANE.split("val selectKey:", 1)[1].split("val leftKey:", 1)[0]
        self.assertIn("pasteClipboard()", paste)
        self.assertIn("selectTerminalOutput(expectedSelection = true)", select)
        self.assertNotIn("pasteClipboard()", select)

    def test_clipboard_read_is_not_based_on_stale_cached_state(self):
        self.assertIn("enabled = canSendKeys && clipboardAvailable && pendingMultilinePaste == null && nativePasteRequest == null", PANE)
        self.assertIn("ClipboardTextReader.readPlainText(clipboardManager)", PANE)

    def test_paste_stays_on_the_dock_not_in_the_more_menu(self):
        self.assertNotIn('KlyroMenuItem("Paste clipboard"', PANE)
        self.assertIn('TerminalExtraKey("PASTE", description = "Paste clipboard"', PANE)
        self.assertIn("pasteClipboard()", PANE)

    def test_copy_session_does_not_depend_on_the_native_preview(self):
        copy = PANE.split("fun copySession()", 1)[1].split("KlyroModalTheme", 1)[0]
        self.assertIn('if (!canCopySession) return', copy)
        self.assertIn('ClipData.newPlainText("Klyro terminal", output)', copy)
        self.assertNotIn("visibleOutput", copy)


if __name__ == "__main__":
    unittest.main()
