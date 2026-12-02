import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import trace_preview_pty as probe


class TraceClearTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.dir = Path(temp.name)

    def report(self):
        return json.loads((self.dir / "clear-sched.json").read_text())

    def test_missing_perfetto_preserves_the_acceptance_failure(self):
        with patch.object(probe, "adb", side_effect=[subprocess.TimeoutExpired("adb", 8), b""]) as adb:
            with self.assertRaisesRegex(ValueError, "Clear failed"):
                with probe.trace_clear(self.dir):
                    raise ValueError("Clear failed")
        self.assertEqual(self.report()["status"], "unavailable")
        self.assertIn("start tracing", self.report()["reason"])
        self.assertEqual(adb.call_args.args[:3], ("shell", "rm", "-f"))

    def test_raw_trace_preserves_control_pids_without_claiming_kernel_observations(self):
        with patch.object(probe, "adb", side_effect=[b"", b"123", b"124", b"trace", b""]) as adb, \
                patch.object(probe.time, "sleep"):
            with probe.trace_clear(self.dir):
                pass
        self.assertEqual((self.dir / "clear-sched.perfetto-trace").read_bytes(), b"trace")
        report = self.report()
        self.assertEqual((report["controlBeforePid"], report["controlAfterPid"]), (123, 124))
        self.assertEqual(report["status"], "captured-unverified")
        self.assertEqual(adb.call_args.args[-1], adb.call_args_list[0].args[-1])

    def test_oversized_capture_and_cleanup_error_do_not_change_gate(self):
        with patch.object(probe, "LIMIT", 12), patch.object(probe.time, "sleep"), \
                patch.object(probe, "adb", side_effect=[b"", b"10", b"11", b"X" * 13, OSError()]):
            with probe.trace_clear(self.dir):
                pass
        self.assertFalse((self.dir / "clear-sched.perfetto-trace").exists())
        self.assertEqual(self.report()["status"], "unavailable")
        self.assertIn("oversized", self.report()["reason"])
        self.assertIn("unconfirmed", self.report()["cleanup"])
