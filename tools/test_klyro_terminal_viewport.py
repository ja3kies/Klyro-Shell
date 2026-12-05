"""Bridge contracts for the Java viewport tests and the Android-only widgets."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
PANE = (ROOT / "ui/TerminalPane.kt").read_text()
VIEW = (ROOT / "ui/OrynTerminalViewClient.java").read_text()
SESSION = (ROOT / "session/OrynTerminalSessionClient.java").read_text()


class ViewportWiringTest(unittest.TestCase):
    def test_native_resize_restoration_is_scoped_to_the_current_view_and_session(self):
        self.assertIn("mapViewportAfterResize(top)", VIEW)
        self.assertIn("generation != viewportGeneration", VIEW)
        self.assertIn("terminalView == view && view.getCurrentSession() == session", VIEW)
        self.assertIn("view.getTopRow() == 0", VIEW)

    def test_pty_refresh_does_not_replace_a_scrolled_view_with_live_output(self):
        self.assertIn("top - Math.max(0, emulator.getScrollCounter())", SESSION)
        self.assertIn("!view.isSelectingText()", SESSION)
        self.assertGreater(SESSION.index("view.setTopRow(shifted)"), SESSION.index("view.onScreenUpdated()"))

    def test_history_edges_do_not_send_a_command(self):
        jump = PANE.split("fun jumpToScrollEdge", 1)[1].split("val escapeKey", 1)[0]
        self.assertIn("view.setTopRow(if (oldest) -history else 0)", jump)
        self.assertIn("isAlternateBufferActive", jump)
        self.assertNotIn("write(", jump)

    def test_selection_has_a_visible_scrollbar_and_remains_read_only(self):
        select = PANE.split('title = { Text("Select terminal output") }', 1)[1].split("confirmButton", 1)[0]
        preview = (ROOT / "ui/KlyroSelectionPreview.java").read_text()
        self.assertIn("KlyroSelectionPreview(activityContext)", select)
        self.assertIn("class ScrollRail extends View", preview)
        self.assertIn("setTextIsSelectable(true)", preview)
        self.assertNotIn("selectAll()", select + preview)
