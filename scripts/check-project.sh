#!/usr/bin/env bash
# Shared local and CI checks. Run from any working directory.
set -euo pipefail
cd "$(dirname "$0")/.."

syntax() {
    python3 -m py_compile tools/ci_targeted_tests.py tools/ci_build_report.py
    bash -n scripts/klyro-operational-gate.sh
}

fast() {
    syntax
    python3 tools/ci_targeted_tests.py
}

tests() {
    local script
    syntax
    for script in klyro-qa klyro-qa-bootstrap klyro-freeze-diagnostics prepare-android-assets; do
        bash -n "scripts/$script.sh"
    done
    bash scripts/test-native-pty.sh
    python3 -m py_compile tools/klyro_ui_robot.py tools/klyro_robot_report_audit.py tools/klyro_ux_report.py
    python3 -m unittest discover -s tools -p 'test_*.py'
    ./gradlew :app:testDebugUnitTest :terminal-emulator:testDebugUnitTest
}

lint() {
    ./gradlew :app:lintDebug
}

package() {
    local file
    for file in app/src/main/assets/proot/runtime-manifest.txt \
        app/src/main/jniLibs/arm64-v8a/{libproot,libproot-loader,libtalloc,libandroid-shmem}.so \
        app/src/main/assets/fonts/{JetBrainsMono-Regular.ttf,OFL.txt,SourceCodePro-Regular.ttf,SourceCodePro-OFL.txt}; do
        if [[ ! -s "$file" ]]; then
            printf 'Missing %s. Run bash scripts/prepare-android-assets.sh first.\n' "$file" >&2
            return 1
        fi
    done
    python3 tools/verify_prepared_runtime.py
    ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease
}

usage() {
    printf '%s\n' 'Usage: bash scripts/check-project.sh [fast|tests|lint|package|full]'
}

if (( $# > 1 )); then usage >&2; exit 2; fi
case "${1:-fast}" in
    fast) fast ;;
    tests) tests ;;
    lint) lint ;;
    package) package ;;
    full)
        bash scripts/prepare-android-assets.sh
        tests
        lint
        package
        python3 tools/audit_apk_16k.py app/build/outputs/apk/debug/app-debug.apk --strict
        ;;
    -h|--help) usage ;;
    *) usage >&2; exit 2 ;;
esac
