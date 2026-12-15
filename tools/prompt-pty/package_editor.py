"""Package the audited ble.sh build without docs, test code, contrib, or cache."""
import argparse
import hashlib
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

from fixture import checked_ble

EXPECTED = "5f11b181e006ca3c3d2102287ec86337137cf84416ef9a65c0940753420cada0"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    target = parser.parse_args().archive
    editor = checked_ble()
    root = editor.parent
    files = [editor, root / "licenses/LICENSE.md"]
    files.extend(p for p in (root / "lib").iterdir()
                 if p.is_file() and not p.name.startswith("test-")
                 and p.name not in {"benchmark.ksh", "core-test.sh"})

    # No path, timestamp, or user information from the build environment.
    with ZipFile(target, "x") as archive:
        for path in sorted(files):
            if path.is_symlink():
                raise SystemExit("Editor distribution contains a linked file")
            entry = ZipInfo(path.relative_to(root).as_posix(), (1980, 1, 1, 0, 0, 0))
            entry.create_system = 3
            entry.external_attr = 0o100644 << 16
            archive.writestr(entry, path.read_bytes(), compress_type=ZIP_DEFLATED, compresslevel=9)

    with target.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != EXPECTED:
        raise SystemExit("The archive does not match the reviewed editor distribution")


if __name__ == "__main__":
    main()
