"""Android launcher alias switching contracts for Klyro."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/oryn/terminal/ui"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"

class LauncherAliasHardening(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = (UI / "KlyroBrandChoice.kt").read_text()
        cls.settings = read_settings_sources(UI)
        cls.manifest = MANIFEST.read_text()

    def test_default_launcher_remains_explicit(self):
        self.assertIn('android:name="com.oryn.terminal.LauncherB"', self.manifest)
        self.assertIn('android:name="com.oryn.terminal.LauncherA"', self.manifest)
        self.assertIn('android:name="com.oryn.terminal.LauncherRibbon"', self.manifest)

    def test_android_manifest_defaults_are_not_mistaken_for_disabled(self):
        self.assertIn("else -> manifestDefault", self.source)
        self.assertIn("manifestDefault = choice == DEFAULT", self.source)

    def test_both_enabled_is_not_verified(self):
        self.assertIn("}.singleOrNull()?.key", self.source)

    def test_switch_verifies_actual_os_alias(self):
        self.assertIn("verifiedChoice(context) == choice", self.source)

    def test_switches_are_serialized(self):
        self.assertIn("@Synchronized", self.source)

    def test_older_android_enables_replacement_before_disabling_active(self):
        order = self.source.index("states.entries.sortedByDescending")
        applied = self.source.index("pm.setComponentEnabledSetting(aliases.getValue(id), state, flags)")
        self.assertLess(order, applied)

    def test_failed_switch_restores_component_states(self):
        self.assertIn("aliases.mapValues { (_, component) -> pm.getComponentEnabledSetting(component) }", self.source)
        self.assertIn("setStates(pm, aliases, before)", self.source)
        self.assertIn("if (!switched)", self.source)

    def test_launcher_state_uses_android_without_a_second_preference(self):
        self.assertNotIn("getSharedPreferences", self.source)
        self.assertIn("verifiedChoice(context) == choice", self.source)

    def test_old_alias_is_not_repeatedly_switched(self):
        self.assertIn("val alreadySelected = KlyroBrandChoice.isVerifiedSelection(context, choice)", self.settings)
        self.assertIn("enabled = !brandUpdating && !brandChecking", self.settings)

    def test_ui_reflects_actual_os_state_after_attempt(self):
        self.assertIn("Triple(succeeded, KlyroBrandChoice.confirmedSelection(context), !alreadySelected)", self.settings)
        self.assertIn("selectedBrand = actual", self.settings)
        self.assertIn("withContext(Dispatchers.IO)", self.settings)

    def test_device_launcher_refresh_limitation_is_explained(self):
        release_labels = (MANIFEST.parent / "res/values/launcher_ribbon.xml").read_text()
        gallery = (UI / "KlyroLauncherIconGallery.kt").read_text()
        self.assertIn("Your launcher may take a moment to refresh.", release_labels)
        self.assertIn("R.string.launcher_icon_home_note", gallery)

    def test_launcher_picker_icon_fits_and_about_avoids_duplicate_logo(self):
        gallery = (UI / "KlyroLauncherIconGallery.kt").read_text()
        self.assertIn("val size = 68.dp", gallery)
        self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", gallery)
        about = self.settings.split('internal fun KlyroAboutSettingsSection(', 1)[1]
        self.assertNotIn('contentDescription = "Klyro Shell logo"', about)
        self.assertNotIn("ic_klyro_brand_a", about)

    def test_ribbon_expression_is_only_triggered_by_a_new_confirmed_choice(self):
        self.assertIn("brandChanged && motionEnabled && choice == KlyroBrandChoice.RIBBON", self.settings)
        self.assertIn("brandSwitchError = !ok || actual != choice", self.settings)
        gallery = (UI / "KlyroLauncherIconGallery.kt").read_text()
        self.assertIn("if (ribbonWinkEvent != lastWinkEvent)", gallery)
        self.assertIn("wink = motionEnabled && ribbonWinks && active", gallery)


if __name__ == "__main__":
    unittest.main()
