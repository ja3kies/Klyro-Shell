import hashlib
from pathlib import Path
import tempfile
import unittest

import verify_prepared_runtime as runtime


class PreparedRuntimeTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.directory = Path(temporary.name)
        self.manifest = self.directory / "runtime-manifest.txt"
        self.entries = []
        for entry, filename in runtime.LIBRARIES.items():
            contents = entry.encode()
            (self.directory / filename).write_bytes(contents)
            self.entries.append(f"{hashlib.sha256(contents).hexdigest()} {entry}\n")
        self.manifest.write_text("# fixture\n" + "".join(self.entries), encoding="ascii")

    def test_valid_manifest_then_corrupt_staged_library(self):
        runtime.verify(self.manifest, self.directory)
        (self.directory / "libproot.so").write_bytes(b"corrupt")
        with self.assertRaisesRegex(ValueError, "checksum differs for libproot.so"):
            runtime.verify(self.manifest, self.directory)

    def test_duplicate_and_missing_required_entries_are_rejected(self):
        for entries in (self.entries + self.entries[:1], self.entries[1:]):
            with self.subTest(entries=entries):
                self.manifest.write_text("".join(entries), encoding="ascii")
                with self.assertRaisesRegex(ValueError, "duplicate|Incomplete"):
                    runtime.verify(self.manifest, self.directory)
