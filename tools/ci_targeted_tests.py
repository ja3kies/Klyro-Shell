#!/usr/bin/env python3
"""Fast, conservative regression selector: any unknown change runs everything."""
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]


def changed_files():
    base = os.environ.get("CI_BASE_SHA", "").strip()
    if not base or set(base) == {"0"}:
        return None
    result = subprocess.run(
        ["git", "diff", "--name-status", "-z", "--no-renames", base, "--"],
        cwd=ROOT, capture_output=True, text=True, check=False,
    )
    if result.returncode:
        return None
    untracked = subprocess.run(
        ["git", "ls-files", "--others", "--exclude-standard", "-z"],
        cwd=ROOT, capture_output=True, check=False,
    )
    if untracked.returncode or untracked.stdout:
        return None
    fields = result.stdout.split("\0")[:-1]
    # A deleted or renamed helper can break any test; do not hide it from selection.
    if len(fields) % 2 or any(status not in {"A", "M"} for status in fields[::2]):
        return None
    return fields[1::2]


def command_for(files):
    full = [sys.executable, "-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py"]
    if not files or len(files) > 12:
        return full
    # Only isolated Python QA edits qualify; any Kotlin, Gradle, workflow or
    # runtime change must execute the entire suite.
    tests = [Path(f) for f in files]
    if any(p.parent != Path("tools") or p.suffix != ".py" or
           not p.name.startswith("test_") or not p.stem.isidentifier() for p in tests):
        return full
    return [sys.executable, "-m", "unittest", *("tools." + p.stem for p in tests)]


def run_checks(files):
    cmd = command_for(files)
    print("Selected regression command:", " ".join(cmd), flush=True)
    # Match unittest discovery, which puts tools/ on sys.path for sibling imports.
    env = os.environ.copy()
    prior_pythonpath = env.get("PYTHONPATH")
    env["PYTHONPATH"] = os.pathsep.join(filter(None, (str(ROOT / "tools"), prior_pythonpath)))
    return subprocess.run(cmd, cwd=ROOT, env=env, check=False).returncode


if __name__ == "__main__":
    raise SystemExit(run_checks(changed_files()))
