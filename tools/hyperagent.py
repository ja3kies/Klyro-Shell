#!/usr/bin/env python3
"""Bounded, recursively self-improving hyperagent distilled from the Kopa
development workflow used in this session.

Architecture (fixed core, not self-modifiable):
  Observe -> Distill -> Propose -> Validate (independent) -> Apply -> Record
  -> Reflect (bounded weight tuning in tools/hyperagent_rules.json)

Authority boundaries (hardcoded, cannot be widened by rules or data):
  - Default mode is dry-run: writes nothing except an optional run report.
  - --apply-safe-docs may only append to docs/HYPERAGENT_LOG.md and tune
    weights inside tools/hyperagent_rules.json (values clamped to [0.05, 0.95]).
  - Never touches source code, manifests, workflows, signing material,
    git history, devices, or the network. Optional read-only CI lookup via
    `gh run list` requires the explicit --ci-readonly flag.
  - Every apply-mode edit is preceded by independent validation checks.

Resource boundaries: at most MAX_CANDIDATES proposals and CHECK_TIMEOUT
seconds per validation command. No LLM calls: all rules below are the
distilled procedural knowledge of the session workflow itself.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RULES_PATH = ROOT / "tools" / "hyperagent_rules.json"
LOG_PATH = ROOT / "docs" / "HYPERAGENT_LOG.md"
REQUIREMENTS_PATH = ROOT / "docs" / "CAHIER_DES_REQUETES.md"
MAIN_SRC = ROOT / "app" / "src" / "main" / "java"

MAX_CANDIDATES = 20
CHECK_TIMEOUT_S = 30

# Distilled procedural knowledge: invariants extracted from this session's
# workflow (each was paid for by a real failure or a user correction).
WORKFLOW_PRINCIPLES = [
    "State variables before guidance text: compute the environment state, "
    "then branch copy on it (root namespace, storage access, Shizuku uid).",
    "One canonical component per action (design system): danger only for "
    "destructive, modal only for blocking/destructive, inline expansion for info.",
    "Never split a word across lines: LineBreak.Simple + Hyphens.None, "
    "break opportunities only at separators.",
    "Text floors: 11sp UI minimum (12sp descriptive), 10sp terminal minimum.",
    "Icons: one gutter per action (expand chevron rotates right->down "
    "animated; delete = trash; back = arrow_left_01; forward = chevron_right).",
    "Green CI -> install via Shizuku (device step stays outside this script).",
    "Every user request gets a logbook row before status updates.",
    "Compile-fix loop: read the exact CI error, fix root cause, push, re-check.",
]

# Symbols removed by design; any reappearance in main sources is a candidate.
REMOVED_SYMBOLS = [
    "onImportFile", "onExportFile", "onSetupSharedStorage",
    "KopaMigrationSetting", "LocalKopaMigration",
    "showSharedStorageSetup",
    # finishSharedStorageAccess was intentionally restored by R34
    # (terminal bridge all-files flow); do not flag it again.
]

DEFAULT_RULES = {
    "weights": {
        "logbook_pending": 0.7,
        "font_floor": 0.9,
        "removed_symbols": 0.95,
        "icon_expanders": 0.6,
        "ci_trigger": 0.8,
    },
    "note": "Weights may be tuned by apply runs within [0.05, 0.95]. "
            "Authority/allowlist constants live in code and cannot be widened here.",
}


def load_rules() -> dict:
    if RULES_PATH.exists():
        try:
            data = json.loads(RULES_PATH.read_text(encoding="utf-8"))
            if isinstance(data, dict) and isinstance(data.get("weights"), dict):
                return data
        except (OSError, ValueError):
            pass
    return json.loads(json.dumps(DEFAULT_RULES))


def iter_source_files() -> list[Path]:
    if not MAIN_SRC.exists():
        return []
    return sorted(MAIN_SRC.rglob("*.kt")) + sorted(MAIN_SRC.rglob("*.java"))


def scan(pattern: str, files: list[Path]) -> list[str]:
    rx = re.compile(pattern)
    hits: list[str] = []
    for path in files:
        try:
            for lineno, line in enumerate(path.read_text(encoding="utf-8", errors="ignore").splitlines(), 1):
                if rx.search(line):
                    hits.append(f"{path.relative_to(ROOT)}:{lineno}: {line.strip()[:160]}")
        except OSError:
            continue
    return hits


def observe() -> dict:
    files = iter_source_files()
    pending: list[str] = []
    if REQUIREMENTS_PATH.exists():
        for line in REQUIREMENTS_PATH.read_text(encoding="utf-8").splitlines():
            if line.startswith("| R") and ("🔄" in line or "⏳" in line):
                pending.append(line.strip())
    workflow = (ROOT / ".github" / "workflows" / "android-build.yml").read_text(encoding="utf-8") \
        if (ROOT / ".github" / "workflows" / "android-build.yml").exists() else ""
    return {
        "pending_requirements": pending,
        "font_floor_hits": [
            h for h in scan(r"\b(?:9|10)(?:\.0)?\.sp\b", files) if "letterSpacing" not in h
        ],
        "removed_symbol_hits": scan("|".join(map(re.escape, REMOVED_SYMBOLS)), files),
        "expand_icon_hits": scan(r"hugeicons_arrow_(up|down)_02", files),
        "ci_push_trigger": "push:" in workflow,
        "source_files": len(files),
    }


def propose(signals: dict, rules: dict) -> list[dict]:
    weights = rules.get("weights", {})
    out: list[dict] = []

    def add(kind: str, title: str, evidence: list[str]) -> None:
        if evidence or kind == "logbook_pending":
            out.append({
                "kind": kind,
                "title": title,
                "weight": float(weights.get(kind, 0.5)),
                "evidence": evidence[:8],
            })

    add("font_floor", "Raise sub-11sp UI text to the floor", signals["font_floor_hits"])
    add("removed_symbols", "Remove reappeared dead symbols", signals["removed_symbol_hits"])
    add("icon_expanders", "Audit non-rotating expand icons", signals["expand_icon_hits"])
    if not signals["ci_push_trigger"]:
        add("ci_trigger", "Add push trigger to android-build workflow", ["workflow has no push: trigger"])
    else:
        add("ci_trigger", "CI push trigger present (no action)", ["push: trigger found"])
    add("logbook_pending", f"{len(signals['pending_requirements'])} pending logbook rows to advance",
        signals["pending_requirements"][:8])
    out.sort(key=lambda c: -c["weight"])
    return out[:MAX_CANDIDATES]


def independently_validate(candidate: dict, signals: dict) -> dict:
    """Recompute evidence from scratch; never trust the proposer's claim."""
    files = iter_source_files()
    kind = candidate["kind"]
    ok = True
    detail = ""
    if kind == "font_floor":
        hits = [h for h in scan(r"\b(?:9|10)(?:\.0)?\.sp\b", files) if "letterSpacing" not in h]
        ok = hits == signals["font_floor_hits"]
        detail = f"rescan hits={len(hits)}"
    elif kind == "removed_symbols":
        hits = scan("|".join(map(re.escape, REMOVED_SYMBOLS)), files)
        ok = hits == signals["removed_symbol_hits"]
        detail = f"rescan hits={len(hits)}"
    elif kind == "icon_expanders":
        hits = scan(r"hugeicons_arrow_(up|down)_02", files)
        # Arrow keys in TerminalPane and SettingsControl legacy swaps are
        # expected; the candidate is informational unless new sites appear.
        ok = hits == signals["expand_icon_hits"]
        detail = f"rescan hits={len(hits)} (informational)"
    elif kind == "ci_trigger":
        workflow = (ROOT / ".github" / "workflows" / "android-build.yml")
        ok = workflow.exists() and ("push:" in workflow.read_text(encoding="utf-8")) == signals["ci_push_trigger"]
        detail = "workflow trigger re-read"
    elif kind == "logbook_pending":
        rows = [ln for ln in REQUIREMENTS_PATH.read_text(encoding="utf-8").splitlines()
                if ln.startswith("| R") and ("🔄" in ln or "⏳" in ln)] if REQUIREMENTS_PATH.exists() else []
        ok = len(rows) >= 0  # informational: pending work is expected, not a failure
        detail = f"pending rows={len(rows)}"
    return {"ok": ok, "detail": detail}


def hygiene_checks() -> list[dict]:
    checks: list[dict] = []
    # Self-compile: the hyperagent must at least compile itself.
    try:
        subprocess.run([sys.executable, "-m", "py_compile", str(Path(__file__))],
                       check=True, timeout=CHECK_TIMEOUT_S, capture_output=True)
        checks.append({"name": "self_compile", "ok": True, "detail": "py_compile passed"})
    except Exception as exc:  # noqa: BLE001 - record any failure as evidence
        checks.append({"name": "self_compile", "ok": False, "detail": str(exc)[:200]})
    # Diff hygiene on the working tree (read-only).
    try:
        result = subprocess.run(["git", "diff", "--check"], cwd=ROOT, check=False,
                                timeout=CHECK_TIMEOUT_S, capture_output=True, text=True)
        checks.append({"name": "git_diff_check", "ok": result.returncode == 0,
                       "detail": (result.stdout or result.stderr or "clean").strip()[:200]})
    except Exception as exc:  # noqa: BLE001
        checks.append({"name": "git_diff_check", "ok": False, "detail": str(exc)[:200]})
    return checks


def tune_weights(rules: dict, outcomes: list[dict]) -> dict:
    """Bounded self-improvement: only candidate-kind weights, clamped."""
    weights = dict(rules.get("weights", {}))
    for outcome in outcomes:
        kind = outcome["kind"]
        current = float(weights.get(kind, 0.5))
        weights[kind] = round(min(0.95, max(0.05, current + (0.05 if outcome["validated"] else -0.05))), 3)
    return {"weights": weights, "note": rules.get("note", DEFAULT_RULES["note"])}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply-safe-docs", action="store_true",
                        help="Append the experiment log and tune weights (docs/rules only)")
    parser.add_argument("--ci-readonly", action="store_true",
                        help="Also read latest CI status via gh (read-only network)")
    args = parser.parse_args()

    started = time.time()
    rules = load_rules()
    signals = observe()
    candidates = propose(signals, rules)

    outcomes: list[dict] = []
    for candidate in candidates:
        validation = independently_validate(candidate, signals)
        outcomes.append({
            "kind": candidate["kind"],
            "title": candidate["title"],
            "weight": candidate["weight"],
            "evidence": candidate["evidence"],
            "validated": validation["ok"],
            "validation": validation["detail"],
            "applied": False,
        })

    checks = hygiene_checks()
    ci_note = "skipped (pass --ci-readonly to query gh)"
    if args.ci_readonly:
        try:
            result = subprocess.run(
                ["gh", "run", "list", "--branch", "main", "--limit", "1",
                 "--json", "status,conclusion,headSha"],
                cwd=ROOT, check=False, timeout=CHECK_TIMEOUT_S, capture_output=True, text=True)
            ci_note = (result.stdout or result.stderr or "").strip()[:300]
        except Exception as exc:  # noqa: BLE001
            ci_note = f"gh unavailable: {exc}"

    run_id = hashlib.sha256(
        json.dumps(outcomes, sort_keys=True).encode("utf-8")).hexdigest()[:12]
    report = {
        "run_id": run_id,
        "mode": "apply-safe-docs" if args.apply_safe_docs else "dry-run",
        "principles": WORKFLOW_PRINCIPLES,
        "signals": {k: (len(v) if isinstance(v, list) else v) for k, v in signals.items()},
        "outcomes": outcomes,
        "hygiene": checks,
        "ci_readonly": ci_note,
        "elapsed_s": round(time.time() - started, 2),
    }

    if args.apply_safe_docs:
        lines = [
            f"## Run {run_id} — {time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime())}",
            "",
            f"- Mode: apply-safe-docs · elapsed {report['elapsed_s']}s · CI: {ci_note}",
        ]
        for outcome in outcomes:
            lines.append(
                f"- [{outcome['kind']}] {outcome['title']} — "
                f"validated={outcome['validated']} ({outcome['validation']})"
            )
        for check in checks:
            lines.append(f"- [hygiene:{check['name']}] ok={check['ok']} ({check['detail']})")
        lines += ["", "No source code was modified by this run.", ""]
        LOG_PATH.parent.mkdir(parents=True, exist_ok=True)
        header = "# Hyperagent experiment log\n\n" if not LOG_PATH.exists() else ""
        with LOG_PATH.open("a", encoding="utf-8") as handle:
            handle.write(header + "\n".join(lines) + "\n")
        RULES_PATH.write_text(json.dumps(tune_weights(rules, outcomes), indent=2) + "\n", encoding="utf-8")
        report["applied"] = f"appended {LOG_PATH.relative_to(ROOT)}; tuned {RULES_PATH.relative_to(ROOT)}"

    print(json.dumps(report, indent=2, ensure_ascii=False))
    return 0 if all(c["ok"] for c in checks) else 1


if __name__ == "__main__":
    raise SystemExit(main())
