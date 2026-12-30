import unittest
from pathlib import Path


UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"


class TerminalFrameMotionContract(unittest.TestCase):
    def test_decoration_is_scoped_to_dock_with_solid_distinct_header_and_output(self):
        pane = (UI / "TerminalPane.kt").read_text()
        backdrop = pane[pane.index("    val drawerButton:"):pane.index("        val finishedMessage =")]
        self.assertIn(".background(TerminalBackground)", backdrop)
        self.assertNotIn(".terminalFrameBackdrop(", pane)
        self.assertNotIn(".terminalDockBackdrop(", pane)
        self.assertIn(".background(TerminalSurface)", backdrop)
        self.assertIn("color = Color.Transparent", backdrop)
        self.assertIn("frameScene = frameScene", pane)
        viewport = pane[pane.index("// A single consistently clipped surface"):pane.index("factory = { context ->", pane.index("// A single consistently clipped surface"))]
        self.assertRegex(viewport, r"(?s)\.padding\(horizontal = 8.dp, vertical = 2.dp\).*?\.background\(terminalCanvas\)")
        self.assertNotIn("terminalFrameBackdrop", viewport)
        self.assertIn("AndroidView(", viewport)

    def test_only_the_dock_anchors_the_dimmed_full_width_motif_and_band(self):
        dock = (UI / "KlyroTerminalKeyDock.kt").read_text()
        drawing = (UI / "TerminalFrameBackdrop.kt").read_text()
        self.assertIn("Modifier.fillMaxWidth().terminalDockBackdrop(frameScene, glassEnabled)", dock)
        self.assertIn("if (scene == null || scene.motif == TerminalFrameMotif.OFF) return this", drawing)
        self.assertIn("onGloballyPositioned(scene::onPositioned)", drawing)
        self.assertRegex(drawing, r"(?s)\.terminalFrameBackdrop\(scene\).*?\.padding\(bottom = 8.dp\)")
        self.assertIn("scene.ink.copy(alpha = .24f)", drawing)

    def test_glass_blurs_a_matching_pattern_layer_not_the_dock_controls(self):
        dock = (UI / "KlyroTerminalKeyDock.kt").read_text()
        frost = (UI / "KlyroDockFrost.kt").read_text()
        self.assertIn("KlyroDockPatternUnderlay(frameScene)", dock)
        self.assertLess(dock.index("KlyroDockPatternUnderlay(frameScene)"), dock.index("if (pagesMounted && sideRail)"))
        self.assertNotIn(".blur(", dock)
        self.assertIn(".blur(", frost)
        self.assertIn(".terminalFrameBackdrop(scene, sampleAt = position)", frost)
        self.assertNotIn("compositeOver", frost)

    def test_appearance_picker_is_separate_from_accent_palette(self):
        sheet = (UI / "KlyroSettingsSheet.kt").read_text()
        options = sheet.split('KlyroAppearanceGroup(stringResource(R.string.appearance_terminal_controls))', 1)[1].split('KlyroAppearanceGroup(stringResource(R.string.appearance_terminal_text))', 1)[0]
        self.assertIn("TerminalFrameMotifPicker()", options)
