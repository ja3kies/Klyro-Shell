"""Release-path regression checks for the cumulative beta, not just its branch."""
from pathlib import Path
import os
import subprocess
import unittest

WORKFLOW = (Path(__file__).resolve().parents[1] / ".github/workflows/android-build.yml").read_text()
CANONICAL = "integration/senior-release-20261121"
CANDIDATE = "experiment/kivii-050-beta-20261207"


class KlyroBetaReleaseGate(unittest.TestCase):
    def matrix(self, ref):
        section = WORKFLOW.split('          ns=com.oryn.terminal.ui\n          classes=', 1)[1]
        section = ('ns=com.oryn.terminal.ui\nclasses=' + section.split('          adb shell am instrument', 1)[0])
        output = subprocess.check_output(
            ["bash", "-eu", "-c", section + '\nprintf "%s\\n%s\\n" "$expected" "$classes"'],
            env=dict(os.environ, GITHUB_REF_NAME=ref), text=True,
        )
        expected, selectors = output.splitlines()
        return int(expected), selectors.split(",")

    def test_canonical_and_validation_use_exact_same_complete_matrix(self):
        release = self.matrix(CANONICAL)
        self.assertEqual(release, self.matrix(CANDIDATE))
        expected, selectors = release
        self.assertEqual(expected, 61)
        self.assertEqual(release, self.matrix("experiment/kivii-modal-settings-20261208"))
        self.assertEqual(release, self.matrix("experiment/kivii-full-reference-audit-20261208"))
        self.assertEqual(release, self.matrix("experiment/kivii-sheet-outline-20261208"))
        self.assertEqual(release, self.matrix("experiment/kivii-appearance-followup-20261208"))
        self.assertEqual(release, self.matrix("experiment/kivii-figcraft-mcp-20261208"))
        recovery_count, recovery_selectors = self.matrix("experiment/kopa-essential-workflows-20261208")
        self.assertEqual(recovery_count, expected + 2)
        recovery_only = "com.oryn.terminal.ui.KopaSavedOutputUiTest"
        self.assertIn(recovery_only, recovery_selectors)
        self.assertEqual([x for x in recovery_selectors if x != recovery_only], selectors)
        self.assertEqual(len(selectors), len(set(selectors)))
        for suffix in ("KlyroOpenTextUiTest", "KiviiReferencePickerUiTest",
                       "KlyroPromptPreferenceUiTest", "PromptEditorSessionsTransportTest",
                       "#settingsOnlyShowsInstalledThemesAndAnInformationalPluginsHint",
                       "#privacyExplainsSharedStorageAndOffersAWorkingFileSettingsRoute",
                       "#holdingSwitchDoesNotResizeThumbWithReducedMotion",
                       "#nativeSheetDoesNotDrawAnOutlineAcrossItsContent",
                       "#editingFavoriteDoesNotApplyItUntilConfirmed",
                       "#reapplyingTheSameSavedColorKeepsRotationButAnotherColorTurnsItOff",
                       "#previousReleasePreferencesSurvivePaletteMigrationAndExplicitOffStaysOff",
                       "#figCraftMcpIsAnOfflineGuideNotAnInstalledPackage",
                       "KopaMigrationIntegrationTest",
                       "#savingAProfileNeverConnectsAndTheExplicitActionUsesTheSelectedHost",
                       "#diagnosticRecheckIsUnavailableUntilTheRuntimeCanBeProbedAndReportsCompletion",
                       "KopaProjectBackupAndroidTest"):
            self.assertTrue(any(x.endswith(suffix) for x in selectors), suffix)

    def test_experiment_cannot_publish_and_preview_uses_separately_verified_apk(self):
        self.assertIn(f"github.ref_name != '{CANDIDATE}'", WORKFLOW)
        preview = WORKFLOW.split("  publish-preview:", 1)[1].split("  settings-experiment-ui:", 1)[0]
        self.assertIn("github.ref_name != 'experiment/kivii-full-reference-audit-20261208'", preview)
        self.assertIn("github.ref_name != 'experiment/kivii-appearance-followup-20261208'", preview)
        self.assertIn("github.ref_name != 'experiment/kivii-figcraft-mcp-20261208'", preview)
        self.assertIn("github.ref_name != 'experiment/kopa-essential-workflows-20261208'", preview)
        self.assertIn("name: klyro-shell-user-preview", preview)
        self.assertNotIn("name: klyro-shell-debug", preview)
        self.assertIn('APK="$RUNNER_TEMP/stable-candidate/klyro-shell.apk"', WORKFLOW)
        self.assertIn("Canonical Preview cannot be a debuggable APK", WORKFLOW)
        self.assertIn('sha256sum "$PREVIEW_DIR/klyro-shell.apk"', WORKFLOW)


if __name__ == "__main__":
    unittest.main()
