"""Create update metadata from a verified release APK and aapt's badging output."""
import hashlib
import json
import re
import sys
from pathlib import Path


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
                apkSha256=hashlib.sha256(apk.read_bytes()).hexdigest())


if __name__ == "__main__":
    apk, badging = map(Path, sys.argv[1:3])
    data = metadata(apk, badging.read_text(), *sys.argv[3:])
    apk.with_name("klyro-update.json").write_text(json.dumps(data) + "\n")
