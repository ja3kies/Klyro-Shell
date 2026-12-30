"""Regression for bottom-sheet accessibility found in Pixel QA archive."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest

ROOT = Path(__file__).resolve().parents[1]
SETTINGS = read_settings_sources(ROOT / "app/src/main/java/com/oryn/terminal/ui")
SHARED_SHEETS = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroUiComponents.kt").read_text()

class SettingsBottomInsets(unittest.TestCase):
    def test_sheet_keeps_bottom_actions_above_gesture_navigation(self):
        self.assertIn("import androidx.compose.foundation.layout.navigationBarsPadding", SETTINGS)
        fragment = SETTINGS.split('KlyroSheet(onDismissRequest = onDismiss, dismissEnabled = canDismissSheet,', 1)[1]
        self.assertIn('.navigationBarsPadding()', fragment.split('when (section)',1)[0])
        self.assertIn('.verticalScroll(scroll)', fragment.split('when (section)',1)[0])

    def test_long_sheets_start_expanded_without_partial_detent(self):
        sheet = SHARED_SHEETS.split("internal fun KlyroSheet(", 1)[1].split(
            "internal fun KlyroSheetTitle(", 1)[0]
        self.assertIn("skipPartiallyExpanded = true,", sheet)
        self.assertIn("sheetState = sheetState", sheet)
        self.assertIn("dragHandle = if (dismissEnabled && showDragHandle)", sheet)
        self.assertIn("dismissal.dismiss(enabled.value, !sheetState.isVisible)", sheet)

    def test_sheet_does_not_draw_a_stroke_before_the_native_drag_offset(self):
        sheet = SHARED_SHEETS.split("internal fun KlyroSheet(", 1)[1].split(
            "internal fun KlyroSheetTitle(", 1)[0]
        self.assertIn('modifier = Modifier.testTag("klyro-modal-sheet")', sheet)
        self.assertIn("containerColor = colors.sheet", sheet)
        self.assertIn("shape = outlineShape", sheet)
        self.assertNotIn(".border(", sheet,
                         "A caller border wraps the swipe offset and crosses the panel.")

    def test_bottom_action_has_minimum_touch_height(self):
        section = SETTINGS.split('internal fun KlyroDiagnosticsSettingsSection(', 1)[1].split('internal fun KlyroAboutSettingsSection(', 1)[0]
        self.assertIn('onClick = onRecheckEnvironment', section)
        self.assertIn('.heightIn(min = KlyroUiMetrics.minTouch)', section)

if __name__ == "__main__":
    unittest.main()
