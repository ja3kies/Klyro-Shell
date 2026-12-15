"""Plugins visual hierarchy and navigation accessibility contract."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
CODE = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroPluginsPage.kt").read_text()
COMPONENTS = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroUiComponents.kt").read_text()


class PluginCompactCatalogTest(unittest.TestCase):
    def test_header_does_not_repeat_screen_type(self):
        self.assertIn('Text(title, fontSize = 24.sp', CODE)
        entry = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroInstallablePluginsPage.kt").read_text()
        self.assertEqual(entry.count('Text(stringResource(R.string.plugin_catalog_title),'), 1)
        self.assertIn('style = MaterialTheme.typography.headlineMedium, color = colors.foreground', entry)
        for folder in ('values', 'values-fr'):
            strings = (ROOT / 'app/src/main/res' / folder / 'plugin_search.xml').read_text()
            self.assertIn('<string name="plugin_catalog_title">Plugins</string>', strings)
        self.assertNotIn('Make the terminal yours, or add tools to Private Termux.', entry)
        self.assertNotIn('Text("Details")', entry)
        self.assertNotIn('Text("Shortcuts")', entry)
        self.assertIn('CatalogRow(entry, status, !busy)', entry)
        self.assertNotIn('"LOCAL EXTENSIONS"', CODE)
        self.assertIn(
            'Offline packs · commands run only when you choose.',
            CODE,
        )

    def test_catalog_has_compact_scannable_cards(self):
        catalog = CODE.rsplit('visible.forEachIndexed { index, plugin ->', 1)[1].split(
            'Surface(color = colors.chrome,', 1
        )[0]
        self.assertIn('KlyroExplorePluginCard(', catalog)
        card = CODE.split('internal fun KlyroExplorePluginCard(', 1)[1].split(
            'private fun PluginHeading(', 1
        )[0]
        self.assertIn('PluginHeading(', card)
        self.assertIn('KlyroCounts.of(plugin.commands.size, "command")', card)
        self.assertIn('Modifier.weight(1f)', card)
        self.assertNotIn('commands · Offline', card)
        self.assertIn('KlyroSecondaryButton(', card)
        self.assertIn('Text("Installed", color = colors.foreground', card)
        self.assertIn('Text("Review")', card)
        self.assertNotIn('enabled && !isInstalled', card)
        self.assertIn('"Review and add ${plugin.name}"', card)
        self.assertIn('pendingBundledId = plugin.id', catalog)
        self.assertNotIn('ButtonDefaults.buttonColors(containerColor = colors.accent', catalog)
        self.assertIn('horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)', card)
        self.assertIn('modifier = modifier.fillMaxWidth()', CODE)

    def test_confirmation_is_required_for_local_bundled_add(self):
        self.assertIn('pendingBundledId?.let { id ->', CODE)
        self.assertIn('title = { Text("Add ${record.name}?") }', CODE)
        self.assertIn('manager.installBundled(id)', CODE)
        self.assertIn('Text("Cancel")', CODE)

    def test_empty_installed_state_uses_a_primary_discovery_action(self):
        empty_state = COMPONENTS.split('internal fun KlyroEmptyState(', 1)[1].split(
            '/** iOS-inspired restrained slider', 1
        )[0]
        self.assertIn('KlyroPrimaryButton(onClick = onAction)', empty_state)
        self.assertIn('Text(actionLabel, fontWeight = FontWeight.SemiBold)', empty_state)
        shared = (ROOT / 'app/src/main/java/com/oryn/terminal/ui/KlyroActionButtons.kt').read_text()
        self.assertIn('containerColor = colors.accent', shared)
        self.assertIn('heightIn(min = KlyroUiMetrics.minTouch)', shared)
        self.assertNotIn('TextButton(', empty_state)

    def test_reading_registry_does_not_disable_home_navigation(self):
        self.assertIn(
            'onClick = ::navigateBack,\n                enabled = !mutationBusy && !confirmedMutationPending,',
            CODE
        )
        self.assertIn('if (mutationBusy || confirmedMutationPending) return', CODE)
        self.assertIn('BackHandler { navigateBack() }', CODE)


if __name__ == "__main__":
    unittest.main()
