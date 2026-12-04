import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main"
CATALOG = APP / "java/com/oryn/terminal/plugins/KlyroInstallableCatalog.kt"
PAGE = APP / "java/com/oryn/terminal/ui/KlyroInstallablePluginsPage.kt"


class AICliCatalogContractTest(unittest.TestCase):
    def test_curated_cli_packages_reuse_signed_catalog(self):
        source = CATALOG.read_text()
        self.assertIn('pkg("codex", "Codex CLI"', source)
        self.assertIn('pkg("aichat", "AIChat"', source)
        self.assertIn('featured.firstOrNull', source[source.index('fun search('):])
        self.assertIn('runPackage(Operation.INSTALL, selected.id, selected.version)', source)

    def test_cli_packages_appear_in_a_distinct_shelf_and_use_normal_install(self):
        source = PAGE.read_text()
        self.assertIn('filtered.partition', source)
        self.assertIn('plugin_packages_ai_cli', source)
        self.assertEqual(source.count('runtime.installPackage(readyCandidate)'), 1)
