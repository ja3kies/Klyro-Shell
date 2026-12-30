"""Keep obvious Settings improvements without changing the existing routes."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"
SHEET = read_settings_sources(UI)
UPDATES = (UI / "KlyroUpdateCenter.kt").read_text()


class SettingsClarity(unittest.TestCase):
    def test_selected_section_header_is_fixed_and_scroll_is_kept_per_route(self):
        self.assertIn('testTag("klyro-settings-heading")', SHEET)
        heading = SHEET.index('testTag("klyro-settings-heading")')
        scrolling = SHEET.index('.verticalScroll(scroll)')
        self.assertLess(heading, scrolling)
        self.assertIn('sectionContentState.SaveableStateProvider(sizeKey)', SHEET)
        self.assertIn('BackHandler(enabled = canDismissSheet) { navigateBack() }', SHEET)

    def test_diagnostics_verdict_leads_and_export_remains_available(self):
        pane = (UI / "KlyroSettingsInfoSections.kt").read_text()
        self.assertIn('KlyroEnvironmentVerdict', pane)
        self.assertIn('if (showDiagnosticReport)', pane)
        self.assertLess(pane.index('KlyroEnvironmentVerdict'), pane.index('onClick = onRecheckEnvironment'))
        self.assertLess(pane.index('onClick = onRecheckEnvironment'), pane.index('if (showDiagnosticReport)'))
        self.assertIn('onOpenFreezeReports()', pane)
        self.assertIn('onClick = onCopyDiagnostic', pane)
        self.assertIn('onClick = onShareDiagnostic', pane)

    def test_storage_names_grants_and_copies_separately(self):
        self.assertIn('Allow folder access', SHEET)
        self.assertIn('Copy from allowed folders', SHEET)
        pane = (UI / "KlyroSettingsSections.kt").read_text().split('internal fun KlyroFilesSettingsSection', 1)[1].split('@Composable', 1)[0]
        self.assertIn('R.string.shared_storage_scoped_hint', pane)
        self.assertLess(pane.index('R.string.shared_storage_scoped_hint'), pane.index("SettingsRowLink(stringResource(R.string.klyro_import_label)"))
        for callback in ('onSetupStorage()', 'onSetupSharedStorage()', 'onImportStorageFolder()', 'onImportFile()', 'onExportFile()'):
            self.assertIn(callback, SHEET)

    def test_moved_launcher_and_missing_folder_do_not_leave_duplicate_rows(self):
        appearance = SHEET.split('"appearance" -> {', 1)[1].split('"launcher-icons" -> {', 1)[0]
        self.assertEqual(appearance.count("R.string.launcher_icon_page"), 1)
        self.assertIn('if (!fromHome) {\n                                KlyroAppearanceDisclosure(', appearance)
        files = (UI / "KlyroSettingsSections.kt").read_text().split('internal fun KlyroFilesSettingsSection', 1)[1].split('@Composable', 1)[0]
        copy = files.split('SettingsRowLink("Copy from allowed folders"', 1)[0]
        self.assertIn("if (authorized || authorizedFolderCount == -2)", copy)
        self.assertNotIn("if (authorizedFolderCount == 0) onSetupStorage()", files)
        self.assertIn("if (onImportStorageFolder()) onDismiss()", files)

    def test_updates_has_one_primary_action_per_idle_state(self):
        self.assertIn('if (!busy)', UPDATES)
        self.assertIn("R.string.updates_recheck_label", UPDATES)
        self.assertIn("R.string.updates_retry", UPDATES)
        self.assertIn("R.string.updates_cancel", UPDATES)
        self.assertIn("canInstall && downloaded -> R.string.updates_install", UPDATES)
        self.assertIn("canInstall -> R.string.updates_download", UPDATES)
        self.assertEqual(1, UPDATES.split("private fun UpdateStatus", 1)[0].count("UpdatePrimaryButton("))


if __name__ == "__main__":
    unittest.main()
