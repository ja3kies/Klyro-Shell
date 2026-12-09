from pathlib import Path
import unittest
from tools.klyro_settings_test_sources import read_settings_sources

APP = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
UI = APP / "ui"
SETTINGS = read_settings_sources(UI)

class ToolbeltStatePolishTest(unittest.TestCase):
    def test_find_and_select_are_labeled_and_available_only_for_output(self):
        pane = (UI / "TerminalPane.kt").read_text()
        for name, end in (("findKey", "clearKey"), ("selectKey", "leftKey")):
            key = pane.split("val " + name + ":", 1)[1].split("val " + end + ":", 1)[0]
            if name == "selectKey":
                self.assertIn("glyph = R.drawable.klyro_select_output", key)
            else:
                self.assertNotIn("glyph =", key)
            self.assertIn("enabled = canSelect", key)
        self.assertIn("active = showTranscriptSearch", pane)
        self.assertIn("active = selectedOutput != null", pane)
        self.assertIn("padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp)", pane)

    def test_paste_and_clear_have_truthful_independent_availability(self):
        pane = (UI / "TerminalPane.kt").read_text()
        paste = pane.split("val pasteKey:", 1)[1].split("val selectKey:", 1)[0]
        clear = pane.split("val clearKey:", 1)[1].split("val homeKey:", 1)[0]
        self.assertIn("clipboardAvailable", paste)
        self.assertNotIn("active =", paste)
        self.assertIn("activeTranscriptRows ?: 0) > 0", clear)
        self.assertIn("canSendKeys", clear)
        self.assertIn("cautionOnPress = true", clear)
        key = pane.split("internal fun TerminalExtraKey(", 1)[1]
        self.assertIn("held || recentPress", key)
        self.assertIn("copy(alpha = KLYRO_TOUCH_PRESS_ALPHA)", key)
        self.assertIn(".compositeOver(baseKeyBackground)", key)
        self.assertIn("if (held && enabled && holdHint)", key)
        self.assertIn("delay(400)", key)
        self.assertIn("!enabled -> ShortcutState.INACTIVE", key)
        self.assertIn("cautionHeld -> colors.warningInk", key)
        self.assertIn("if (cautionHeld) colors.warningContainer", key)
        self.assertIn("focused && enabled", key)

    def test_dock_exit_is_interruptible_without_per_frame_geometry(self):
        dock = (UI / "KlyroTerminalKeyDock.kt").read_text()
        self.assertIn("Animatable(if (expanded) 1f else 0f)", dock)
        self.assertIn("if (!expanded) pagesMounted = false", dock)
        self.assertIn("PointerEventPass.Initial", dock)
        self.assertNotIn("reveal.snapTo(0f)", dock)
        self.assertNotIn("animateContentSize", dock)
        morph = (UI / "KlyroStateMotion.kt").read_text().split("internal fun KlyroKeyboardMorph(", 1)[1]
        self.assertIn("R.drawable.hugeicons_keyboard", morph)
        self.assertIn("Modifier.size(20.dp)", morph)
        self.assertNotIn("scaleY", morph)

    def test_session_drawer_uses_hugeicons_sidebar_toggle(self):
        pane = (UI / "TerminalPane.kt").read_text()
        drawer = pane.split("val drawerButton:", 1)[1].split("Column(", 1)[0]
        self.assertIn("showSessionDrawer = true", drawer)
        self.assertIn("R.drawable.hugeicons_sidebar_left_01", drawer)
        icon = (APP.parents[2] / "res/drawable/hugeicons_sidebar_left_01.xml").read_text()
        self.assertIn("android:viewportWidth=\"24\"", icon)
        self.assertIn("android:strokeWidth=\"1.5\"", icon)

    def test_secondary_actions_share_tonal_button_not_gray_outline(self):
        shared = (UI / "KlyroUiComponents.kt").read_text().split("internal fun KlyroSecondaryButton(", 1)[1]
        self.assertIn("FilledTonalButton(", shared)
        self.assertIn("disabledContainerColor", shared)
        self.assertIn("collectIsFocusedAsState", shared)
        self.assertIn("collectIsPressedAsState", shared)
        for path in [APP / "MainActivity.kt", UI / "KlyroPinnedCommands.kt",
                     UI / "KlyroSettingsSheet.kt", UI / "KlyroPluginsPage.kt", UI / "KlyroUpdateCenter.kt"]:
            source = SETTINGS if path == UI / "KlyroSettingsSheet.kt" else path.read_text()
            self.assertIn("KlyroSecondaryButton(", source)
            self.assertNotIn("OutlinedButton(", source)

if __name__ == "__main__":
    unittest.main()

