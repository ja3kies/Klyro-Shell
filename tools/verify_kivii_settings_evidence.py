#!/usr/bin/env python3
"""Check full Kivii Settings evidence, in a directory or in an Actions ZIP."""
import argparse
from hashlib import sha256
from pathlib import Path
import re
from struct import unpack
from zipfile import BadZipFile, ZipFile, is_zipfile
from zlib import crc32

PNG = b"\x89PNG\r\n\x1a\n"
LIMIT = 16 * 1024 * 1024
ASSETS = (
    "settings-light", "settings-dark",
    "native-sheet-compact", "native-sheet-expanded",
    "reference-picker-library", "reference-picker-library-populated",
    "reference-picker-light", "reference-picker-dark", "reference-picker-blue-edge",
    "reference-picker-compact-saved", "reference-picker-compact-keyboard",
    "reference-picker-compact-back",
    "modal-hierarchy-primary", "modal-hierarchy-danger",
)
DISTINCT = (
    ("settings-light", "settings-dark"),
    ("native-sheet-compact", "native-sheet-expanded"),
    ("reference-picker-library", "reference-picker-library-populated"),
    ("reference-picker-light", "reference-picker-dark", "reference-picker-blue-edge"),
    ("reference-picker-compact-saved", "reference-picker-compact-keyboard",
     "reference-picker-compact-back"),
    ("modal-hierarchy-primary", "modal-hierarchy-danger"),
)


def png_size(data):
    if not data.startswith(PNG):
        raise ValueError("not a PNG")
    pos, width, height, image_data = len(PNG), 0, 0, False
    while pos + 12 <= len(data):
        size, kind = unpack(">I4s", data[pos:pos + 8])
        end = pos + 12 + size
        if end > len(data):
            break
        chunk = data[pos + 8:end - 4]
        if crc32(kind + chunk) != unpack(">I", data[end - 4:end])[0]:
            raise ValueError("bad PNG chunk checksum")
        if pos == len(PNG):
            if kind != b"IHDR" or size != 13:
                raise ValueError("invalid PNG header")
            width, height = unpack(">II", chunk[:8])
        if kind == b"IDAT" and size:
            image_data = True
        if kind == b"IEND" and size == 0 and end == len(data) and image_data:
            if min(width, height) >= 100:
                return width, height
            raise ValueError("image too small to be a screenshot")
        pos = end
    raise ValueError("incomplete PNG")


def verify(read, names, expected):
    counts = {
        "instrumentation.txt": expected,
        "compact-instrumentation.txt": 1,
        "modal-hierarchy-instrumentation.txt": 1,
    }
    for log, count in counts.items():
        lines = read(log).decode("utf-8").splitlines()
        results = [line for line in lines if re.fullmatch(r"OK \(\d+ tests?\)", line)]
        if results != [f"OK ({count} {'test' if count == 1 else 'tests'})"] or any(
            "FAILURES!!!" in line or "INSTRUMENTATION_FAILED" in line for line in lines
        ):
            raise ValueError(f"{log}: expected one success report for {count} test(s)")
    window = read("compact-window.txt").decode("utf-8").splitlines()
    if not window or window[-1].strip() != "2.0" or "Override size: 640x1120" not in window:
        raise ValueError("compact-window.txt: missing 640x1120 or enlarged text proof")
    pngs = {f"{name}.png" for name in ASSETS} | {name for name in names if name.endswith(".png")}
    digests = {}
    for name in sorted(pngs):
        data = read(name)
        try:
            size = png_size(data)
        except ValueError as exc:
            raise ValueError(f"{name}: {exc}") from exc
        if name.startswith("reference-picker-compact-") and size != (640, 1120):
            raise ValueError(f"{name}: expected the compact window dimensions")
        digests[name] = sha256(data).digest()
    for group in DISTINCT:
        if len({digests[f"{name}.png"] for name in group}) != len(group):
            raise ValueError(f"duplicate screenshots: {', '.join(group)}")
    return sum(counts.values()), len(pngs)


def check(path, expected, digest=None):
    if path.is_dir():
        if digest:
            raise ValueError("--sha256 only applies to ZIP files")
        def read(name):
            with (path / name).open("rb") as stream:
                return stream.read(LIMIT + 1)
        return verify(bounded(read), [p.name for p in path.iterdir() if p.is_file()], expected)
    if not is_zipfile(path):
        raise ValueError("expected an evidence directory or ZIP")
    if digest:
        with path.open("rb") as stream:
            if sha256_stream(stream) != digest.lower():
                raise ValueError("ZIP SHA-256 does not match")
    with ZipFile(path) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)):
            raise ValueError("ZIP contains duplicate entry names")
        def read(name):
            with archive.open(name) as stream:
                return stream.read(LIMIT + 1)
        return verify(bounded(read), names, expected)


def sha256_stream(stream):
    digest = sha256()
    for data in iter(lambda: stream.read(1024 * 1024), b""):
        digest.update(data)
    return digest.hexdigest()


def bounded(read):
    def checked(name):
        data = read(name)
        if len(data) > LIMIT:
            raise ValueError(f"{name}: file exceeds 16 MiB")
        return data
    return checked


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("evidence", type=Path)
    parser.add_argument("--settings-tests", type=int, required=True)
    parser.add_argument("--sha256", help="expected SHA-256 of the GitHub Actions ZIP")
    args = parser.parse_args()
    try:
        if args.settings_tests < 1:
            raise ValueError("expected a positive Settings test count")
        total, images = check(args.evidence, args.settings_tests, args.sha256)
    except (OSError, KeyError, ValueError, BadZipFile) as exc:
        parser.exit(1, f"Settings evidence rejected: {exc}\n")
    print(f"Settings evidence verified: {total} tests, {images} PNGs")


if __name__ == "__main__":
    main()
