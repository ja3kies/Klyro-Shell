import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from verify_kivii_preview import CHANNEL_BRANCH, Proof, verify_channel, verify_preview

SHA = "a" * 40
CERT = "b" * 64
APK = b"fixture apk"
DIGEST = "afbe02bf06f56d9276b23a2e1bf23676d7125d09e90facc47ba011d5a0c6168c"
BASE = dict(packageName="com.klyro.shell", branch=CHANNEL_BRANCH, commitSha=SHA,
            runId="123456", versionCode=224532, versionName="0.5.0-beta.1+build.2245.1",
            apkSha256=DIGEST)
BADGING = ("package: name='com.klyro.shell' versionCode='224532' "
           "versionName='0.5.0-beta.1+build.2245.1'\nnative-code: 'arm64-v8a'\n")
SIGNER = f"Number of signers: 1\nSigner #1 certificate SHA-256 digest: {CERT}\n"


class PreviewProofTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.apk = Path(folder.name) / "fixture.apk"
        self.apk.write_bytes(APK)
        self.proof = Proof(SHA, "123456", 224532, 221332, BASE["versionName"], CERT)

    def verify(self, manifest=None, badging=BADGING, signer=SIGNER):
        return verify_channel(dict(BASE, **(manifest or {})), self.apk, badging, signer,
                              self.proof)

    def test_accepts_exact_release(self):
        self.assertEqual(self.verify(), DIGEST)

    def test_rejects_bad_manifest_fields(self):
        for field, value in (("commitSha", "f"*40), ("packageName", "other"),
                             ("branch", "main"), ("runId", "7"),
                             ("versionCode", "224532"), ("versionName", "0.5.0")):
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, field):
                self.verify({field: value})

    def test_rejects_non_monotonic_version(self):
        self.proof = Proof(SHA, "123456", 224532, 224532, BASE["versionName"], CERT)
        with self.assertRaisesRegex(ValueError, "monotonic"):
            self.verify()

    def test_rejects_modified_download(self):
        self.apk.write_bytes(b"modified")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            self.verify()

    def test_rejects_debuggable_or_wrong_abi(self):
        for badging, reason in ((BADGING + "application-debuggable\n", "debuggable"),
                                (BADGING.replace("arm64-v8a", "x86_64"), "ARM64"),
                                (BADGING.replace("versionCode='224532'", "versionCode='1'"), "metadata")):
            with self.subTest(reason=reason), self.assertRaisesRegex(ValueError, reason):
                self.verify(badging=badging)

    def test_rejects_wrong_certificate_or_multiple_signers(self):
        for signer in (SIGNER.replace(CERT, "c"*64), SIGNER.replace("signers: 1", "signers: 2")):
            with self.subTest(signer=signer), self.assertRaisesRegex(ValueError, "signer"):
                self.verify(signer=signer)

    def test_rejects_divergent_endpoints(self):
        with patch("verify_kivii_preview.inspect_endpoint",
                   side_effect=[DIGEST, "c"*64]) as endpoints:
            with self.assertRaisesRegex(ValueError, "differ"):
                verify_preview(self.proof, Path("."))
            self.assertEqual(len(endpoints.call_args_list), 2)


if __name__ == "__main__":
    unittest.main()
