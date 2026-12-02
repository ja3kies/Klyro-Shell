from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from verify_preview_device import exercise_cases


class DeviceCasesTest(unittest.TestCase):
    def test_later_cases_still_execute_and_cannot_hide_a_failure(self):
        methods = ["first", "second", "third"]
        visited = []

        def instrument(args, log):
            method = args[-2].split("#")[1]
            visited.append(method)
            log.write_text(f"INSTRUMENTATION_STATUS: class=test.Case\n"
                           f"INSTRUMENTATION_STATUS: test={method}\n"
                           f"INSTRUMENTATION_STATUS_CODE: {0 if method == 'second' else -2}\n" +
                           ("OK (1 test)\n" if method == "second" else "FAILURES!!!\n") +
                           "INSTRUMENTATION_CODE: -1\n")
            return 0

        with tempfile.TemporaryDirectory() as folder, \
                patch("verify_preview_device.capture_instrumentation", side_effect=instrument), \
                patch("verify_preview_device.subprocess.run"):
            with self.assertRaises(ValueError) as error:
                exercise_cases(Path(folder), [("test.Case", m) for m in methods])
            self.assertEqual(visited, methods)
            self.assertIn("first", str(error.exception))
            self.assertIn("third", str(error.exception))
            self.assertNotIn("second", str(error.exception))
