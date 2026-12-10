"""Release gates for B/A launcher identities, smart ALL and expanded safe plugin packs."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/oryn/terminal"
RES = ROOT / "app/src/main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"


class DualBrandSmartAllTest(unittest.TestCase):
    def test_launcher_aliases_have_exclusive_default(self):
        app = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot().find("application")
        aliases = {a.attrib[ANDROID + "name"]: a for a in app.findall("activity-alias")}
        self.assertEqual(aliases["com.oryn.terminal.LauncherB"].attrib[ANDROID + "enabled"], "true")
        self.assertEqual(aliases["com.oryn.terminal.LauncherA"].attrib[ANDROID + "enabled"], "false")
        self.assertEqual(aliases["com.oryn.terminal.LauncherRibbon"].attrib[ANDROID + "enabled"], "false")
        for name, icon in (
            ("com.oryn.terminal.LauncherB", "b"),
            ("com.oryn.terminal.LauncherA", "a"),
            ("com.oryn.terminal.LauncherRibbon", "ribbon"),
        ):
            mono_alias = aliases[name + "Mono"]
            self.assertEqual(mono_alias.attrib[ANDROID + "enabled"], "false")
            self.assertEqual(mono_alias.attrib[ANDROID + "targetActivity"], ".MainActivity")
            self.assertEqual(mono_alias.attrib[ANDROID + "icon"], f"@mipmap/ic_launcher_brand_{icon}_mono")
            self.assertEqual(mono_alias.attrib[ANDROID + "roundIcon"], mono_alias.attrib[ANDROID + "icon"])
            alias = aliases[name]
            self.assertEqual(alias.attrib[ANDROID + "targetActivity"], ".MainActivity")
            self.assertEqual(alias.attrib[ANDROID + "icon"], "@mipmap/ic_launcher_brand_" + icon)
            self.assertIsNotNone(alias.find("intent-filter"))
            root = ET.parse(RES / ("mipmap-anydpi-v26/ic_launcher_brand_" + icon + ".xml")).getroot()
            self.assertEqual(root.tag, "adaptive-icon")
            layer = "ic_klyro_launcher_foreground" if icon == "b" else "ic_klyro_brand_" + icon
            mono = {"b": "ic_klyro_mark_monochrome", "a": "ic_klyro_animal_monochrome",
                    "ribbon": "ic_klyro_ribbon_monochrome"}[icon]
            explicit = ET.parse(RES / f"mipmap-anydpi-v26/ic_launcher_brand_{icon}_mono.xml").getroot()
            self.assertEqual(explicit.find("background").get(ANDROID + "drawable"),
                             "@color/launcher_icon_mono_background")
            for tag in ("foreground", "monochrome"):
                self.assertEqual(explicit.find(tag).get(ANDROID + "drawable"), "@drawable/" + mono)
            silhouette = ET.parse(RES / f"drawable/{mono}.xml").getroot()
            self.assertEqual({p.get(ANDROID + "fillColor") for p in silhouette.iter("path")}, {"#FFFFFFFF"})
            for tag, drawable in (("foreground", layer), ("monochrome", mono)):
                self.assertEqual(root.find(tag).attrib[ANDROID + "drawable"], "@drawable/" + drawable)
                self.assertEqual(ET.parse(RES / f"drawable/{drawable}.xml").getroot().tag,
                                 "vector")

    def test_ribbon_uses_default_background_and_keeps_prompt_in_themed_silhouette(self):
        adaptive = ET.parse(RES / "mipmap-anydpi-v26/ic_launcher_brand_ribbon.xml").getroot()
        self.assertEqual(adaptive.find("background").get(ANDROID + "drawable"),
                         "@drawable/ic_klyro_launcher_background")
        def paths(drawable):
            return {p.get(ANDROID + "name"): p for p in
                    ET.parse(RES / f"drawable/{drawable}.xml").getroot().findall("group/path")}
        regular, mono = paths("ic_klyro_brand_ribbon"), paths("ic_klyro_ribbon_monochrome")
        for fold in ("back_fold", "front_ribbon"):
            self.assertEqual(regular[fold].get(ANDROID + "pathData"), mono[fold].get(ANDROID + "pathData"))
        outline = " ".join(regular[name].get(ANDROID + "pathData") for name in ("terminal_fold", "terminal_prompt"))
        self.assertEqual(mono["terminal_fold"].get(ANDROID + "pathData"), outline)
        self.assertEqual(mono["terminal_fold"].get(ANDROID + "fillType"), "evenOdd")

    def test_brand_switch_is_persisted_only_on_success(self):
        source = (SRC / "ui/KlyroBrandChoice.kt").read_text()
        self.assertIn("setComponentEnabledSettings(", source)
        self.assertIn("PackageManager.DONT_KILL_APP", source)
        self.assertIn("if (!switched)", source)
        self.assertIn("fun selected(context: Context)", source)
        self.assertIn("aliases.mapValues { (_, component) -> pm.getComponentEnabledSetting(component) }", source)
        self.assertIn("verifiedChoice(context) == choice", source)

    def test_selection_and_paste_have_dedicated_actions(self):
        source = (SRC / "ui/TerminalPane.kt").read_text()
        method = source.split("fun selectTerminalOutput(expectedSelection: Boolean)", 1)[1].split("// Fit seven", 1)[0]
        self.assertIn("selectedOutput = TerminalActionPolicy.selectionTail(output)", method)
        self.assertIn("pasteClipboard()", method)
        self.assertNotIn("No terminal output to select", method)
        paste = source.split("val pasteKey:", 1)[1].split("val selectKey:", 1)[0]
        select = source.split("val selectKey:", 1)[1].split("val leftKey:", 1)[0]
        self.assertIn('TerminalExtraKey("PASTE"', paste)
        self.assertIn("pasteClipboard()", paste)
        self.assertIn('TerminalExtraKey("SELECT"', select)
        self.assertIn("selectTerminalOutput(expectedSelection = true)", select)
        self.assertNotIn("pasteClipboard()", select)
        self.assertIn("clipboardAvailable", source)
        self.assertIn("ShortcutState { ACTIVE, HOLD, INACTIVE, DEFAULT }", source)

    def test_six_plugins_are_curated_and_whitelisted(self):
        source = (SRC / "plugins/KlyroPluginManager.kt").read_text()
        for name in ("app.klyro.git", "app.klyro.files", "app.klyro.system",
                     "app.klyro.git-review", "app.klyro.storage", "app.klyro.project"):
            self.assertIn('"' + name + '"', source)
        self.assertIn("readOnlyCommands.contains(value)", source)
        self.assertIn("safePackageSearch.matches(value)", source)
        self.assertIn("MAX_PLUGINS = 12", source)

    def test_settings_and_home_use_selected_mark(self):
        home = (SRC / "MainActivity.kt").read_text()
        settings = (SRC / "ui/KlyroSettingsSheet.kt").read_text()
        gallery = (SRC / "ui/KlyroLauncherIconGallery.kt").read_text()
        for mark in ("ic_klyro_brand_a", "ic_klyro_launcher_foreground", "ic_klyro_brand_ribbon"):
            self.assertNotIn(mark, home)
            self.assertIn(mark, gallery)
        self.assertIn("KlyroBrandChoice.select(context, choice)", settings)


if __name__ == "__main__":
    unittest.main()
