"""Regression tests for the standalone detached update-metadata verifier."""

from __future__ import annotations

import base64
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from tools import verify_update_metadata_signature as verifier

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools" / "verify_update_metadata_signature.py"

METADATA = b'{"packageName":"com.klyro.shell","versionCode":42,"apkSha256":"aa"}\n'
SIGNATURE = base64.b64decode(
    "jn/kL8HWSxEBCMxU8e/hPwuHQO+pGkcgTNFZPJeDxad/cCYhYqabScvKBcxZhFuK"
    "Ar27YDOF+uvjfyS+MYUy5fp2j3oTWPft1TUpNDk536cdFEw3G7oQSKidNMkqaxWX"
    "FjgSdIE6fOEkdgvWzJPexJ1f4NMPz/CYhCnq5QO2UCw4UIBU+3e8jhS0ozbSKaQw"
    "qJkLNNDoIcfh2ffA/+0GGL5FNC5VP81R6tWBbvijjg0nLC0Y1zQhhs4SSGys+Fyo"
    "f1Qj14EYA4/dp3M63HpCUMfsPAoV/vgC+ShtcT/u8FMs/dS842d6/EgBqZOPPCZM"
    "bMARhS5pFvFd3vjgGM458w=="
)
SPKI_BODY = (
    "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA2OMIB7WUhvoWmYcdnwsH"
    "Ht2gMkfyYUtAJxOw/cv/T4HaafIb6ffcOabRkXeQ5gOMn93W5EC7tXSe3qWKYQQ4"
    "wto3dlI++Owh5qJrPxzcVDHc+xpkde98FTG+NmH7Xj6HxGNA/kngjfiarrcYXDOQ"
    "v76yhkxtrsDbCC8JHa426MkO/p5uEE7gafH4tNU3qDVnnkZ22sVZEhquhUe8W7kZ"
    "JJI0puxOAC7HBbwtXhKFXFToyK2XT9tHfMFMQCGCMiSrWKwW5Q+HtkdHzFRgITK/"
    "jFsomz3HgZfAtW9pML0JhfhqKr5Kr2ICenaMLIOVE2c2hh1LAk8KuWbIXJE0LOBj"
    "1wIDAQAB"
)
PKCS1_BODY = (
    "MIIBCgKCAQEA2OMIB7WUhvoWmYcdnwsHHt2gMkfyYUtAJxOw/cv/T4HaafIb6ffc"
    "OabRkXeQ5gOMn93W5EC7tXSe3qWKYQQ4wto3dlI++Owh5qJrPxzcVDHc+xpkde98"
    "FTG+NmH7Xj6HxGNA/kngjfiarrcYXDOQv76yhkxtrsDbCC8JHa426MkO/p5uEE7g"
    "afH4tNU3qDVnnkZ22sVZEhquhUe8W7kZJJI0puxOAC7HBbwtXhKFXFToyK2XT9tH"
    "fMFMQCGCMiSrWKwW5Q+HtkdHzFRgITK/jFsomz3HgZfAtW9pML0JhfhqKr5Kr2IC"
    "enaMLIOVE2c2hh1LAk8KuWbIXJE0LOBj1wIDAQAB"
)


def pem(body: str, label: str) -> bytes:
    lines = [body[index:index + 64] for index in range(0, len(body), 64)]
    return ("-----BEGIN " + label + "-----\n" + "\n".join(lines)
            + "\n-----END " + label + "-----\n").encode("ascii")


class VerifyUpdateMetadataSignatureTest(unittest.TestCase):
    def test_accepts_x509_spki_public_key(self):
        self.assertTrue(verifier.verify(METADATA, SIGNATURE, pem(SPKI_BODY, "PUBLIC KEY")))

    def test_accepts_pkcs1_public_key(self):
        self.assertTrue(verifier.verify(
            METADATA, SIGNATURE, pem(PKCS1_BODY, "RSA PUBLIC KEY")))

    def test_rejects_tampered_metadata(self):
        self.assertFalse(verifier.verify(
            METADATA.replace(b"42", b"43"), SIGNATURE, pem(SPKI_BODY, "PUBLIC KEY")))

    def test_rejects_truncated_signature_and_bad_key(self):
        public_key = pem(SPKI_BODY, "PUBLIC KEY")
        self.assertFalse(verifier.verify(METADATA, SIGNATURE[:-1], public_key))
        self.assertFalse(verifier.verify(METADATA, SIGNATURE, b"not a PEM key"))

    def test_cli_returns_distinct_success_failure_and_input_codes(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            metadata = root / "klyro-update.json"
            signature = root / "klyro-update.json.sig"
            public_key = root / "public.pem"
            metadata.write_bytes(METADATA)
            signature.write_bytes(SIGNATURE)
            public_key.write_bytes(pem(SPKI_BODY, "PUBLIC KEY"))
            command = [sys.executable, str(SCRIPT), "--metadata", str(metadata),
                       "--signature", str(signature), "--public-key", str(public_key)]
            self.assertEqual(subprocess.run(command, capture_output=True).returncode, 0)
            metadata.write_bytes(METADATA.replace(b"42", b"99"))
            self.assertEqual(subprocess.run(command, capture_output=True).returncode, 1)
            self.assertEqual(subprocess.run(
                command[:-1] + [str(root / "missing.pem")], capture_output=True).returncode, 2)


if __name__ == "__main__":
    unittest.main()
