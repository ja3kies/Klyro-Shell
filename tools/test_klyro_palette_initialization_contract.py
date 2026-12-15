"""Keep fallible initialization after the state it mutates."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = (ROOT / "app/src/main/java/com/oryn/terminal/plugins/KlyroDevToolsStore.kt").read_text()


class PaletteInitializationContract(unittest.TestCase):
    def test_custom_store_initializes_error_delegates_before_read(self):
        custom = SOURCE.split("class KlyroDevToolsStore", 1)[1].split("enum class KlyroDevToolFavoriteScope", 1)[0]
        read = custom.index("var custom by mutableStateOf(read())")
        self.assertLess(custom.index("var readFailed by mutableStateOf(false)"), read)
        self.assertLess(custom.index("var lastError by mutableStateOf<String?>(null)"), read)

    def test_favorite_store_initializes_error_delegate_before_read(self):
        favorites = SOURCE.split("class KlyroDevToolFavoritesStore", 1)[1]
        self.assertLess(favorites.index("var readFailed by mutableStateOf(false)"),
                        favorites.index("var favorites by mutableStateOf(read())"))
