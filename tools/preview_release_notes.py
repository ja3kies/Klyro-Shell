#!/usr/bin/env python3
"""Generate bounded notes for the exact APK commit, never a static feature list."""
import argparse
import datetime
import json
import re
import subprocess
from pathlib import Path

SHA = re.compile(r"[0-9a-f]{40}")
LIMIT = 24

def git(*args):
    return subprocess.check_output(["git", *args], text=True, encoding="utf-8").strip()

def notes_for(head, previous=None):
    if not SHA.fullmatch(head):
        raise ValueError("Invalid build commit")
    base = None
    if previous and SHA.fullmatch(previous):
        if subprocess.run(["git", "merge-base", "--is-ancestor", previous, head],
                          stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0:
            base = previous
    revision = f"{base}..{head}" if base else head
    count = int(git("rev-list", "--count", "--no-merges", revision))
    rows = git("log", "--no-merges", f"--max-count={LIMIT}", "--format=%H%x09%s", revision)
    changes = []
    for row in rows.splitlines():
        sha, _, subject = row.partition("\t")
        if SHA.fullmatch(sha) and subject.strip():
            changes.append({"sha": sha, "title": subject.strip()[:240]})
    scope = "sincePrevious" if base else "recentHistory"
    if base and count == 0:
        body = "No new source commits since the preceding published Preview. This is a rebuild of the same source."
    elif changes:
        body = "\n".join("- " + item["title"] for item in changes)
        if count > len(changes):
            body += f"\n\nShowing {len(changes)} of {count} source commits."
    else:
        body = "No commit descriptions are available for this build."
    return {"releaseNotes": body[:8000], "notesScope": scope,
            "notesBaseSha": base, "changeCount": count, "changes": changes}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--metadata", required=True, type=Path)
    parser.add_argument("--previous", type=Path)
    args = parser.parse_args()
    data = json.loads(args.metadata.read_text(encoding="utf-8"))
    previous = None
    if args.previous and args.previous.is_file():
        try:
            old = json.loads(args.previous.read_text(encoding="utf-8"))
            if old.get("branch") == data.get("branch"):
                previous = old.get("commitSha")
        except (ValueError, OSError):
            pass
    data.update(notes_for(data["commitSha"], previous if isinstance(previous, str) else None))
    data["builtAt"] = datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds")
    args.metadata.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n",
                             encoding="utf-8")

if __name__ == "__main__":
    main()
