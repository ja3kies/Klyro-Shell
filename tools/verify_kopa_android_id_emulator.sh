#!/usr/bin/env bash
# For disposable Android emulators only. No signing secrets or distribution.
set -euo pipefail
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
legacy=com.klyro.shell
candidate=com.kopa.shell
adb install "$RUNNER_TEMP/kopa-legacy.apk"
adb shell "run-as $legacy sh -c 'printf legacy-only > identity-fixture'"
adb install "$RUNNER_TEMP/kopa-candidate.apk"
for pkg in "$legacy" "$candidate"; do
  adb shell pm path "$pkg" | grep -q '^package:'
  launch=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.LAUNCHER -p "$pkg" | tr -d '\r' | tail -n 1)
  [[ "$launch" == "$pkg/"* ]]
  adb shell am start -W -n "$launch" | grep 'Status: ok'
done
legacy_root=$(adb shell run-as "$legacy" pwd | tr -d '\r')
candidate_root=$(adb shell run-as "$candidate" pwd | tr -d '\r')
[[ -n "$legacy_root" && -n "$candidate_root" && "$legacy_root" != "$candidate_root" ]]
adb shell run-as "$candidate" test ! -e identity-fixture
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
log="$RUNNER_TEMP/identity-transfer.txt"
adb shell am instrument -w -e class com.oryn.terminal.ui.KopaMigrationIntegrationTest \
  "$candidate.test/androidx.test.runner.AndroidJUnitRunner" | tee "$log"
! grep -Fq 'FAILURES!!!' "$log"
grep -Fq 'OK (1 test)' "$log"
[[ "$(adb shell run-as "$legacy" cat identity-fixture | tr -d '\r')" == legacy-only ]]
