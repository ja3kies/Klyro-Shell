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
        self.assertIn('KlyroInstallableCatalog.knownPackage(entry.id)', source[source.index('fun search('):])
        known_packages = source.split('fun knownPackage(', 1)[1].split('fun pkg(', 1)[0]
        self.assertIn('featured.firstOrNull', known_packages)
        self.assertIn('runPackage(Operation.INSTALL, selected.id, selected.version)', source)

    def test_cli_packages_appear_in_a_distinct_shelf_and_use_normal_install(self):
        source = PAGE.read_text()
        self.assertIn('filtered.partition', source)
        self.assertIn('plugin_packages_ai_cli', source)
        self.assertEqual(source.count('runtime.installPackage(readyCandidate)'), 1)

    def test_reference_cards_do_not_enter_signed_install_metadata(self):
        source = PAGE.read_text()
        catalog = CATALOG.read_text()
        for name in ("Antigravity CLI", "Claude Code", "DeepSeek", "OpenRouter", "OpenCode"):
            self.assertIn(name, source)
            self.assertNotIn(name, catalog)
        self.assertIn('pkg("llama-cpp", "llama.cpp"', catalog)
        self.assertIn('pkg("ollama", "Ollama"', catalog)
        details = source.split('selectedReference?.let', 1)[1].split('selected?.takeIf', 1)[0]
        self.assertIn('uriHandler.openUri(reference.url)', details)
        self.assertNotIn('installPackage', details)
