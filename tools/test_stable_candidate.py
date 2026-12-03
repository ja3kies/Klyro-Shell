import tempfile
import unittest
from pathlib import Path
from stable_candidate import metadata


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
