"""Bridge contracts for the Java viewport tests and the Android-only widgets."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
PANE = (ROOT / "ui/TerminalPane.kt").read_text()
VIEW = (ROOT / "ui/OrynTerminalViewClient.java").read_text()
SESSION = (ROOT / "session/OrynTerminalSessionClient.java").read_text()
NATIVE_VIEW = (Path(__file__).resolve().parents[1] / "terminal-view/src/main/java/com/termux/view/TerminalView.java").read_text()


class ViewportWiringTest(unittest.TestCase):
    def test_native_resize_restoration_is_scoped_to_the_current_view_and_session(self):
        self.assertIn("mapViewportAfterResize(top)", VIEW)
        self.assertIn("generation != viewportGeneration", VIEW)
        self.assertIn("terminalView == view && view.getCurrentSession() == session", VIEW)
        self.assertIn("view.getTopRow() == 0", VIEW)

    def test_pty_refresh_does_not_replace_a_scrolled_view_with_live_output(self):
        refresh = NATIVE_VIEW.split("public void onScreenUpdated()", 1)[1].split("public void setTextSize", 1)[0]
        self.assertIn("Math.max(0, mEmulator.getScrollCounter())", refresh)
        self.assertIn("!selecting && mTopRow < 0", refresh)
        self.assertIn("!mEmulator.isAlternateBufferActive() && !mEmulator.isMouseTrackingActive()", refresh)
        self.assertLess(refresh.index("mTopRow - shift"), refresh.index("setContentDescription(getText())"))
        self.assertNotIn("view.setTopRow(", SESSION)

    def test_return_to_live_is_contextual_and_has_a_narrow_screen_fallback(self):
        self.assertIn("readingHistory && maxWidth >= (if (scopedTabs.size == 2) 408.dp else 380.dp)", PANE)
        self.assertIn("if (!showReturnToLive)", PANE)
        self.assertIn('testTag("terminal-return-to-live")', PANE)
        self.assertIn("view.setScrollbackObserver(null)", PANE)
        self.assertIn("if (reading == scrollbackMode) return;", NATIVE_VIEW)

    def test_history_edges_do_not_send_a_command(self):
        jump = PANE.split("fun jumpToScrollEdge", 1)[1].split("val escapeKey", 1)[0]
        self.assertIn("view.setTopRow(-history)", jump)
        self.assertIn("viewClient.jumpToLatestOutput(session)", jump)
        tail = NATIVE_VIEW.split("public boolean jumpToLatestOutput()", 1)[1].split("public int getTopRow", 1)[0]
        self.assertIn("mTopRow = 0", tail)
        for guard in ("isSelectingText()", "isAlternateBufferActive()", "isMouseTrackingActive()"):
            self.assertIn(guard, tail)
        self.assertNotIn("write(", tail)
        source = VIEW.split("public boolean jumpToLatestOutput", 1)[1].split("private TerminalView normalViewport", 1)[0]
        self.assertIn("viewportGeneration++", source)
        self.assertNotIn("write(", source)
        self.assertIn("isAlternateBufferActive", jump)
        self.assertNotIn("write(", jump)

    def test_selection_has_a_visible_scrollbar_and_remains_read_only(self):
        select = PANE.split('title = { Text("Select terminal output") }', 1)[1].split("confirmButton", 1)[0]
        preview = (ROOT / "ui/KlyroSelectionPreview.java").read_text()
        self.assertIn("KlyroSelectionPreview(activityContext)", select)
        self.assertIn("class ScrollRail extends View", preview)
        self.assertIn("setTextIsSelectable(true)", preview)
        self.assertNotIn("selectAll()", select + preview)
