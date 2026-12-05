# UX structural pass — 2026-12-01

Scope: screen-by-screen structural UX review of Klyro Shell, with the first
high-impact fixes applied. This is implementation evidence, not device UX
validation. The app is still **not visually validated on hardware** in this
environment.

## Baseline

- Repository: `ja3kies/Klyro-Shell`
- HEAD when the pass was recorded: `4fd56783` (the structural changes below
  landed in `cf60d7a7`; later DevTools work is concurrent and noted separately)
- Platform: Termux on Android aarch64; no attached Android device
  (`adb devices` empty)

## Structural changes in this pass

1. **Terminal keyboard pages are discoverable.**
   - Removed the non-interactive 12 dp dot row and the only page switch that
     lived in the overflow menu.
   - Added `KlyroKeyboardModeSwitch` in the always-visible terminal tab strip:
     labelled **Pinned** / **Keys**, selected semantics, TalkBack action label,
     48 dp minimum target.
   - Removed the dot row from the terminal column, returning 12 dp to the PTY
     viewport.
2. **Home destinations are persistent.**
   - Plugins and Settings were the last items of Home's scroll and could be
     below the fold before Bash existed.
   - They now sit in `KlyroHomeUtilityBar`, outside the scroll, with 48 dp
     actions, roles, labels, and the existing plugin/settings routes.
3. **Workspace session management is direct.**
   - Removed the global Edit/Done mode and the decorative infinite
     rotation/translation animation.
   - Every session row now has a standard 48 dp actions menu (Rename, Close
     session); close still requires the existing consequence confirmation.
4. **Command Palette pinning is compact.**
   - Replaced per-row “Pin/Unpin” text buttons with a 48 dp icon toggle using
     filled/outline pin glyphs and an explicit accessible name, reducing row
     density while preserving state.

Supporting fixes required to keep the tree buildable:

- Added the 16 missing Hugeicons vector drawables referenced by the concurrent
  DevTools palette work (MIT, sources recorded in each file).
- Fixed two Kotlin compile errors in the concurrent DevTools catalog
  (`\u2028`/`\u2029` escapes and a self-referential default argument).
- Removed redundant non-null assertions/conditions that produced compiler
  warnings in `TerminalPane`.

## Verification evidence

| Check | Command | Result |
|---|---|---|
| Python source contracts | `python -m unittest discover -s tools -p 'test_*.py'` | **674 tests, OK** |
| Kotlin compile | `./gradlew :app:compileDebugKotlin` (NDK tasks excluded) | **BUILD SUCCESSFUL** |
| Android test compile | `./gradlew :app:compileDebugAndroidTestKotlin` | **BUILD SUCCESSFUL** |
| JVM unit tests | `./gradlew :app:testDebugUnitTest` (NDK tasks excluded) | **491 tests, 0 failures, 0 errors, 1 skipped, 74 files** |
| Android Lint | `./gradlew :app:lintDebug` (NDK tasks excluded, single worker) | **BUILD SUCCESSFUL — 0 errors, 71 warnings** |
| Compose instrumented tests | `:app:connectedDebugAndroidTest` | **Blocked** — no device/emulator |

The earlier lint failure was an AGP detector crash on `KlyroDevToolsBridge.kt`
(`AsyncExecutionService.getService`). After the daemon restart and the bridge
changes it completes; the report contains no errors and only long-standing
advisory warning classes (UseKtx 33, UnusedResources 20, GradleDependency 6,
plus single-instance advisories).

## Implemented vs tested vs validated

- **Implemented:** all four structural changes and the supporting build fixes.
- **Tested:** Python contracts, Kotlin compile, JVM suite, and the new Compose
  `KlyroKeyboardModeSwitchUiTest` (added, not executed here). Source contracts
  cover the Home utility bar, keyboard switch, direct workspace session actions,
  and palette pin control.
- **Device-validated:** none. TalkBack, 200% font, landscape, light/dark visual
  comparison, IME behaviour, and lifecycle restoration remain unverified.

## Follow-up blind spot closure

Three additional application-wide issues were found and fixed after the
structural pass:

1. **Settings Back disagreed with the visible Back control.** System Back
   dismissed the whole sheet while the on-screen arrow moved one level up.
   Both now use `KlyroSettingsBackPolicy`; `KlyroSettingsBackPolicyTest`
   covers every section and an unknown section.
2. **Workspaces was unreachable from Home until a second workspace existed.**
   The “Last workspace” row was gated on `workspaces.size > 1`, which also hid
   the only Home route to “New workspace”. The row is now always present,
   labelled Workspaces, and shows the current workspace name.
3. **Cancelling a developer-tool confirmation discarded the typed argument.**
   The picker is now cleared only after `dispatch()` actually queues the
   command, so both Cancel and a rejected dispatch keep the text for retry.
   `KlyroDevToolsArgumentUiTest` covers the flow and the mobile-design source
   contract guards the ordering.

A separate accessibility fix was also applied to the keyboard page switch: its
label and icon now name the visible page so `selected` is not contradicted.

## Remaining blockers and next priorities

1. Run `connectedDebugAndroidTest` and screenshot/TalkBack checks on an ARM64
   device. Hosted x86 emulators cannot load Klyro's ARM64-only native libraries.
2. Validate the tab-strip switch under extreme width pressure; the label is
   currently allowed to ellipsize.
3. Re-check the Home utility bar at 200% font and in landscape.
4. Validate palette pin toggle focus traversal against the row's insert action.
5. Validate workspace session menus after closing the last session in a
   workspace.
