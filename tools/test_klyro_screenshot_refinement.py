"""Contracts from the supplied Home/Explore captures; Android UI tests cover layout."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
HOME = (ROOT / "app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
PLUGINS = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroPluginsPage.kt").read_text()


class ScreenshotRefinementTest(unittest.TestCase):
    def test_home_avoids_repeating_workspace_context_in_brand(self):
        identity = HOME.split('// One scrollable dashboard', 1)[1].split('// A live', 1)[0]
        self.assertNotIn('homeWorkspaceName', identity)
        self.assertIn("HomeSessionSurface(", identity)
        self.assertNotIn('"Android terminal"', identity)
        self.assertIn('KlyroHomeRecentSessionCard(recentSession, recentDirectory, homeWorkspaceName)', HOME)
        self.assertNotIn('"ARM64"', identity)
        self.assertIn('val calmHomeReady =', HOME)
        self.assertIn('stringResource(R.string.home_environment_ready)', HOME)

    def test_plugin_tabs_use_selection_outline_instead_of_primary_action_fill(self):
        self.assertIn('border = if (selected) BorderStroke', PLUGINS)
        self.assertIn('val tabColor by animateColorAsState(if (selected) colors.sheet else colors.key', PLUGINS)
        self.assertIn('color = tabColor', PLUGINS)
        self.assertIn('selectableGroup()', PLUGINS)

    def test_catalog_card_adapts_instead_of_squeezing_action_beside_large_text(self):
        self.assertIn('internal fun KlyroExplorePluginCard(', PLUGINS)
        self.assertIn('maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f', PLUGINS)
        self.assertIn('if (stacked)', PLUGINS)

    def test_read_failure_is_retryable_and_is_not_an_empty_installation(self):
        self.assertIn('var registryReadFailed by remember', PLUGINS)
        self.assertIn('!registryLoading && !registryReadFailed', PLUGINS)
        self.assertIn('onClick = { registryRevision += 1 }', PLUGINS)
        self.assertIn('Text("Retry")', PLUGINS)
        completion = PLUGINS.split('LaunchedEffect(installed, registryLoading, registryReadFailed,', 1)[1]
        self.assertIn('if (registryLoading || registryReadFailed) return@LaunchedEffect', completion)

    def test_only_one_scroll_container_is_active_and_large_text_has_an_escape(self):
        self.assertIn('LocalConfiguration.current.screenHeightDp < 600', PLUGINS)
        self.assertIn('if (scrollWholePage) Modifier.verticalScroll(pageScroll) else Modifier', PLUGINS)
        self.assertIn('if (scrollWholePage) Modifier else Modifier.weight(1f).verticalScroll(pageScroll)', PLUGINS)

    def test_each_bundled_pack_has_a_relevant_icon(self):
        for plugin_id in ['git-review', 'storage', 'project']:
            self.assertIn('"app.klyro.' + plugin_id + '" ->', PLUGINS)


if __name__ == '__main__':
    unittest.main()
