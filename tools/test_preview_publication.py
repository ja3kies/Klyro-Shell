"""Exercise the Preview write gate with an isolated fake GitHub CLI."""
import hashlib
import json
import os
from pathlib import Path
import shlex
import subprocess
import sys
import tempfile
import textwrap
import unittest
from urllib.parse import quote

ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = (ROOT / ".github/workflows/android-build.yml").read_text()
PUBLISH = textwrap.dedent(WORKFLOW.split("      - name: Verify and publish signed Preview", 1)[1]
                          .split("        run: |\n", 1)[1].split("\n  promote-cumulative-preview:", 1)[0])
COMMIT = "a" * 40
BRANCH = "feature/écran#2"
DIGEST = hashlib.sha256(b"APK fixture").hexdigest()

FAKE_GH = """
import json
import os
from pathlib import Path
import shutil
import sys

args = sys.argv[1:]
with Path('calls.jsonl').open('a') as file:
    file.write(json.dumps(args) + '\\n')
variant = os.environ['PREVIEW_TEST_SCENARIO']
if args[0] == 'api' and '/git/ref/heads/' in args[1]:
    count = Path('head-reads')
    reads = int(count.read_text()) if count.exists() else 0
    count.write_text(str(reads + 1))
    print('b' * 40 if variant == 'stale' or (variant == 'raced' and reads > 0) else os.environ['GITHUB_SHA'])
elif args[0] == 'api' and '/releases/tags/' in args[1]:
    print('sha256:' + ('0' * 64 if variant == 'wrong-digest' else os.environ['PREVIEW_TEST_DIGEST']))
elif args[:2] == ['release', 'view']:
    sys.exit(1)
elif args[:2] == ['release', 'create']:
    Path('published').touch()
elif args[:2] == ['release', 'download']:
    target = Path(args[args.index('--dir') + 1]) / 'klyro-update.json'
    shutil.copyfile('release-assets/klyro-update.json', target)
else:
    sys.exit(2)
"""


class PreviewPublicationTest(unittest.TestCase):
    def execute(self, variant, scope="branch"):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            fake = root / "fake_gh.py"
            fake.write_text(FAKE_GH)
            assets = root / "release-assets"
            assets.mkdir()
            (assets / "klyro-shell.apk").write_bytes(b"APK fixture")
            (assets / "klyro-update.json").write_text(json.dumps({
                "packageName": "com.klyro.shell", "versionCode": 240032, "branch": BRANCH,
                "commitSha": COMMIT, "apkSha256": DIGEST,
            }))
            # Replace the command at the fixture seam so it cannot contact GitHub.
            script = PUBLISH.replace("gh ", f"{shlex.quote(sys.executable)} {shlex.quote(str(fake))} ")
            env = os.environ | dict(PREVIEW_TEST_SCENARIO=variant, PREVIEW_TEST_DIGEST=DIGEST,
                PREVIEW_SCOPE=scope, GITHUB_REPOSITORY="fixture.invalid/example", GITHUB_REF_NAME=BRANCH,
                GITHUB_SHA=COMMIT, GITHUB_STEP_SUMMARY=str(root / "summary"))
            result = subprocess.run(["bash", "-c", script], cwd=root, env=env, capture_output=True, text=True)
            summary = (root / "summary").read_text() if (root / "summary").exists() else ""
            calls = [json.loads(line) for line in (root / "calls.jsonl").read_text().splitlines()] if (root / "calls.jsonl").exists() else []
            return result.returncode, summary, calls

    def test_branch_publishes_its_owned_tag_and_verifies_the_public_apk(self):
        status, summary, calls = self.execute("signed")
        self.assertEqual(status, 0)
        self.assertIn("Preview published", summary)
        tag = "preview-" + hashlib.sha256(BRANCH.encode()).hexdigest()
        self.assertEqual(calls[0][1].split("/git/ref/heads/")[1], quote(BRANCH, safe="/"))
        self.assertIn(tag, next(call for call in calls if call[:2] == ["release", "create"]))
        self.assertTrue(calls[-1][1].endswith("/releases/tags/" + tag))

    def test_new_commit_prevents_stale_publish_even_after_preflight(self):
        for variant in ("stale", "raced"):
            with self.subTest(variant=variant):
                status, summary, calls = self.execute(variant)
                self.assertEqual(status, 0)
                self.assertIn("superseded", summary)
                self.assertFalse(any(call[:2] == ["release", "create"] for call in calls))

    def test_a_feature_branch_does_not_write_global_preview(self):
        status, summary, calls = self.execute("signed", scope="global")
        self.assertEqual((status, summary, calls), (0, "", []))

    def test_mismatched_public_asset_cannot_get_a_success_receipt(self):
        status, summary, calls = self.execute("wrong-digest")
        self.assertNotEqual(status, 0)
        self.assertNotIn("Preview published", summary)
