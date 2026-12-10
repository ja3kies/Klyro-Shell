"""A brand change must not change the Android update identity."""
from pathlib import Path
import unittest
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app"
ANDROID = "{http://schemas.android.com/apk/res/android}"


class KopaDisplayIdentityTest(unittest.TestCase):
    def test_application_label_launcher_variants_and_open_with_share_the_public_name(self):
        manifest = ET.parse(APP / "src/main/AndroidManifest.xml")
        app = manifest.find("application")
        self.assertEqual(app.get(ANDROID + "label"), "@string/app_name")
        aliases = app.findall("activity-alias")
        launcher = [a for a in aliases if a.get(ANDROID + "name", "").startswith("com.oryn.terminal.Launcher")]
        external = [a for a in aliases if a.get(ANDROID + "name") == ".KlyroOpenTextReceiver"]
        self.assertEqual(len(launcher), 6)
        self.assertEqual(len(external), 1)
        self.assertTrue(all(a.get(ANDROID + "label") == "@string/app_name" for a in launcher + external))
        resource = ET.parse(APP / "src/main/res/values/app_brand.xml")
        self.assertEqual(resource.find("./string[@name='app_name']").text, "Kopa")

    def test_existing_installation_and_provider_identity_stay_unchanged(self):
        build = (APP / "build.gradle.kts").read_text()
        self.assertIn('applicationId = "com.klyro.shell"', build)
        self.assertIn('namespace = "com.oryn.terminal"', build)
        xml = (APP / "src/main/AndroidManifest.xml").read_text()
        self.assertIn('${applicationId}.updates', xml)
        self.assertIn('android:allowBackup="false"', xml)


if __name__ == "__main__":
    unittest.main()
