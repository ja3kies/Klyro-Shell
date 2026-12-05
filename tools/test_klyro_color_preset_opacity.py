"""A draft applies its own opacity; a saved shade applies its exact retained ID."""
import unittest
from pathlib import Path
S=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/KlyroColorPickerDialog.kt").read_text()
class PresetOpacityTest(unittest.TestCase):
    def test_draft_opacity_and_saved_application_are_separate(self):
        self.assertIn("onValueChange = { alpha = it }",S)
        self.assertIn("onApply(KlyroColors.customId(argb()))",S)
        library = S.split("fun applyLibraryColor", 1)[1].split("val initialHsv", 1)[0]
        self.assertIn("paletteStore.state.show(swatch).use(swatch.id)", library)
        self.assertIn("onApply(swatch.id)", library)
        self.assertNotIn("argb()", library)
if __name__=="__main__": unittest.main()
