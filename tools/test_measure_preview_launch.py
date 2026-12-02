import unittest
from measure_preview_launch import total_time


class ColdLaunchTest(unittest.TestCase):
    ok = "Status: ok\nLaunchState: COLD\nActivity: com.klyro.shell/com.oryn.terminal.MainActivity\nTotalTime: 515\nWaitTime: 620\nComplete"

    def test_measures_app_time_only(self):
        self.assertEqual(total_time(self.ok), 515)

    def test_rejects_incomparable_or_failed_samples(self):
        for key, value in (("COLD", "HOT"), ("Status: ok", "Status: timeout"),
                           ("com.klyro.shell/", "android/"), ("TotalTime: 515", "WaitTime: 14")):
            with self.subTest(value=value), self.assertRaises(ValueError):
                total_time(self.ok.replace(key, value))
