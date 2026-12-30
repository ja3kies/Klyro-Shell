"""Regression wiring for motion ported from PR #52; rendered behavior is tested on Android."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
def read(name):
    return (ROOT / name).read_text()

class MotionRestorationTest(unittest.TestCase):
    def test_terminal_press_effects_are_static_with_reduced_motion(self):
        for file, target in (
            ("KlyroTerminalSessionTab.kt", "if (motionEnabled && pressed) .96f else 1f"),
            ("TerminalPane.kt", "if (motion && held && enabled) .98f else 1f"),
        ):
            with self.subTest(file=file):
                source = (Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui" / file).read_text()
                self.assertIn(target, source)

    def test_home_keeps_immediate_primary_action_and_motion_on_visual_content(self):
        home = read("MainActivity.kt")
        for marker in ("HomeSessionSurface(", 'klyroPressScale(launchPressed)', 'KlyroHomePixelCover('):
            self.assertIn(marker, home)
        self.assertIn("onClick = onLaunch", home)
        self.assertIn("interactionSource = launchSource", home)

    def test_entrance_never_hides_touchable_content(self):
        motion = read("ui/motion/KlyroMotion.kt").split("fun Modifier.klyroStaggeredEntrance", 1)[1]
        self.assertNotIn("alpha =", motion)
        self.assertIn("index.coerceIn(0, 5) * 24L", motion)
        self.assertIn("if (motion)", motion)
        self.assertIn("6.dp.toPx()", motion)

    def test_settings_and_plugins_and_workspaces_restore_motion(self):
        self.assertIn("slider-drag-feedback", read("ui/KlyroUiComponents.kt"))
        self.assertIn("workspace-selection", read("ui/KlyroWorkspaceSheet.kt"))
        self.assertIn("theme-preview-label", read("ui/KlyroThemePreviewCard.kt"))
        plugins = read("ui/KlyroPluginsPage.kt")
        for marker in ("plugin-tab-background", "plugin-tab-ink", "installed-${plugin.id}", "explore-${plugin.id}"):
            self.assertIn(marker, plugins)

    def test_shape_transitions_preserve_selection_semantics_and_reduced_motion(self):
        preview = read("ui/KlyroThemePreviewCard.kt")
        self.assertIn("theme-preview-selection", preview)
        self.assertIn("theme-preview-corner", preview)
        self.assertIn("selected = active", preview)
        self.assertIn("if (motion) tween(240) else snap()", preview)
        settings = read_settings_sources(ROOT / "ui")
        self.assertIn("monochrome-chevron", settings)
        self.assertIn("selected = active", settings)
        self.assertIn("else androidx.compose.animation.core.snap()", settings)
        plugins = read("ui/KlyroPluginsPage.kt")
        self.assertIn("plugin-tab-corner", plugins)
        self.assertIn("RoundedCornerShape(tabCorner)", plugins)
        self.assertIn("this.selected = selected", plugins)

    def test_system_motion_is_shared_and_press_is_immediate(self):
        cover = read("KlyroHomePixelCover.kt")
        self.assertIn("LocalKlyroMotionEnabled.current?.let { return it }", cover)
        home = read("MainActivity.kt")
        self.assertIn("LocalKlyroMotionEnabled provides motionEnabled", home)
        press = read("ui/motion/KlyroMotion.kt").split("fun Modifier.klyroStaggeredEntrance", 1)[0]
        self.assertIn("if (!motion || pressed) snap() else spring(", press)
        self.assertIn("if (enabled && motion) scale else 1f", press)

    def test_switch_press_does_not_scale_with_reduced_motion_or_tween_while_held(self):
        switch = read("ui/KlyroStateMotion.kt").split("fun KlyroAnimatedSwitchRow(", 1)[1]
        press = switch.split("val thumbScale by animateFloatAsState(", 1)[1].split('label = "switchPress"', 1)[0]
        self.assertIn("motionEnabled && pressed", press)
        self.assertIn("if (!motionEnabled || pressed) snap() else spring(", " ".join(press.split()))

    def test_slider_stretches_only_visual_thumb_on_drag(self):
        shared = read("ui/KlyroUiComponents.kt")
        self.assertIn("scaleX = thumbScale", shared)
        self.assertIn("scaleY = 1f - (thumbScale - 1f) * .35f", shared)
        self.assertIn("interactionSource = interactionSource", shared)
        self.assertIn("modifier.heightIn(min = KlyroUiMetrics.minTouch)", shared)

if __name__ == "__main__":
    unittest.main()
