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

## Cycle 2 continuation — 2026-12-03

The following blind spots were closed in the continuation pass. They are
numbered after the three above and keep the same evidence vocabulary:
implemented in source, covered by a JVM/source/Compose contract where noted,
and still pending real-device validation where interaction or feel matters.

### 4. Export dialog lost validation and rotation state

**Problem.** The export path dialog validated only after leaving the dialog, a
bad path dismissed it, and rotating recreated the dialog without the typed path,
the inline error, or the in-flight system picker target. The field also had no
upper bound.

**Correction.** `exportPathError` is saved as `klyro_export_error` and restored;
an invalid path keeps the dialog open with an inline error; editing clears the
error. The path is capped at 512 code points through `KlyroTextLimit`, and
`pendingExportPath` survives recreation so the system picker target is not lost.

**Validation.** `MainActivity` source contract asserts the saved keys, the
`takeCodePoints(..., 512)` cap and the surviving dialog. Python suite green.

### 5. Home technical details collapsed on rotation

**Problem.** `showTechnicalDetails` was plain `mutableStateOf`, so rotating Home
closed the panel and hid the warnings the user was reading.

**Correction.** The flag is written to `onSaveInstanceState` as
`klyro_show_technical_details` and restored in `onCreate`.

**Validation.** `MainActivity` source contract asserts the key is both written
and read. `:app:compileDebugKotlin` green.

### 6. Home recent-session card lost the workspace

**Problem.** The card showed either the workspace or the directory, so a
session with both lost one of its identifiers.

**Correction.** `KlyroHomeRecentSessionCard` shows `recent.workspace` and a
separate directory line instead of replacing one with the other.

**Validation.** Card source contract and Home Compose contract. JVM suite green.

### 7. Runtime warning summary implied it showed every warning

**Problem.** The summary said “N runtime warnings” while only the first line was
rendered, so the remaining warnings looked resolved or missing.

**Correction.** The copy now says “first shown; open technical details for all”
when more than one warning exists, and the technical-details action remains in
the card.

**Validation.** `MainActivity` source contract asserts the new copy. Python
suite green.

### 8. Empty states advertised a chevron on non-navigation actions

**Problem.** Retry, clear and no-match actions used the trailing chevron, which
promises a new screen but only changes state in place.

**Correction.** `KlyroEmptyState` gained `trailing: Boolean`. Action-only states
pass `false`; navigation states keep `true`.

**Validation.** `KlyroUiComponents` source contract and the existing
empty-state Compose contracts. Android-test compilation green.

### 9. Counts were hard-coded singular or plural

**Problem.** The import toast, plugin counts, and workspace/colour counters
produced copy such as “1 commands” and “2 command”.

**Correction.** Shared `KlyroCounts.of(count, singular)` returns the correct
noun. The import toast, plugin command counts, workspace counter and colour
counter now use it.

**Validation.** `KlyroCountsTest` JVM tests plus Python source contracts. JVM
suite green.

### 10. Workspace editor conflated duplicate names with save failures

**Problem.** A duplicate name and a storage failure produced the same generic
message, a failed session move was silent, and the error was not announced.

**Correction.** Duplicate detection is explicit; save failures report their own
message; the editor error is a polite live region; the workspace counter is
pluralized; a failed move keeps the sheet open and reports the failure.

**Validation.** `KlyroWorkspaceSheet` source contract and workspace regression
tests. JVM/source suite green.

### 11. Pinned command edit/run/delete state did not survive rotation

**Problem.** Rotating while editing a pin, reviewing a run-now command, or after
a failed delete dropped the dialog, the error, or the target session binding.

**Correction.** `editingId`, `pendingRunId`, editor validation, rejection state
and delete failure are saved/restored. The run review remains bound to the
target session and closes if that session changes.

**Validation.** `KlyroPinnedCommands` source contracts, policy/run-review JVM
tests, and the pinned-command Compose tests. Android-test compilation green.

### 12. Palette feedback and preference writes were not rotation-safe or failure-aware

**Problem.** Palette feedback disappeared on rotation, a pin write ignored
`commit()` failure, and a failed clear-recent closed the dialog without saying
the history was still there.

**Correction.** Feedback and caution state use `rememberSaveable`; pin writes
use checked `commit()` and roll back on failure; clear-recent failure keeps the
dialog open and shows an error.

**Validation.** `KlyroCommandPalette` source contract and quick-access
JVM/source contracts. JVM suite green.

### 13. Developer-tools confirmation could resurrect stale state

**Problem.** The confirmation was keyed by transient state, so re-entering the
section could show stale confirmation or feedback, or confirm a different entry.

**Correction.** The pending confirmation is gated by saved `id` plus argument
and resolved against the current catalog; entering a new entry clears stale
feedback.

**Validation.** `KlyroDevToolsSection` source contract and
`KlyroDevToolsArgumentUiTest`. Android-test compilation green.

### 14. Freeze-report delete/export gave no progress or retry

**Problem.** Deleting a report could leave the dialog busy with no progress and
no retry after a failure; exporting showed no progress.

**Correction.** Delete shows “Deleting report…”, keeps the report and a
retryable error on failure, and disables dismissal while the IO runs. Export
sets “Exporting ZIP…” before starting the background write.

**Validation.** `FreezeReportsPane` source contract and freeze UI contracts.
Android-test compilation green.

### 15. Plugin removal could be dismissed mid-load and counts were singular

**Problem.** While the registry was loading, the remove dialog said nothing
about loading and Cancel was disabled; counts said “1 commands”.

**Correction.** The dialog shows “Loading plugin…”, Cancel stays enabled, and
plugin/command counts use `KlyroCounts`.

**Validation.** `KlyroPluginsPage` source contract and plugin UX contracts.
Python suite green.

### 16. Saved colours advertised “Use” when they could not become an accent

**Problem.** A saved custom colour that cannot be applied as an accent still
said “Use”, and the click did nothing.

**Correction.** `selectableAccentId` gates the action. Unavailable colours say
“Not an accent color”, expose the reason to TalkBack, and are disabled.

**Validation.** `KlyroColorPickerDialog` source contract and saved-accent
contracts. JVM/source suite green.

### 17. Haptic feedback was heavy and inconsistent across surfaces

**Problem.** Terminal extra keys had no explicit cue, the terminal bell used the
heavy `KEYBOARD_TAP`, and page/session switching had no cue. The same app felt
different depending on which control was touched.

**Correction.** Shared `KlyroHaptics` maps `TAP`/`TOGGLE` to the light
`TextHandleMove` tick and `LONG_PRESS` to the standard long-press cue. The bell
uses `CLOCK_TICK`. Pinned shortcuts, the keyboard page switch and the session
drawer use the shared cues. Klyro never uses `Vibrator` or
`FLAG_IGNORE_GLOBAL_SETTING`, so the platform touch-feedback setting remains
authoritative.

**Validation.** `KlyroHapticsTest` JVM tests; `TerminalExtraKeyUiTest` and
`KlyroSessionDrawerUiTest` Compose tests compiled; `tools/test_klyro_soft_haptics.py`
source contract. Hardware feel is still blocked.

## Evidence

| Check | Result |
|---|---|
| Python source contracts | **701 tests, OK** |
| `:app:compileDebugKotlin` | **BUILD SUCCESSFUL** (one deprecation warning) |
| `:app:compileDebugAndroidTestKotlin` | **BUILD SUCCESSFUL** |
| `:app:testDebugUnitTest` | **513 tests, 0 failures, 0 errors, 1 skipped** |
| `:terminal-emulator:testDebugUnitTest` | **55 tests, 0 failures, 0 errors, 0 skipped** |
| Combined JVM | **568 tests, 0 failures, 0 errors, 1 skipped** |
| `:app:lintDebug` | **BUILD SUCCESSFUL — 0 errors, 81 warnings** |
| Compose instrumented tests | **Compiled only** — no device or emulator execution |
| Full APK assembly | **Blocked** — Termux aarch64 cannot run the bundled NDK `ndk-build` |

## Lint tooling note

The early Termux lint run hit a `UElementAsPsi` exception in
`AsyncExecutionService.getService`. Commit `57a3f232` restored full detector
coverage after `56fa8a59` had temporarily disabled only that detector. The
current run completed with all detectors enabled: 0 errors, 81 warnings.

## Not validated

No Android device is attached and the APK is ARM64-only, so TalkBack, haptic
strength/feel, 200% font, landscape, IME and light/dark captures remain
unverified on hardware. The Compose/instrumented layer is compiled only.
