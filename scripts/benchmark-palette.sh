#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
src=app/src/main/java/com/oryn/terminal/ui
for name in KlyroCommand{Search,Catalog,QuickAccess}; do
    if [[ -n "${1:-}" ]]; then git show "$1:$src/$name.java" > "$scratch/$name.java"
    else cp "$src/$name.java" "$scratch/"; fi
done
javac -d "$scratch" "$scratch"/*.java tests/performance/PaletteBench.java
java -Xms128m -Xmx128m -cp "$scratch" PaletteBench
