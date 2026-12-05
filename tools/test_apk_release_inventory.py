import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from apk_release_inventory import RUNTIME_FILES, inventory, sha
from prepare_proot_runtime import NOTICE_DIR, NOTICE_HASHES


class ReleaseInventoryTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)

    def apk(self, *, changed=False, omit=False, omit_notice=False, corrupt_notice=False):
        apk = self.root / "sample.apk"
        manifest = []
        with ZipFile(apk, "w") as archive:
            for path, name in RUNTIME_FILES.items():
                if omit and path == "loader":
                    continue
                package = "proot" if path in ("bin/proot", "loader") else name[0:-3]
                manifest.extend((f"# {package}=1.2", f"{sha(path.encode())} {path}"))
                archive.writestr(f"lib/arm64-v8a/{name}", b"changed" if changed else path.encode())
            archive.writestr("assets/proot/runtime-manifest.txt", "\n".join(manifest))
            if not omit_notice:
                for name in (*NOTICE_HASHES, "SOURCE-PROVENANCE.txt"):
                    content = (NOTICE_DIR / name).read_bytes()
                    archive.writestr(f"assets/proot/licenses/{name}", b"wrong" if corrupt_notice else content)
            archive.writestr("META-INF/example_library.version", "1.0")
        return apk, {"apkSha256": sha(apk.read_bytes()), "packageName": "com.klyro.shell",
                     "versionName": "1.2.3", "commitSha": "a" * 40}

    def test_inventory_contains_verified_runtime_files_and_resolved_graph(self):
        apk, m = self.apk()
        graph = self.root / "graph.tsv"
        graph.write_text("example\tmodule\t1.2.0\n")
        result = inventory(apk, m, graph)
        self.assertEqual(len(result["components"]), 5)
        self.assertEqual(result["components"][-1]["purl"], "pkg:maven/example/module@1.2.0")
        self.assertEqual(result["metadata"]["component"]["hashes"][0]["content"], m["apkSha256"])

    def test_mismatch_and_incomplete_payload_fail_closed(self):
        for kwargs in ({"changed": True}, {"omit": True}):
            apk, m = self.apk(**kwargs)
            with self.subTest(kwargs=kwargs), self.assertRaises(ValueError):
                inventory(apk, m)

    def test_manifest_digest_mismatch_and_empty_graph_fail_closed(self):
        apk, m = self.apk()
        with self.assertRaisesRegex(ValueError, "identity or digest"):
            inventory(apk, dict(m, apkSha256="0" * 64))
        graph = self.root / "graph.tsv"
        graph.touch()
        with self.assertRaisesRegex(ValueError, "Empty"):
            inventory(apk, m, graph)

    def test_missing_or_changed_native_notices_fail_closed(self):
        for kwargs, error in (({"omit_notice": True}, KeyError), ({"corrupt_notice": True}, ValueError)):
            apk, m = self.apk(**kwargs)
            with self.subTest(kwargs=kwargs), self.assertRaises(error):
                inventory(apk, m)
