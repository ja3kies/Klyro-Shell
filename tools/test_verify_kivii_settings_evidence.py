from hashlib import sha256
from pathlib import Path
from struct import pack
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile
from zlib import compress, crc32

from verify_kivii_settings_evidence import ASSETS, PNG, check


def screenshot(width, height, shade):
    def chunk(tag, data):
        return pack(">I", len(data)) + tag + data + pack(">I", crc32(tag + data))
    pixels = (b"\x00" + bytes([shade]) * width) * height
    return (PNG + chunk(b"IHDR", pack(">IIBBBBB", width, height, 8, 0, 0, 0, 0))
            + chunk(b"IDAT", compress(pixels)) + chunk(b"IEND", b""))


class SettingsEvidenceTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.evidence = self.root / "evidence"
        self.evidence.mkdir()
        for index, name in enumerate(ASSETS):
            dims = (640, 1120) if name.startswith("reference-picker-compact-") else (1080, 2400)
            (self.evidence / f"{name}.png").write_bytes(screenshot(*dims, index))
        for name, result in [
            ("instrumentation", "OK (55 tests)"),
            ("compact-instrumentation", "OK (1 test)"),
            ("modal-hierarchy-instrumentation", "OK (1 test)"),
            ("compact-window", "Override size: 640x1120\n2.0"),
        ]:
            (self.evidence / f"{name}.txt").write_text(result + "\n")

    def test_valid_directory_and_zip(self):
        self.assertEqual(check(self.evidence, 55), (57, len(ASSETS)))
        archive = self.root / "proof.zip"
        with ZipFile(archive, "w") as out:
            for file in self.evidence.iterdir():
                out.write(file, file.name)
        self.assertEqual(check(archive, 55, sha256(archive.read_bytes()).hexdigest()),
                         (57, len(ASSETS)))
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            check(archive, 55, "0" * 64)

    def test_missing_and_fake_screenshot_are_rejected(self):
        fake = self.evidence / "settings-blue-edge.png"
        fake.write_text("cat: files/settings-blue-edge.png: No such file or directory\n")
        with self.assertRaisesRegex(ValueError, "settings-blue-edge.png: not a PNG"):
            check(self.evidence, 55)
        fake.unlink()
        (self.evidence / "native-sheet-expanded.png").unlink()
        with self.assertRaises(FileNotFoundError):
            check(self.evidence, 55)

    def test_distinct_and_complete_screenshots(self):
        expanded = self.evidence / "native-sheet-expanded.png"
        expanded.write_bytes((self.evidence / "native-sheet-compact.png").read_bytes())
        with self.assertRaisesRegex(ValueError, "duplicate screenshots"):
            check(self.evidence, 55)
        expanded.write_bytes(expanded.read_bytes()[:-15])
        with self.assertRaisesRegex(ValueError, "incomplete PNG"):
            check(self.evidence, 55)

    def test_count_failures_and_compact_dimensions(self):
        with self.assertRaisesRegex(ValueError, "instrumentation.txt"):
            check(self.evidence, 54)
        log = self.evidence / "compact-instrumentation.txt"
        log.write_text("FAILURES!!!\nOK (1 test)\n")
        with self.assertRaisesRegex(ValueError, "compact-instrumentation.txt"):
            check(self.evidence, 55)
        log.write_text("OK (1 test)\n")
        (self.evidence / "reference-picker-compact-back.png").write_bytes(screenshot(1080, 2400, 0))
        with self.assertRaisesRegex(ValueError, "compact window dimensions"):
            check(self.evidence, 55)


if __name__ == "__main__":
    unittest.main()
