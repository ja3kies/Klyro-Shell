# Klyro Shell support matrix

## Supported runtime

| Item | Support |
|:--|:--|
| CPU / ABI | **ARM64 (`arm64-v8a`) only** |
| Android version | **Android 8.0 / API 26 minimum**; target SDK 36 |
| Other ABIs | **No x86_64 or ARM32 build is produced or supported** |
| Hosted emulators | Standard x86/x86_64 emulators cannot run Klyro's ARM64 native libraries; an ARM64 system image or real ARM64 device is required |
| Distribution | GitHub CI release/Preview artifacts only; local debug builds can have a different key and lower `versionCode` |
| In-app sideload updates | Require `REQUEST_INSTALL_PACKAGES` and the user granting **Install unknown apps** for Klyro. Without it, the Android installer handoff is blocked |

## Evidence status

The 2026-12-03 security audit records **no device evidence**: no Android device was attached during that audit, and the hosted x86 emulator was blocked for native execution. A green build or JVM/instrumented CI run proves compilation and static checks only. It does **not** establish that PRoot, Bash, package management, keyboard behavior, or accessibility work on a device.

## Physical-device test matrix still required

Run on at least one real ARM64 Android 8+ device and record per-device results. An ARM64 emulator can supplement, not replace, this matrix.

| Area | Required checks |
|:--|:--|
| Accessibility | TalkBack navigation and focus order; no unlabeled controls; no trapped focus |
| Display | 200% font size; landscape rotation; no clipped terminal controls or dialogs |
| Text entry | External IME / hardware keyboard; composition, prediction, selection and paste |
| Feedback | Haptics behave as intended and respect system settings |
| Theming | Light and dark themes, including status/navigation bar contrast |
| Lifecycle | Process death and restoration of sessions/scrollback; foreground service survival |
| Background | Background/foreground transitions, notification behavior, session cleanup |
| Runtime | Bootstrap extraction, symlinks, PRoot startup, Bash launch, and real package-manager operations inside Klyro's private userland |
| Updates | Install over the previous Klyro-signed build, verify certificate continuity, digest, and `REQUEST_INSTALL_PACKAGES` handoff |

Until these rows have dated evidence, the corresponding behavior is **unverified**, not passed.
