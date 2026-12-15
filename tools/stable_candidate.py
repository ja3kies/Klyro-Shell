"""Create and verify the bundle for a Klyro Stable publication."""
import hashlib
import json
import re
import sys
from pathlib import Path


def apk_sha256(apk):
    with apk.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def metadata(apk, badging, commit, ref):
    if re.search(r"^application-debuggable(?:\s|$)", badging, re.M):
        raise ValueError("Stable APK is debuggable")
    package = re.search(r"^package: name='com\.klyro\.shell' versionCode='([1-9][0-9]*)' versionName='([^']+)'", badging, re.M)
    if not package or not re.fullmatch(r"[0-9a-f]{40}", commit):
        raise ValueError("Invalid package identity or source revision")
    if re.fullmatch(r"v\d+\.\d+\.\d+", ref) and ref[1:] != package[2]:
        raise ValueError("Release tag and APK disagree")
    return dict(packageName="com.klyro.shell", versionCode=int(package[1]),
                versionName=package[2], commitSha=commit,
                apkSha256=apk_sha256(apk))


def verify_publication(bundle, tag, commit, approved_digest):
    if not re.fullmatch(r"v[0-9]+\.[0-9]+\.[0-9]+", tag):
        raise ValueError("Invalid release tag")
    if not re.fullmatch(r"[a-f0-9]{40}", commit) or not re.fullmatch(r"[a-f0-9]{64}", approved_digest):
        raise ValueError("Stable requires the approved commit and APK fingerprint")

    apk = bundle / "klyro-shell.apk"
    update = json.loads((bundle / "klyro-update.json").read_text(encoding="utf-8"))
    sbom = json.loads((bundle / "klyro-sbom.cdx.json").read_text(encoding="utf-8"))
    code = update.get("versionCode")
    if (update.get("commitSha") != commit or update.get("packageName") != "com.klyro.shell"
            or update.get("versionName") != tag[1:] or type(code) is not int or not 1 <= code <= 2_100_000_000):
        raise ValueError("Candidate metadata does not match the approved release")
    if apk.stat().st_size == 0 or update.get("apkSha256") != approved_digest or apk_sha256(apk) != approved_digest:
        raise ValueError("Candidate APK does not match the approved fingerprint")

    application = sbom.get("metadata", {}).get("component", {})
    hashes = [h.get("content") for h in application.get("hashes", []) if h.get("alg") == "SHA-256"]
    if (sbom.get("bomFormat") != "CycloneDX" or application.get("type") != "application"
            or application.get("name") != update["packageName"] or application.get("version") != update["versionName"]
            or hashes != [approved_digest] or not sbom.get("components")):
        raise ValueError("Release dependency inventory does not match the approved APK")



if __name__ == "__main__":
    if sys.argv[1] == "--verify-publication":
        verify_publication(Path(sys.argv[2]), *sys.argv[3:])
    else:
        apk, badging = map(Path, sys.argv[1:3])
        data = metadata(apk, badging.read_text(), *sys.argv[3:])
        apk.with_name("klyro-update.json").write_text(json.dumps(data) + "\n")
