#!/usr/bin/env bash
# For disposable GitHub Actions emulators only. Do not use on a connected device.
set -euo pipefail

[[ "${GITHUB_ACTIONS:-}" == true && $# == 1 ]] || { echo "CI emulator and a diagnostic path required" >&2; exit 64; }
serial=${ANDROID_SERIAL:-$(adb get-serialno)}
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || { echo "Refusing a non-emulator target" >&2; exit 64; }
a=(adb -s "$serial")
out=$1

"${a[@]}" shell input keyevent KEYCODE_WAKEUP
"${a[@]}" shell wm dismiss-keyguard
"${a[@]}" shell svc power stayon true

launcher_block='Application Not Responding: com.android.launcher3'
"${a[@]}" shell dumpsys window windows > "$out.before.txt"
if grep -Fq "$launcher_block" "$out.before.txt"; then
  # The AOSP launcher overlay steals the emulator's keyboard and clipboard focus.
  # Recover that system component only; never hide an ANR from the app under test.
  "${a[@]}" shell am force-stop --user current com.android.launcher3
fi

# Leave the launcher in the background on a lightweight Android system activity.
"${a[@]}" shell am start -W -a android.settings.SETTINGS > "$out.prepare.txt"
"${a[@]}" shell dumpsys window windows > "$out.after.txt"
if grep -Fq "$launcher_block" "$out.after.txt"; then
  echo "Launcher ANR still overlays the test display" >&2
  exit 1
fi
