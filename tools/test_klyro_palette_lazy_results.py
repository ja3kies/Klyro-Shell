"""All command rows must be individually lazy, not an eager column inside one item."""
from pathlib import Path
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"
SECTION = (UI / "KlyroDevToolsSection.kt").read_text()
PALETTE = (UI / "KlyroCommandPalette.kt").read_text()

class PaletteLazyResults(unittest.TestCase):
    def test_shared_lazy_list(self):
        self.assertIn("LazyColumn(state = listState", SECTION)
        self.assertIn('items(filtered, key = { "devtools:entry:" + it.id })', SECTION)
        self.assertIn("prefix = {", PALETTE)
        self.assertIn("listState = resultsScroll", PALETTE)
        self.assertNotIn("filtered.take(visibleLimit)", SECTION)

    def test_async_discovery_does_not_reset_scroll(self):
        self.assertIn("LaunchedEffect(query, pinnedOnly, availableOnly)", PALETTE)
        self.assertNotIn("LaunchedEffect(query, pinnedOnly, availableOnly, filteredDevTools.size)", PALETTE)
