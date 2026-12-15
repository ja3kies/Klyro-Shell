import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from stable_candidate import metadata, verify_publication


class StableCandidateTest(unittest.TestCase):
    def test_final_apk_identity_controls_publication(self):
        with tempfile.TemporaryDirectory() as tmp:
            apk = Path(tmp) / "app.apk"
            apk.write_bytes(b"sample")
            good = "package: name='com.klyro.shell' versionCode='42' versionName='1.2.3'"
            self.assertEqual(metadata(apk, good, "a"*40, "v1.2.3")["versionCode"], 42)
            for badging, tag in [(good+"\napplication-debuggable", "v1.2.3"),
                                 (good, "v1.2.4"), (good.replace("klyro", "other"), "v1.2.3")]:
                with self.subTest(tag=tag, badging=badging), self.assertRaises(ValueError):
                    metadata(apk, badging, "a"*40, tag)

    def test_publication_requires_one_approved_bundle(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            apk = root / "klyro-shell.apk"
            update_file = root / "klyro-update.json"
            sbom_file = root / "klyro-sbom.cdx.json"
            apk.write_bytes(b"sample")
            digest = hashlib.sha256(b"sample").hexdigest()
            commit = "a" * 40
            update = dict(packageName="com.klyro.shell", versionCode=42, versionName="1.2.3",
                          commitSha=commit, apkSha256=digest)
            component = dict(type="application", name="com.klyro.shell", version="1.2.3",
                             hashes=[dict(alg="SHA-256", content=digest)])
            sbom = dict(bomFormat="CycloneDX", metadata=dict(component=component),
                        components=[dict(type="library", name="test-library")])
            update_file.write_text(json.dumps(update))
            sbom_file.write_text(json.dumps(sbom))
            verify_publication(root, "v1.2.3", commit, digest)
            for tag, ref, approval in [("preview-1.2.3", commit, digest), ("v1.2.4", commit, digest),
                                       ("v1.2.3", "b" * 40, digest), ("v1.2.3", commit, "")]:
                with self.subTest(tag=tag, ref=ref, approval=approval), self.assertRaises(ValueError):
                    verify_publication(root, tag, ref, approval)
            for patch in [dict(versionCode=True), dict(versionCode=-1), dict(apkSha256="b" * 64)]:
                with self.subTest(update=patch), self.assertRaises(ValueError):
                    update_file.write_text(json.dumps(update | patch))
                    verify_publication(root, "v1.2.3", commit, digest)
            update_file.write_text(json.dumps(update))
            for patch in [dict(version="1.2.4"), dict(name="another.app"), dict(hashes=[]),
                          dict(hashes=component["hashes"] * 2),
                          dict(hashes=[dict(alg="SHA-256", content="b" * 64)])]:
                with self.subTest(component=patch), self.assertRaises(ValueError):
                    sbom_file.write_text(json.dumps(sbom | dict(metadata=dict(component=component | patch))))
                    verify_publication(root, "v1.2.3", commit, digest)
            sbom_file.write_text(json.dumps(sbom))
            apk.write_bytes(b"a different candidate")
            with self.assertRaises(ValueError):
                verify_publication(root, "v1.2.3", commit, digest)
