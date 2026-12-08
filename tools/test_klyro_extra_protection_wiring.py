"""Cross-layer wiring for update and Android file-transfer guards."""
import unittest
from pathlib import Path

APP = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
MAIN = (APP / "MainActivity.kt").read_text()
FILES = (APP / "KlyroFileSafety.kt").read_text()
UPDATE = (APP / "updates/KlyroUpdateRepository.kt").read_text()


class ExtraProtectionWiring(unittest.TestCase):
    def test_updater_does_not_delegate_redirect_policy_to_network_stack(self):
        self.assertIn("connection.instanceFollowRedirects = false", UPDATE)
        self.assertIn("UpdateRoutePolicy.redirect(address,", UPDATE)
        self.assertIn("UpdateRoutePolicy.metadata(url)", UPDATE)
        self.assertIn("UpdateRoutePolicy.download(url)", UPDATE)
        self.assertIn("UpdateRoutePolicy.limit(candidate.artifactSize", UPDATE)
        self.assertIn("Release contains duplicate update assets", UPDATE)

    def test_batch_is_single_flight_and_bounds_all_provider_rows_and_bytes(self):
        block = MAIN.split("private fun importFromAuthorizedFolder()", 1)[1].split(
            "private fun chooseStorageFolder()", 1)[0]
        guard = block.split("if (authorizedImportInProgress) {", 1)[1].split("}", 1)[0]
        self.assertIn("return false", guard)
        self.assertIn("settings_folder_copy_busy", guard)
        self.assertLess(block.index("if (authorizedImportInProgress)"), block.index("lifecycleScope.launch"))
        self.assertIn("finally {", block)
        self.assertIn("authorizedImportInProgress = false", block)
        self.assertIn("scanned < KlyroFileSafety.MAX_BATCH_ROWS", block)
        self.assertIn("scanned++", block)
        self.assertIn("maxBytes = KlyroFileSafety.MAX_BATCH_BYTES - downloadedBytes", block)

    def test_import_publishes_without_a_check_then_overwrite_window(self):
        self.assertIn("Files.newOutputStream(target, StandardOpenOption.CREATE_NEW", FILES)
        self.assertIn("StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS", FILES)
        self.assertNotIn("Files.createLink(", FILES)
        self.assertNotIn("StandardOpenOption.TRUNCATE_EXISTING", FILES)
        self.assertIn("Files.deleteIfExists(target)", FILES)
        self.assertIn("FileAlreadyExistsException", FILES)


if __name__ == "__main__":
    unittest.main()
