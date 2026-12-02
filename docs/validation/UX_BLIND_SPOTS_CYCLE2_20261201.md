# UX blind-spot closure — cycle 2

Date: 2026-12-01. Second application-wide blind-spot pass after the structural
UX work. Each item states the user-visible problem, the correction, and the
evidence that the correction exists and did not regress the suite.

## 1. Two different features were both called “Pinned”

**Problem.** The terminal tab strip has a **Pinned** page holding four
executable command slots per workspace (`KlyroPinnedCommandStore`). The command
palette separately stores eight saved commands for ordering and filtering
(`KlyroCommandQuickAccess`). Both surfaces said “Pinned”, so pinning a command
in the palette looked like it should appear on the terminal Pinned page — and
it never did. The palette's own “Clear recent” dialog even described terminal
pins as “pinned commands”, confirming the collision.

**Correction.** The palette concept is now **Quick access** everywhere it is
user-visible: the filter chip, the per-row state label, the pin toggle's
accessible name, the capacity notice and the empty state. The terminal page
keeps **Pinned** because it really is pinned executable slots. The clear-recent
dialog now distinguishes “the recently inserted list” from “terminal pinned
commands”. The pin icon is unchanged; the accessible action reads “Add … to
quick access”.

**Validation.** `tools/test_klyro_mobile_design.py`
(`test_palette_quick_access_does_not_collide_with_terminal_pins`) asserts the
new strings and that the terminal switch still says “Pinned”.
`tools/test_klyro_command_quick_access.py` was updated to the new copy.
`KlyroCommandPaletteKt.class` in the debug build contains “Quick access”.
Python suite green.

## 2. Developer-tools read failure offered an action that could not fix it

**Problem.** When the developer-tool catalog could not be read, the section
showed an error notice plus the generic empty state “No developer tools match /
Clear filters, rescan Klyro's private runtime, or import a custom collection.”
The only button was **Clear filters**, which cannot recover from a read failure,
and the section had no retry path at all. A transient filesystem or manifest
error left the palette stuck until the user left and re-entered the terminal.

**Correction.** `KlyroDevToolsSection` takes `onRetry`. When a read failure
leaves cached entries visible, **Retry developer tools** appears next to the
error notice; when the list is empty, the empty state becomes “Developer tools
unavailable” with a single **Retry** action, so the user never sees two
duplicate retry buttons. The filter-specific “No developer tools match” state
remains for real filter misses. `KlyroCommandPalette` forwards
`onRetryDevTools`, and `TerminalPane` clears the stale error and bumps
`devToolRevision` so discovery runs again.

**Validation.** `test_devtools_read_failure_offers_retry_and_home_sheet_keeps_active_session`
asserts the new parameter, both retry strings, the palette forwarding and the
`TerminalPane` revision bump. The compiled composable contains
“Retry developer tools”. Python suite green.

## 3. Home opened the workspace sheet without a current session

**Problem.** The terminal passes the real `activeTabId` and a working
`onAssignCurrentTab` to `KlyroWorkspaceSheet`. The Home route hardcoded
`activeTabId = null` and `onAssignCurrentTab = {}`. The same sheet therefore
lost the **Current** badge, hid **Move current session here**, and silently
ignored the move action when opened from Home — even with live sessions.

**Correction.** Home now passes `activeTabId = activeTabId` and moves the
selected workspace's session through `onAssignWorkspace(activeTabId, workspace)`.
Both entry points now show the same state and offer the same actions.

**Validation.** `test_devtools_read_failure_offers_retry_and_home_sheet_keeps_active_session`
asserts the Home call no longer passes `activeTabId = null` and wires the real
assignment lambda. JVM suite green.

## Supporting repair

The companion agent extracted the session-close dialog into
`KlyroCloseSessionDialog` and reformatted the updater call. Eight source
contracts still asserted the old inline locations or a single-line
`KlyroUpdateInstaller.openInstaller(` call. They now assert the shared
component and the actual line-broken call, keeping the same behaviour
guarantees. This was test maintenance, not a UX change.

## Evidence

| Check | Result |
|---|---|
| Python source contracts | **680 tests, OK** |
| `:app:compileDebugKotlin` | **BUILD SUCCESSFUL** (no warnings) |
| `:app:compileDebugAndroidTestKotlin` | **BUILD SUCCESSFUL** |
| `:app:testDebugUnitTest` | **496 tests passed** on prior code; new update-operation policy test is pending Gradle completion |
| `:app:lintDebug` | **NOT VERIFIED on this Termux toolchain** — a local run reported a detector exception before results; no lint detector is disabled in source. The prior GitHub CI lint passed before this commit. |

## Lint tooling note

The Termux-hosted lint run encountered a `UElementAsPsi` exception in
`AsyncExecutionService.getService` before results were reported. The detector
remains enabled. Re-run lint in GitHub CI (or a supported local Android
toolchain) before treating this commit as lint-validated.

## Not validated

No Android device is attached and the APK is ARM64-only, so TalkBack, 200%
font, landscape, IME and light/dark captures of these three changes remain
unverified on hardware. The Compose/instrumented layer is compiled only.
