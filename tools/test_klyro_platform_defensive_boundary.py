"""Platform contracts checked on the source manifest; device integration is separate."""
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "app/src/main"
A = "{http://schemas.android.com/apk/res/android}"
MANIFEST = ET.parse(MAIN / "AndroidManifest.xml").getroot()
APP = MANIFEST.find("application")
XML = MAIN / "res/xml"
BACKUP_DOMAINS = {"root", "file", "database", "sharedpref", "external",
                  "device_root", "device_file", "device_database", "device_sharedpref"}


class PlatformDefensiveBoundary(unittest.TestCase):
    def test_activity_target_is_not_a_direct_public_entry(self):
        target = APP.find("./activity[@%s='.MainActivity']" % (A + "name"))
        self.assertEqual(target.get(A + "exported"), "false")

    def test_launcher_aliases_exist_and_have_only_launcher_route(self):
        aliases = [a for a in APP.findall("activity-alias") if a.get(A + "targetActivity") == ".MainActivity"]
        self.assertEqual({a.get(A + "name") for a in aliases},
                         {"com.oryn.terminal.LauncherA", "com.oryn.terminal.LauncherB",
                          "com.oryn.terminal.LauncherRibbon", "com.oryn.terminal.LauncherAMono",
                          "com.oryn.terminal.LauncherBMono", "com.oryn.terminal.LauncherRibbonMono"})
        for alias in aliases:
            with self.subTest(alias=alias.get(A + "name")):
                self.assertEqual(alias.get(A + "targetActivity"), ".MainActivity")
                self.assertEqual([x.get(A + "name") for x in alias.findall("intent-filter/action")],
                                 ["android.intent.action.MAIN"])
                self.assertEqual([x.get(A + "name") for x in alias.findall("intent-filter/category")],
                                 ["android.intent.category.LAUNCHER"])

    def test_only_launchers_and_the_scoped_file_alias_are_public(self):
        exported = [node for node in APP if node.get(A + "exported") == "true"]
        self.assertTrue(exported)
        self.assertEqual({node.tag for node in exported}, {"activity-alias"})
        self.assertEqual({a.get(A + "targetActivity") for a in exported},
                         {".MainActivity", ".KlyroOpenTextActivity"})
        self.assertEqual(len([a for a in exported if a.get(A + "targetActivity") != ".MainActivity"]), 1)

    def test_public_file_alias_does_not_expose_main_or_accept_web_or_arbitrary_files(self):
        receiver = next(a for a in APP.findall("activity-alias")
                        if a.get(A + "name") == ".KlyroOpenTextReceiver")
        target = next(a for a in APP.findall("activity")
                      if a.get(A + "name") == ".KlyroOpenTextActivity")
        self.assertEqual(target.get(A + "exported"), "false")
        self.assertEqual(receiver.get(A + "targetActivity"), ".KlyroOpenTextActivity")
        self.assertEqual(receiver.get(A + "exported"), "true")
        filters = receiver.findall("intent-filter")
        self.assertEqual(len(filters), 1)
        self.assertEqual([x.get(A + "name") for x in filters[0].findall("action")], ["android.intent.action.VIEW"])
        self.assertEqual([x.get(A + "name") for x in filters[0].findall("category")], ["android.intent.category.DEFAULT"])
        data = filters[0].findall("data")
        self.assertEqual({x.get(A + "scheme") for x in data if x.get(A + "scheme")}, {"content"})
        mime = {x.get(A + "mimeType") for x in data if x.get(A + "mimeType")}
        self.assertEqual(mime, {"text/*", "application/json", "application/xml", "application/javascript",
                                "application/yaml", "application/x-yaml", "application/toml",
                                "application/x-kotlin", "application/x-kotlin-script", "application/octet-stream"})
        source = (MAIN / "java/com/oryn/terminal/KlyroOpenTextActivity.kt").read_text()
        self.assertIn("checkUriPermission(uri", source)
        self.assertIn("Intent.FLAG_GRANT_READ_URI_PERMISSION", source)
        self.assertNotIn("takePersistableUriPermission", source)
        self.assertNotIn("Runtime.getRuntime()", source)

    def test_android_http_cleartext_disabled(self):
        self.assertEqual(APP.get(A + "usesCleartextTraffic"), "false")

    def test_storage_opt_in_leaves_other_permissions_unchanged(self):
        self.assertEqual({p.get(A + "name") for p in MANIFEST.findall("uses-permission")}, {
            "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.FOREGROUND_SERVICE", "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE"})
        for node in MANIFEST.findall("uses-permission"):
            if node.get(A + "name") in {"android.permission.READ_EXTERNAL_STORAGE",
                                        "android.permission.WRITE_EXTERNAL_STORAGE"}:
                self.assertEqual(node.get(A + "maxSdkVersion"), "28")

    def test_updater_provider_is_private_and_cache_only(self):
        provider = APP.find("provider")
        self.assertEqual(provider.get(A + "exported"), "false")
        self.assertEqual(provider.get(A + "grantUriPermissions"), "true")
        rules = ET.parse(XML / "klyro_update_file_paths.xml").getroot()
        self.assertEqual([(child.tag, child.get("path")) for child in rules],
                         [("cache-path", "updates/")])

    def test_cloud_backup_excludes_every_private_domain(self):
        cloud = ET.parse(XML / "klyro_data_extraction_rules.xml").getroot().find("cloud-backup")
        self.assertEqual({r.get("domain") for r in cloud.findall("exclude") if r.get("path") == "."}, BACKUP_DOMAINS)
        self.assertEqual(APP.get(A + "allowBackup"), "false")
        self.assertEqual(APP.get(A + "fullBackupContent"), "false")

    def test_device_transfer_excludes_every_private_domain(self):
        transfer = ET.parse(XML / "klyro_data_extraction_rules.xml").getroot().find("device-transfer")
        self.assertEqual({r.get("domain") for r in transfer.findall("exclude") if r.get("path") == "."}, BACKUP_DOMAINS)

    def test_installer_handoff_cannot_bypass_validation_by_public_api(self):
        source = (MAIN / "java/com/oryn/terminal/updates/KlyroUpdateInstaller.kt").read_text()
        self.assertIn("private fun openInstaller", source)
        self.assertIn("UpdateCachePolicy.isPrivateApk(context.cacheDir, file)", source)
        entry = source.split("suspend fun install(", 1)[1].split("fun validate(", 1)[0]
        self.assertLess(entry.index("validate(context, file, candidate)"), entry.index("openInstaller(context, file)"))


if __name__ == "__main__":
    unittest.main()
