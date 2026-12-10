"""A pending color deletion keeps its identity through rotation, never auto-deletes."""
import unittest
from pathlib import Path
S=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/KlyroColorPickerDialog.kt").read_text()
class FavoriteDeleteRotationTest(unittest.TestCase):
    def test_confirmation_uses_saveable_hex_not_unparcelable_object(self):
        self.assertIn("var pendingFavoriteDeletionHex by rememberSaveable",S)
        self.assertIn("favorites.firstOrNull { it.hex == pendingFavoriteDeletionHex }",S)
        self.assertIn("onRemove = { pendingFavoriteDeletionHex = it }",S)
        self.assertNotIn("var pendingFavoriteDeletion by remember",S)
        self.assertNotIn("pendingFavoriteDeletion = null",S)
        self.assertNotIn("pendingFavoriteDeletion = favorite.hex",S)
        self.assertIn("commitPalette(paletteStore.state.removeFavorite(favorite.hex))",S)
    def test_confirmation_stays_explicit(self):
        self.assertIn('title = { Text(stringResource(R.string.picker_library_delete_title)) }',S)
        self.assertIn('pendingFavoriteDeletion?.let { favorite ->',S)
if __name__=="__main__": unittest.main()
