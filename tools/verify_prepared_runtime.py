#!/usr/bin/env python3
"""Check that the staged ARM64 libraries still match the preparation manifest."""
import hashlib
from pathlib import Path
import re
import sys

PROJECT = Path(__file__).resolve().parents[1]
LIBRARIES = {
    "bin/proot": "libproot.so",
    "loader": "libproot-loader.so",
    "lib/libtalloc.so": "libtalloc.so",
    "lib/libandroid-shmem.so": "libandroid-shmem.so",
}


def verify(manifest, directory):
    seen = set()
    for line in manifest.read_text(encoding="ascii").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        fields = line.split()
        if len(fields) != 2 or not re.fullmatch(r"[0-9a-f]{64}", fields[0]):
            raise ValueError("Malformed runtime manifest")
        checksum, name = fields
        if name not in LIBRARIES or name in seen:
            raise ValueError(f"Unexpected or duplicate runtime entry: {name}")
        seen.add(name)
        binary = directory / LIBRARIES[name]
        with binary.open("rb") as source:
            digest = hashlib.sha256()
            for chunk in iter(lambda: source.read(1024 * 1024), b""):
                digest.update(chunk)
        if digest.hexdigest() != checksum:
            raise ValueError(f"Runtime checksum differs for {binary.name}")
    if seen != LIBRARIES.keys():
        raise ValueError("Incomplete runtime manifest")


def main():
    app = PROJECT / "app/src/main"
    try:
        verify(app / "assets/proot/runtime-manifest.txt", app / "jniLibs/arm64-v8a")
    except (OSError, ValueError) as error:
        print(f"{error}. Run bash scripts/prepare-android-assets.sh first.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
