"""Contract checks for the foreground-only, idle-stable terminal monitor."""
from pathlib import Path
import unittest

SOURCE = (Path(__file__).resolve().parents[1] /
          "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
MONITOR = SOURCE.split("val lifecycleOwner = context as? LifecycleOwner", 1)[1].split(
    "// Keep TalkBack descriptions stable", 1)[0]


class IdleJobMonitor(unittest.TestCase):
    def test_suspends_at_lifecycle_boundary_without_a_background_timer(self):
        self.assertIn("lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED)", MONITOR)
        self.assertNotIn("3_500L", MONITOR)
        self.assertIn("if (jobSessions.isEmpty()) return@LaunchedEffect", MONITOR)

    def test_equivalent_samples_keep_previous_value(self):
        self.assertIn("old.sample.sameStatusAs(sample)", MONITOR)
        self.assertIn("old\n", MONITOR)
        self.assertIn("state == other.state && shellPid == other.shellPid && foregroundGroup == other.foregroundGroup", SOURCE)

    def test_duration_only_ticks_in_visible_session_details(self):
        self.assertIn("val openDetailsId by rememberUpdatedState(sessionSheetId)", MONITOR)
        self.assertIn("next[openDetailsId]?.sample?.hasForegroundJob() == true", MONITOR)
        self.assertNotIn("activityElapsedMs", MONITOR)

    def test_recent_output_publishes_ids_not_clock_ticks(self):
        self.assertIn("val latestOutputTimes by rememberUpdatedState(lastOutputElapsedMs)", MONITOR)
        self.assertIn("KlyroJobProbe.recentOutput(lastOutput, now)", MONITOR)
        self.assertIn("id in recentOutputTabIds", MONITOR)
