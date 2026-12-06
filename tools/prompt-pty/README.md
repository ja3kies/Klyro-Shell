# Prompt editor: isolated regression

Run `KLYRO_PTY_BLE=/path/to/out/ble.sh python3 tools/prompt-pty/check_editor.py`
with Bash, Python and pexpect. The fixture accepts the checked host build of
[ble.sh 152942758f56](https://github.com/akinomyoga/ble.sh/tree/152942758f567e51fd17bdc7b3783d27b3c476aa)
(BSD 3-Clause), contrib `d2109203480a7dfe1dead5f5f8f9f15a9146c90d`. It does
not fetch a dependency or read existing user files.

This checks the app's editor assets against an isolated Bash PTY and uses only
synthetic in-memory suggestions. The separate JVM tests cover the private store,
review timing, and event rejection. Android does not yet provision or opt into
this editor; no production login changes. This branch is excluded from Preview
publication.

Remaining acceptance: package the pinned engine under its license; wire the
session-scoped bridge to Android's no-backup store and the opt-in/clear controls.
Verify that ordinary login, PRoot, the Android keyboard and the dock Right key
work on ARM64. Confirm an active suggestion cannot submit a command, and that
private mode/clear invalidate suggestions in open sessions. Never route command
history or privileged actions through ANSI/OSC output.
