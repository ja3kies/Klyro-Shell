#!/usr/bin/env bash
# klyro-devtools-export.sh — Export Termux developer commands as a Klyro manifest.
# Run inside Termux: bash klyro-devtools-export.sh > devtools.json
# Then import devtools.json into Klyro via Settings > Plugins > Import.
set -euo pipefail

SCHEMA="klyro-devtools-v1"

declare -A COMMANDS=(
  ["dev-maintain"]="Maintenance|Run maintenance tasks on the development environment|true|wrench"
  ["dev-update"]="Maintenance|Update installed developer tools and packages|true|refresh"
  ["dev-doctor"]="Maintenance|Check development environment health|false|stethoscope"
  ["dev-backup"]="Maintenance|Create a backup of the current workspace|true|archive"
  ["dev-space"]="System|Show disk usage for development directories|false|storage"
  ["dev-sync"]="Sync|Synchronize local repositories with remotes|true|cloud_upload"
  ["dev-projects"]="Projects|Display all known development projects|false|folder"
  ["dev-status"]="Projects|Show git status across active projects|false|git_branch"
  ["dev-find"]="Search|Search for files across dev directories|false|search"
  ["pj"]="Projects|Jump to a project directory|false|folder_open"
  ["dev"]="Aliases|Enter the development shell|false|terminal"
  ["dev-ai"]="AI|Launch the AI coding assistant|false|cpu"
  ["oc-project"]="Projects|Switch OpenShift project|false|cloud"
  ["oc"]="Aliases|OpenShift CLI command|false|cloud"
  ["klyro"]="Aliases|Launch or manage Klyro terminal|false|terminal"
  ["noma"]="Aliases|Run the noma utility|false|tool"
  ["oryn"]="Aliases|Run Oryn command-line tools|false|terminal"
  ["jdk"]="System|Display or switch JDK version|false|coffee"
  ["gw"]="Aliases|Gradle wrapper shortcut|false|build"
  ["gs"]="Aliases|Git status shortcut|false|git_branch"
  ["gd"]="Aliases|Git diff shortcut|false|git_diff"
  ["gl"]="Aliases|Git log shortcut|false|git_log"
  ["dev-help"]="System|Show help for developer commands|false|help"
)

REQUIRES_ARG=("dev-find" "pj" "oc-project" "oc" "jdk" "gw")

is_available() {
  command -v "$1" >/dev/null 2>&1
}

json_escape() {
  printf '%s' "$1" | python3 -c 'import json,sys; print(json.dumps(sys.stdin.read()), end="")' 2>/dev/null \
    || printf '"%s"' "$1"
}

echo "{"
echo "  \"schema\": \"$SCHEMA\","
echo "  \"commands\": ["

first=true
for cmd in "${!COMMANDS[@]}"; do
  if ! is_available "$cmd"; then
    continue
  fi

  IFS='|' read -r category description state_changing icon <<< "${COMMANDS[$cmd]}"

  requires_arg=false
  for ra in "${REQUIRES_ARG[@]}"; do
    if [[ "$ra" == "$cmd" ]]; then
      requires_arg=true
      break
    fi
  done

  if [[ "$first" == true ]]; then
    first=false
  else
    echo ","
  fi

  cat <<ENTRY
    {
      "id": $(json_escape "$cmd"),
      "label": $(json_escape "${cmd//-/ }"),
      "template": $(json_escape "$cmd"),
      "description": $(json_escape "$description"),
      "category": $(json_escape "$category"),
      "requiresArgument": $requires_arg,
      "argumentHint": "",
      "stateChanging": $state_changing,
      "icon": $(json_escape "$icon")
    }
ENTRY
done

echo ""
echo "  ]"
echo "}"
