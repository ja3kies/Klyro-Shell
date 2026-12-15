#!/usr/bin/env python3
"""Verify the exact Kivii Preview served by both App Updates feeds. Read-only."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time

CHANNEL_BRANCH = "integration/senior-release-20261121"
RELEASES = "https://github.com/ja3kies/Klyro-Shell/releases/download"
PACKAGE = "com.klyro.shell"


@dataclass(frozen=True)
class Proof:
    commit: str
    run: str
    code: int
    previous_code: int
    version: str
    certificate: str

    def validate(self):
        if not (re.fullmatch(r"[a-f0-9]{40}", self.commit)
                and re.fullmatch(r"[a-f0-9]{64}", self.certificate)
                and re.fullmatch(r"[1-9][0-9]{0,19}", self.run)
                and re.fullmatch(r"0\.\d+\.\d+-beta\.\d+\+build\.\d+\.\d+", self.version)):
            raise ValueError("invalid expected commit, certificate, run or beta version")
        if not 0 < self.previous_code < self.code:
            raise ValueError("version code is not monotonic")


def verify_channel(manifest, apk, badging, signature, proof):
    proof.validate()
    expected = dict(packageName=PACKAGE, branch=CHANNEL_BRANCH, commitSha=proof.commit,
                    versionCode=proof.code, versionName=proof.version)
    for field, value in expected.items():
        if manifest.get(field) != value or type(manifest[field]) is not type(value):
            raise ValueError(f"{field} does not match the authorized release")
    if str(manifest.get("runId")) != proof.run:
        raise ValueError("runId does not match the authorized release")
    with apk.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != manifest.get("apkSha256"):
        raise ValueError("downloaded APK SHA-256 does not match the manifest")
    fields = f"package: name='{PACKAGE}' versionCode='{proof.code}' versionName='{proof.version}'"
    lines = badging.splitlines()
    if not any(line == fields or line.startswith(fields + " ") for line in lines):
        raise ValueError("APK metadata differs from the authorized release")
    if "native-code: 'arm64-v8a'" not in lines:
        raise ValueError("expected an ARM64-only APK")
    if any(line.startswith("application-debuggable") for line in lines):
        raise ValueError("APK is debuggable")
    signer_counts = re.findall(r"^Number of signers: (\d+)$", signature, re.MULTILINE)
    certificates = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]+)$",
                              signature, re.MULTILINE)
    if signer_counts != ["1"] or certificates != [proof.certificate]:
        raise ValueError("unexpected APK signer or signer count")
    return digest


def download(tag, asset, target, limit):
    subprocess.run(["curl", "--fail", "--silent", "--show-error", "--location",
                    "--proto", "=https", "--proto-redir", "=https", "--retry", "2",
                    "--max-time", "120", "--max-filesize", str(limit), "--output",
                    str(target), f"{RELEASES}/{tag}/{asset}?kivii-proof={time.time_ns()}"],
                   check=True, timeout=250)


def inspect_endpoint(tag, proof, tools):
    try:
        with tempfile.TemporaryDirectory(prefix="kivii-preview-") as work:
            folder = Path(work)
            manifest_path, apk = folder / "update.json", folder / "release.apk"
            download(tag, "klyro-update.json", manifest_path, 1_000_000)
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
            if not isinstance(manifest, dict):
                raise ValueError("invalid manifest object")
            download(tag, "klyro-shell.apk", apk, 512 * 1024 * 1024)
            badging = subprocess.check_output([tools / "aapt", "dump", "badging", apk],
                                              text=True, timeout=60)
            signature = subprocess.check_output([tools / "apksigner", "verify",
                                                 "--verbose", "--print-certs", apk],
                                                text=True, timeout=60)
            return verify_channel(manifest, apk, badging, signature, proof)
    except (OSError, ValueError, subprocess.SubprocessError) as error:
        raise ValueError(f"{tag}: {error}") from error


def verify_preview(proof, tools):
    proof.validate()
    tagged = "preview-" + hashlib.sha256(CHANNEL_BRANCH.encode()).hexdigest()
    tags = ("preview-latest", tagged)
    with ThreadPoolExecutor(max_workers=2) as pool:
        digests = list(pool.map(lambda tag: inspect_endpoint(tag, proof, tools), tags))
    if digests[0] != digests[1]:
        raise ValueError("downloaded APKs differ between the two Preview endpoints")
    return dict(version=proof.version, code=proof.code, commit=proof.commit, run=proof.run,
                apkSha256=digests[0], endpoints=tags)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--android-build-tools", required=True, type=Path)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--run", required=True)
    parser.add_argument("--code", required=True, type=int)
    parser.add_argument("--previous-code", required=True, type=int)
    parser.add_argument("--version", required=True)
    parser.add_argument("--certificate", required=True)
    args = parser.parse_args()
    proof = Proof(args.commit, args.run, args.code, args.previous_code, args.version,
                  args.certificate)
    try:
        print(json.dumps(verify_preview(proof, args.android_build_tools.resolve())))
    except ValueError as error:
        print(f"Preview verification failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
