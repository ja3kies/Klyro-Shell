#!/usr/bin/env bash
# Compare the production search with an optional baseline Git revision using the same JDK and buffers.
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
search=app/src/main/java/com/oryn/terminal/ui/TranscriptSearch.java
buffer=terminal-emulator/src/main/java/com/termux/terminal
if [[ -n "${1:-}" ]]; then
    git show "$1:$search" > "$classes/TranscriptSearch.java"
    search="$classes/TranscriptSearch.java"
fi
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -d "$classes" "$buffer"/{TerminalBuffer,TerminalRow,TextStyle,WcWidth}.java "$search" tests/performance/SearchBench.java
fixtures=('dense 0' 'dense 2' 'sparse 0' 'sparse 1' 'prefix 0' 'interior 0')
# An optional second argument selects one fixture for a focused comparison.
if [[ -n "${2:-}" ]]; then fixtures=("$2"); fi
for spec in "${fixtures[@]}"; do
    read -r fixture page <<< "$spec"
    "${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xms128m -Xmx128m -cp "$classes" SearchBench "$fixture" "$page"
done
