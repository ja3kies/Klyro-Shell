"""The status title and its badge must not compete for one narrow row."""
from pathlib import Path
import unittest
MAIN = (Path(__file__).resolve().parents[1] /
        "app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
class RuntimeBadgeResponsiveTest(unittest.TestCase):
    def test_status_summary_wraps_without_truncation(self):
        # The compact tile keeps full status text reachable at large font scales.
        status = MAIN.split('stateLabel,', 1)[1].split('homeStatus.terminalFailure?.let', 1)[0]
        self.assertIn('homeStatus.runtimeMessage', status)
        self.assertIn('if (calmHomeReady) {', MAIN)
        self.assertIn('R.string.home_environment_ready', MAIN)
        self.assertIn('liveRegion = LiveRegionMode.Polite', status)
        self.assertNotIn('maxLines =', status)
        self.assertIn('modifier = Modifier.weight(1f)', MAIN)
    def test_recheck_is_in_compact_status_row_and_accessible(self):
        action = MAIN.split('val recheckAction:', 1)[1].split('Row(', 1)[0]
        self.assertIn('KlyroSecondaryButton(', action)
        self.assertIn('if (verifyingRuntime) "Checking…" else "Recheck"', action)
        self.assertIn('contentDescription = "Recheck environment"', action)
        self.assertIn('heightIn(min = 48.dp)', action)
        self.assertIn('enabled = !verifyingRuntime && !installing', action)
        shared = (Path(__file__).resolve().parents[1] /
            "app/src/main/java/com/oryn/terminal/ui/KlyroUiComponents.kt").read_text().split(
                "internal fun KlyroSecondaryButton(", 1)[1]
        self.assertIn('ButtonDefaults.filledTonalButtonColors(', shared)
        self.assertIn('RoundedCornerShape(KlyroUiMetrics.controlCorner)', shared)
        self.assertIn('disabledContentColor', shared)
        self.assertIn('accentAction = false', action)
        self.assertIn('if (runtimeVerified && !stackRuntimeAction) recheckAction()', MAIN)
        self.assertIn('if (runtimeVerified && stackRuntimeAction) recheckAction()', MAIN)

    def test_destinations_stay_near_the_terminal_and_adapt_at_large_text(self):
        destinations = (Path(__file__).resolve().parents[1] /
                        "app/src/main/java/com/oryn/terminal/ui/KlyroHomeDestinations.kt").read_text()
        self.assertLess(MAIN.index("KlyroHomeDestinations("), MAIN.index("val recheckAction:"))
        for label in ('"Workspaces"', '"Open Klyro plugins"', '"Open Klyro settings"'):
            self.assertIn(label, destinations)
        self.assertIn("LocalDensity.current.fontScale", destinations)
        self.assertIn("KlyroHomeLayoutPolicy.stackDestinations(", destinations)
        self.assertIn("KlyroUiMetrics.minTouch", destinations)

if __name__ == "__main__":
    unittest.main()
