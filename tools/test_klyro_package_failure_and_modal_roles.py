from pathlib import Path
import unittest
from xml.etree import ElementTree

APP = Path(__file__).resolve().parents[1] / "app/src/main"
UI = APP / "java/com/oryn/terminal/ui"


class PackageFailureAndModalRoles(unittest.TestCase):
    def test_modal_theme_roles_are_not_accent_aliases(self):
        theme = (UI / "KlyroDesign.kt").read_text()
        for role in ("primary = colors.accent", "secondary = colors.foreground",
                     "tertiary = colors.muted", "surfaceTint = Color.Transparent"):
            self.assertIn(role, theme)
        for role in ("secondary = colors.accent", "tertiary = colors.accent"):
            self.assertNotIn(role, theme)

    def test_failures_show_a_localized_reason_not_process_output(self):
        screen = (UI / "KlyroInstallablePluginsPage.kt").read_text()
        failure = screen.split("packageFailure?.let { failure ->", 1)[1].split("selectedReference?.let", 1)[0]
        self.assertIn("stringResource(reason)", failure)
        self.assertIn("failure.exitCode", failure)
        self.assertNotIn("failure.message", failure)
        resources = [APP / "res" / locale / "plugin_package_status.xml"
                     for locale in ("values", "values-fr")]
        keys = [{el.attrib["name"] for el in ElementTree.parse(path).getroot()} for path in resources]
        self.assertEqual(keys[0], keys[1])

    def test_index_recovery_refreshes_metadata_but_does_not_install(self):
        screen = (UI / "KlyroInstallablePluginsPage.kt").read_text()
        recovery = screen.split("if (canRefresh) ModalCatalogButton", 1)[1].split("selectedReference?.let", 1)[0]
        self.assertIn("reopenAfterRefresh = retryEntry", recovery)
        self.assertIn("runtime.refresh()", recovery)
        self.assertNotIn("installPackage", recovery)
        reopening = screen.split("if (reopenAfterRefresh != null)", 1)[1].split("} catch", 1)[0]
        self.assertLess(reopening.index("snapshot = null"), reopening.index("selected = reopenAfterRefresh"))
        self.assertEqual(screen.count("runtime.installPackage(readyCandidate)"), 1)

    def test_receipt_is_after_verified_install_and_does_not_run_the_command(self):
        screen = (UI / "KlyroInstallablePluginsPage.kt").read_text()
        self.assertIn("action().also { value ->", screen)
        self.assertIn("KlyroPackageProgress.recordInstall(KlyroPackageInstallReceipt", screen)
        self.assertIn("packageInstalled?.takeUnless { busy }", screen)
        dialog = (UI / "KlyroPackageInstalledDialog.kt").read_text()
        self.assertIn("clipboard.setPrimaryClip(ClipData.newPlainText", dialog)
        for side_effect in ("ProcessBuilder", "runCommand", "writeToPty", "ClipboardPastePolicy"):
            self.assertNotIn(side_effect, dialog)

    def test_command_is_in_its_own_block_with_copy_in_the_header(self):
        dialog = (UI / "KlyroPackageInstalledDialog.kt").read_text()
        block = dialog.split('testTag("klyro_package_command_block")', 1)[1].split("copyResult?.let", 1)[0]
        self.assertIn("plugin_package_command_shell", block)
        self.assertIn("IconButton(", block)
        self.assertIn("hugeicons_copy_01", block)
        self.assertIn("FontFamily.Monospace", block)
        self.assertIn("TextDirection.Ltr", block)
        self.assertNotIn("setPrimaryClip", dialog.split("confirmButton", 1)[1])
