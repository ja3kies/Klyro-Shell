"""CI sentinel for work that must stay off idle screen and PTY update paths."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
PANE = (ROOT / "ui/TerminalPane.kt").read_text()
MAIN = (ROOT / "MainActivity.kt").read_text()


class HotPathTest(unittest.TestCase):
    def test_home_does_not_subscribe_to_pty_revision_or_output_timestamps(self):
        self.assertIn("outputRevision = { terminalState.outputRevision(terminalState.activeTabId) }", MAIN)
        self.assertIn("lastOutputElapsedMs = { terminalState.lastOutputElapsedMs }", MAIN)
        pane_call = MAIN.split("TerminalPane(", 1)[1].split("onClose = onClose", 1)[0]
        self.assertIn("outputRevision = outputRevision()", pane_call)
        self.assertIn("lastOutputElapsedMs = lastOutputElapsedMs()", pane_call)

    def test_search_only_checks_again_after_terminal_output(self):
        search = PANE.split("val latestOutputRevision", 1)[1].split("LaunchedEffect(pendingSearch", 1)[0]
        self.assertIn("snapshotFlow { latestOutputRevision }.conflate().collect", search)
        self.assertNotIn("while (true)", search)
        self.assertIn("delay(170)", search)

    def test_output_does_not_restart_the_sticky_modifier_effect(self):
        self.assertIn("LaunchedEffect(canSendKeys, viewClient)", PANE)
        self.assertNotIn("LaunchedEffect(canSendKeys, viewClient, outputRevision)", PANE)

    def test_collapsed_dock_does_not_build_a_screen_snapshot(self):
        self.assertIn("val canSelect by remember(session, outputRevision, terminalActionRevision)", PANE)
        area = PANE.split("val canSelect by remember", 1)[1].split("fun toggleDockShift", 1)[0]
        self.assertIn("lazy(LazyThreadSafetyMode.NONE)", area)
