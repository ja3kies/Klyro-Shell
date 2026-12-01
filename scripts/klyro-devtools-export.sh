#!/usr/bin/env bash
# klyro-devtools-export.sh
#
# Explicit, sandbox-safe bridge for Klyro. Run this inside the environment that
# owns the commands. It reads only that environment's conventional locations:
#   ~/bin, ~/.zshrc, ~/.bashrc, ~/.config/dev
# and writes a bounded klyro-devtools-v1 JSON manifest to stdout.
#
# Klyro itself NEVER reads another app's private files. Save this output to a
# user-selected file and import it explicitly in Klyro.
set -euo pipefail

if ! command -v python3 >/dev/null 2>&1; then
  printf '%s\n' 'python3 is required to emit safe JSON' >&2
  exit 127
fi

SCHEMA="klyro-devtools-v1"
HOME_DIR="${HOME:?HOME is required}"

python3 - "$SCHEMA" "$HOME_DIR" <<'PY'
import json
import os
import re
import sys

schema = sys.argv[1]
home = sys.argv[2]
MAX_COMMANDS = 64
MAX_PROFILE_BYTES = 512 * 1024
MAX_SCAN_ENTRIES = 4096

COMMAND_RE = re.compile(r"[A-Za-z0-9][A-Za-z0-9._-]{0,63}\Z")
ALIAS_RE = re.compile(r"(?m)^\s*alias\s+([A-Za-z0-9][A-Za-z0-9._-]{0,63})\s*=")
FUNC_DOT_RE = re.compile(r"(?m)^\s*([A-Za-z0-9][A-Za-z0-9._-]{0,63})\s*\(\s*\)\s*\{")
FUNC_KW_RE = re.compile(r"(?m)^\s*function\s+([A-Za-z0-9][A-Za-z0-9._-]{0,63})\s*(?:\(\s*\))?\s*\{")

# Built-ins remain in the palette even if a command is unavailable in this runtime.
BUILTINS = [
    # id, label, category, description, stateChanging, icon, execution, argKind, argHint, argChoices
    ("dev-maintain", "Maintain environment", "Maintenance", "Run maintenance tasks on the development environment", True, "wrench", "CONFIRM_RUN", "NONE", "", []),
    ("dev-update", "Update tools", "Maintenance", "Update installed developer tools and packages", True, "refresh", "CONFIRM_RUN", "NONE", "", []),
    ("dev-doctor", "Diagnostics", "Maintenance", "Check development environment health and report issues", False, "stethoscope", "RUN", "NONE", "", []),
    ("dev-backup", "Backup workspace", "Maintenance", "Create a validated backup of the current workspace", True, "archive", "CONFIRM_RUN", "NONE", "", []),
    ("dev-space", "Disk usage", "System", "Show disk usage for development directories", False, "storage", "RUN", "NONE", "", []),
    ("dev-sync", "Sync repositories", "Sync", "Fetch remotes and fast-forward clean repositories; skips local changes", True, "cloud_upload", "CONFIRM_RUN", "NONE", "", []),
    ("dev-projects", "List projects", "Projects", "List recent git projects, branches and names", False, "folder", "RUN", "NONE", "", []),
    ("dev-status", "Project status", "Projects", "Show git status across all active projects", False, "git_branch", "RUN", "NONE", "", []),
    ("dev-find", "Find files", "Search", "Search files interactively with fzf", False, "search", "INTERACTIVE", "NONE", "", []),
    ("pj", "Jump to project", "Projects", "Choose a project with fzf and change directory", True, "folder_open", "INTERACTIVE", "NONE", "", []),
    ("dev", "Dev dashboard", "Aliases", "Run diagnostics and project status", False, "terminal", "RUN", "NONE", "", []),
    ("dev-ai", "AI assistant", "AI", "Choose a project and AI agent interactively", False, "cpu", "INTERACTIVE", "NONE", "", []),
    ("oc-project", "OpenCode project", "Projects", "Choose a project with fzf and launch OpenCode", True, "cloud", "INTERACTIVE", "NONE", "", []),
    ("oc", "OpenCode", "AI", "Launch OpenCode interactively in the current terminal", False, "cloud", "INTERACTIVE", "TEXT", "optional OpenCode arguments", []),
    ("klyro", "Klyro shell", "Projects", "Change directory to the Klyro workspace", True, "terminal", "RUN", "NONE", "", []),
    ("noma", "Noma", "Projects", "Change directory to the Noma project", True, "tool", "RUN", "NONE", "", []),
    ("oryn", "Oryn", "Projects", "Change directory to the Oryn project", True, "terminal", "RUN", "NONE", "", []),
    ("jdk", "Switch JDK", "System", "Select Java 17 or Java 21 and update JAVA_HOME/PATH", True, "coffee", "CONFIRM_RUN", "CHOICE", "Java version", ["17", "21"]),
    ("gw", "Gradle wrapper", "Aliases", "Run the project Gradle wrapper, optionally with a task", True, "build", "CONFIRM_RUN", "TASK", "optional Gradle task", ["assembleDebug", "testDebugUnitTest", "lint", "clean"]),
    ("gs", "Git status shortcut", "Aliases", "Show concise Git status with branch information", False, "git_branch", "RUN", "NONE", "", []),
    ("gd", "Git diff shortcut", "Aliases", "Show unstaged Git changes", False, "git_diff", "RUN", "NONE", "", []),
    ("gl", "Git log shortcut", "Aliases", "Show recent Git history", False, "git_log", "RUN", "NONE", "", []),
    ("dev-help", "Dev help", "System", "Show help for all developer tool commands", False, "help", "RUN", "NONE", "", []),
]

known = {item[0] for item in BUILTINS}
commands = []

def add(name, label, category, description, state_changing, icon, execution, kind, hint, choices):
    if not COMMAND_RE.match(name):
        return
    commands.append({
        "id": name,
        "label": label,
        "template": name,
        "description": description,
        "category": category,
        "requiresArgument": kind == "CHOICE" and bool(choices) or False,
        "argumentHint": hint,
        "stateChanging": state_changing,
        "icon": icon,
        "execution": execution,
        "argumentKind": kind,
        "argumentChoices": choices,
    })

# Include every built-in once; Klyro independently verifies availability.
for item in BUILTINS:
    name, label, category, description, state_changing, icon, execution, kind, hint, choices = item
    add(name, label, category, description, state_changing, icon, execution, kind, hint, list(choices))

# Discover executable scripts in ~/bin.
bin_dir = os.path.join(home, "bin")
try:
    names = sorted(os.listdir(bin_dir))
except OSError:
    names = []
for name in names[:MAX_SCAN_ENTRIES]:
    path = os.path.join(bin_dir, name)
    if name.startswith(".") or not COMMAND_RE.match(name) or name in known:
        continue
    if os.path.islink(path) or not os.path.isfile(path):
        continue
    if name in known:
        continue
    known.add(name)
    add(name, name, "Custom", "Discovered in ~/bin", True, "terminal", "CONFIRM_RUN", "NONE", "", [])

# Parse literal aliases/functions without sourcing or executing profiles.
profiles = [os.path.join(home, ".zshrc"), os.path.join(home, ".bashrc")]
config_dev = os.path.join(home, ".config", "dev")
try:
    for root, dirs, files in os.walk(config_dev):
        dirs[:] = [d for d in dirs if not os.path.islink(os.path.join(root, d))]
        for filename in files:
            if len(profiles) >= MAX_SCAN_ENTRIES:
                break
            path = os.path.join(root, filename)
            if not os.path.islink(path) and os.path.isfile(path):
                profiles.append(path)
except OSError:
    pass

for profile in profiles:
    try:
        if os.path.islink(profile) or not os.path.isfile(profile):
            continue
        with open(profile, "rb") as f:
            raw = f.read(MAX_PROFILE_BYTES + 1)
        if len(raw) > MAX_PROFILE_BYTES:
            continue
        text = raw.decode("utf-8")
    except (OSError, UnicodeDecodeError):
        continue
    names = set(ALIAS_RE.findall(text)) | set(FUNC_DOT_RE.findall(text)) | set(FUNC_KW_RE.findall(text))
    # Profile files in ~/.config/dev are also scanned for literal command names.
    for name in sorted(names):
        if name in known or name in {"alias", "function"}:
            continue
        known.add(name)
        add(name, name, "Custom", "Defined in " + os.path.basename(profile), True, "terminal", "CONFIRM_RUN", "NONE", "", [])

# Do not silently truncate: emitting valid output with a warning is safer than
# silently losing commands. Klyro enforces MAX_COMMANDS on import.
if len(commands) > MAX_COMMANDS:
    print("warning: collected %d commands; emitting first %d" % (len(commands), MAX_COMMANDS), file=sys.stderr)
    commands = commands[:MAX_COMMANDS]

json.dump({"schema": schema, "commands": commands}, sys.stdout, ensure_ascii=False, indent=2)
sys.stdout.write("\n")
PY
