"""Home keeps real session, setup and navigation actions near one another."""
from pathlib import Path
import unittest

MAIN = (Path(__file__).resolve().parents[1] /
        "app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
HOME = MAIN.split("// One scrollable dashboard", 1)[1].split("if (showHomeWorkspaces && homeVisible)", 1)[0]


class HomeOrderingTest(unittest.TestCase):
    def test_primary_action_and_destinations_are_together(self):
        parts = [
            ".verticalScroll(homeScrollState)",
            "KlyroHomeRecentSessionCard(",
            "KlyroHomeDestinations(",
            "stateLabel,",
        ]
        self.assertEqual(sorted(HOME.index(part) for part in parts),
                         [HOME.index(part) for part in parts])
        self.assertEqual(HOME.count("KlyroHomeRecentSessionCard("), 1)
        self.assertIn("enabled = homeAction != KlyroHomeAction.START_BASH || !launchingBash", HOME)
        self.assertIn("KlyroRuntimeRepairPolicy.canOffer", HOME)

    def test_setup_is_reachable_without_a_session_or_verified_runtime(self):
        before_setup, setup = HOME.split("                    if (!runtimeVerified) {", 1)
        self.assertTrue(before_setup.rstrip().endswith("                    }"))
        self.assertIn("onClick = onInstall", setup)
        self.assertIn("(!hasLiveSessions || runtimeInstalled)", setup)


if __name__ == "__main__":
    unittest.main()
