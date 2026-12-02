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
for spec in 'dense 0' 'dense 2' 'sparse 0' 'sparse 1'; do
    read -r fixture page <<< "$spec"
    "${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xms128m -Xmx128m -cp "$classes" SearchBench "$fixture" "$page"
done
