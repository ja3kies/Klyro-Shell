"""Generate artifact-bound CycloneDX evidence from the release graph and APK bytes."""
import argparse
import hashlib
import json
from pathlib import Path
import re
from urllib.parse import quote
from zipfile import ZipFile

from prepare_proot_runtime import NOTICE_HASHES, verify_notice

RUNTIME_FILES = {
    "bin/proot": "libproot.so",
    "loader": "libproot-loader.so",
    "lib/libtalloc.so": "libtalloc.so",
    "lib/libandroid-shmem.so": "libandroid-shmem.so",
}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def inventory(apk, metadata, runtime_graph=None):
    digest = sha(apk.read_bytes())
    if digest != metadata["apkSha256"] or metadata["packageName"] != "com.klyro.shell":
        raise ValueError("APK identity or digest differs from its manifest")
    components = []
    with ZipFile(apk) as archive:
        names = archive.namelist()
        if len(set(names)) != len(names):
            raise ValueError("APK contains duplicate entries")
        prefix = "lib/arm64-v8a/"
        native = {name: sha(archive.read(name)) for name in names if name.startswith(prefix)
                  and name.endswith(".so")}
        for name in NOTICE_HASHES:
            verify_notice(name, archive.read(f"assets/proot/licenses/{name}"))
        if not archive.read("assets/proot/licenses/SOURCE-PROVENANCE.txt").strip():
            raise ValueError("Missing runtime source provenance")
        manifest = archive.read("assets/proot/runtime-manifest.txt").decode()
        seen = set()
        package = version = None
        for line in manifest.splitlines():
            if line.startswith("# "):
                package, version = line[2:].split("=", 1)
                continue
            declared, path = line.split()
            entry = prefix + RUNTIME_FILES[path]
            if path in seen or declared != native.get(entry) or not package or not version:
                raise ValueError("Bundled runtime manifest does not match APK")
            expected_package = {"bin/proot": "proot", "loader": "proot",
                                "lib/libtalloc.so": "libtalloc", "lib/libandroid-shmem.so": "libandroid-shmem"}[path]
            if package != expected_package:
                raise ValueError("Incorrect runtime package attribution")
            seen.add(path)
            components.append({"type": "file", "name": entry, "version": version,
                               "hashes": [{"alg": "SHA-256", "content": declared}],
                               "properties": [{"name": "klyro:termux-package", "value": package}]})
        if seen != set(RUNTIME_FILES):
            raise ValueError("Incomplete bundled runtime")
        for entry in sorted(set(native) - {prefix + f for f in RUNTIME_FILES.values()}):
            components.append({"type": "file", "name": entry,
                               "hashes": [{"alg": "SHA-256", "content": native[entry]}]})
        markers = {}
        for name in names:
            if re.fullmatch(r"META-INF/[\w.-]+\.version", name):
                markers[name] = archive.read(name).decode().strip()

    if runtime_graph is not None:
        for line in sorted(set(runtime_graph.read_text().splitlines())):
            group, module, version = line.split("\t")
            if not all((group, module, version)):
                raise ValueError("Incomplete Maven coordinates")
            purl = f"pkg:maven/{quote(group, safe='')}/{quote(module, safe='')}@{quote(version, safe='')}"
            components.append({"type": "library", "group": group, "name": module, "version": version,
                               "purl": purl, "bom-ref": purl})
        if not any(c["type"] == "library" for c in components):
            raise ValueError("Empty Gradle runtime graph")
    return {"bomFormat": "CycloneDX", "specVersion": "1.5", "version": 1,
            "metadata": {"component": {"type": "application", "name": metadata["packageName"],
                                      "version": metadata["versionName"],
                                      "hashes": [{"alg": "SHA-256", "content": digest}]},
                         "properties": [
                             {"name": "klyro:source-commit", "value": metadata["commitSha"]},
                             {"name": "klyro:inventory-scope",
                              "value": "resolved release runtime modules and packaged native files"
                              if runtime_graph else "packaged native files and partial version markers"},
                             {"name": "klyro:apk-version-markers", "value": json.dumps(markers, sort_keys=True)}]},
            "components": components}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--runtime-graph", type=Path)
    args = parser.parse_args()
    args.output.write_text(json.dumps(inventory(args.apk, json.loads(args.manifest.read_text()),
                                                args.runtime_graph), indent=2) + "\n")
