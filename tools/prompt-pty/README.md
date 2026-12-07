# Prompt editor: isolated regression

Run `KLYRO_PTY_BLE=/path/to/out/ble.sh python3 tools/prompt-pty/check_editor.py`
with Bash, Python and pexpect. The fixture accepts the checked host build of
[ble.sh 152942758f56](https://github.com/akinomyoga/ble.sh/tree/152942758f567e51fd17bdc7b3783d27b3c476aa)
(BSD 3-Clause), contrib `d2109203480a7dfe1dead5f5f8f9f15a9146c90d`. It does
not fetch a dependency or read existing user files.

Run `check_mailbox.py` with the same environment to exercise the shipped
mailbox, including revocation between rendering and pressing Right.

The host suites use isolated Bash PTYs and synthetic history. JVM tests
cover ranking, clearing, bounded parsing, and revocation. The Android branch
wires the same assets to a retained session, watches the private mailbox
off the main thread, and exposes the opt-in in Keyboard settings. It is
still excluded from Preview publication.

The settings Android job verifies opt-in, clearing and FileObserver transport
on x86-64. This is not a test of Termux Bash inside its ARM64 PRoot. Before
publishing, verify normal login, PRoot, the Android IME and the dock Right
key on ARM64. Ghost text must never submit a command, and private mode/clear
must invalidate old suggestions without touching the regular Bash history.
No command records or privileged actions travel through terminal output.
