import unittest
from pathlib import Path


UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"


class TerminalFrameMotionContract(unittest.TestCase):
    def test_decoration_is_behind_viewport_without_touch_or_layout_changes(self):
        pane = (UI / "TerminalPane.kt").read_text()
        backdrop = pane[pane.index("    val drawerButton:"):pane.index("        val finishedMessage =")]
        self.assertRegex(backdrop, r"(?s)\.background\(TerminalBackground\).*?terminalFrameBackdrop\(")
        self.assertRegex(backdrop, r"(?s)\.background\(TerminalSurface\).*?terminalFrameBackdrop\(")
        viewport = pane[pane.index("// A single consistently clipped surface"):pane.index("factory = { context ->", pane.index("// A single consistently clipped surface"))]
        self.assertRegex(viewport, r"(?s)\.padding\(horizontal = 8.dp, vertical = 2.dp\).*?\.background\(terminalCanvas\)")
        self.assertNotIn("terminalFrameBackdrop", viewport)
        self.assertIn("AndroidView(", viewport)

    def test_appearance_picker_is_separate_from_accent_palette(self):
        sheet = (UI / "KlyroSettingsSheet.kt").read_text()
        options = sheet.split('KlyroAppearanceGroup("Terminal controls")', 1)[1].split('KlyroAppearanceGroup("Terminal text")', 1)[0]
        self.assertIn("TerminalFrameMotifPicker()", options)
