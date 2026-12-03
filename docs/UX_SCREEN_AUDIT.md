# Klyro Shell — screen-by-screen UX audit ledger

Persistent working ledger for the structural UX pass. It records what has been
audited, what was changed, how it is verified, and what is still unknown.
A screen is only **Complete** when every criterion in its row is implemented,
covered by a test or device capture, and has no open P0/P1 finding.

Status vocabulary:

- **Device-validated** — exercised on a real Android device with screenshots
  and TalkBack/large-font checks.
- **Tested** — Compose/JVM/source contract covers the behaviour; still not
  visually confirmed on hardware.
- **Implemented** — code exists, no failing test, but no dedicated coverage yet.
- **Blocked** — cannot be validated here (no attached device, ARM64-only APK).
- **Open** — known structural finding not yet resolved.

## Global completion criteria

1. Every screen has one primary goal, one primary action, and no dead end.
2. Every top-level destination (Home, Terminal, Workspaces, Settings,
   Plugins, Command Palette) is reachable from where the user needs it without
   hunting through a scroll or an overflow menu.
3. All interactive targets are at least 48 dp and expose role, label, state,
   and an accessible name.
4. Empty, loading, error, disabled, destructive, and success states are
   explicit and use the shared Klyro components.
5. No animation is required to understand or operate the screen; motion
   respects the system/Home motion setting.
6. Back, scrim, IME, rotation, large font, and light/dark themes do not lose
   user input or strand the user.
7. No screen duplicates a route that exists in the persistent chrome.

## Screen ledger

| # | Screen / journey | Structural finding and decision | State | Evidence |
|---|---|---|---|---|
| 1 | Home — launch, install, verify, repair | Settings/Plugins were the last items in the scrollable column and could be below the fold before Bash exists. They are now a persistent bottom utility bar outside the scroll. CTA and runtime status keep the scroll for context. | Implemented + source-tested | `KlyroHomeUtilityBar`; home semantics/settings contracts; device pending |
| 2 | Home — recent session / workspace | One “Return to terminal” card resumes the active session and includes its name, directory and retained-output state. A **Workspaces** row stays visible, so “New workspace” is reachable before a second workspace exists. | Compose test added; Android execution pending | `KlyroHomeRecentSession`, `KlyroHomeRecentSessionCard`, `MainActivity`; device pending |
| 3 | Home — runtime status card | Recheck, technical details, warnings, repair entry stay in the card; repair is gated while live sessions exist. | Implemented + source-tested | MainActivity + `KlyroRuntimeRepairPolicy`; device pending |
| 4 | Terminal — tab strip and chrome | The old pinned-command route was an overflow item plus a 12 dp non-interactive dot row. A labelled **Pinned/Keys** switch now lives in the always-visible tab strip; the dot row is removed, so the terminal viewport is not reduced. The label and icon name the page currently shown, matching `selected`. | Implemented + Compose test | `KlyroKeyboardModeSwitch`, `KlyroKeyboardModeSwitchUiTest`; device pending |
| 5 | Terminal — extra key rows | ESC/TAB/CTRL/ALT/SHIFT/FN, smart ALL, arrows/END/FIND/CLEAR; compact height uses one scrollable row to preserve PTY height. | Implemented | `TerminalExtraKey`; key-layout contract; device pending |
| 6 | Terminal — pinned commands | Four executable slots per workspace, insert/run-now distinction, per-slot options, add/edit/delete/reorder. Run-now previews the exact command, warns about existing Bash input and closes if its target session changes. | Implemented + JVM/source-tested + Compose tests compiled | `KlyroPinnedCommand*`; policy and run-review tests; Android execution pending |
| 7 | Terminal — command palette | Search, Quick access/Available filters, recent insertions, caution review. The saved-command list is called **Quick access**, not “Pinned”, so it no longer collides with the terminal's four executable pinned slots. The toggle is a compact icon with a filled/outline state. | Implemented + source-tested | `KlyroCommandPalette`; quick-access JVM tests; terminology contract; device pending |
| 7b | Command Palette — Developer tools | Concurrent feature work (not part of this structural pass): categorised Termux developer commands with argument entry, availability, favourites, explicit confirm for state-changing commands, and insert-only delivery. A cancelled confirmation keeps the typed argument, and a rejected dispatch keeps the picker open for retry. A read failure now offers **Retry developer tools** instead of a “Clear filters” action that cannot fix it. | Implemented + JVM-tested + Compose test | `KlyroDevToolsCatalog`, `KlyroDevToolsBridge`, `KlyroDevToolsSection`; 26+ JVM tests; `KlyroDevToolsArgumentUiTest`; device pending |
| 8 | Workspaces — list and session management | Edit mode used a rotating/jittering row animation and duplicated rename/close behind a global mode. Removed. Session close distinguishes live process termination from discarding finished output. Failed workspace deletion now preserves the catalog and keeps a retryable, announced dialog. The Sessions subsection is now a semantic heading. | JVM failure-path test passed; Compose UI assertion added, execution pending | `KlyroWorkspaceSheet`, `KlyroWorkspaceStore`, workspace regression tests; device pending |
| 9 | Sessions — action sheet, rename, new terminal | Opening a tab's overflow focuses that session; destructive close keeps confirmation; new terminal starts directly without a one-option shell chooser. | Tested in Compose source; Android execution pending | `KlyroSessionSheets`, `FinishedSessionUiTest`; device pending |
| 10 | Terminal — select/paste/search | Selection is read-only and copied explicitly; multiline paste is reviewed; FIND keeps the last query and shows match position. | Implemented | `TerminalActionPolicy`, `TranscriptSearch`; JVM tests; device pending |
| 11 | Settings — Home / Appearance / Keyboard / Storage / Privacy / Diagnostics / About | Bottom sheet with section navigation, inline theme previews, font controls, storage grants, diagnostics, licenses. Shared modal geometry and 48 dp actions. System Back and the visible Back control both walk one level up (`freeze` → Diagnostics, section → Settings home) before closing. | Implemented + JVM/source-tested | `KlyroSettingsSheet`, `KlyroSettingsBackPolicyTest`; device pending |
| 12 | Plugins — Explore / Installed / detail / install | Two intents are separated by tabs, install requires explicit confirmation, and plugin state is restored on return. | Implemented + source-tested | `KlyroPluginsPage`; plugin UX contracts; device pending |
| 13 | Colour picker | Staged preset/HEX/alpha edits, saved favourites applied without entering edit, separate Apply/Cancel. | Implemented + JVM/Compose tests | `KlyroColorPickerDialog`; saved-accent tests; device pending |
| 14 | Freeze reports / diagnostics | Report list, deliberate-stall confirmation, “Hide details” toggle, copy/export paths. | Implemented + source-tested | `FreezeReportsPane`; freeze UI tests; device pending |
| 15 | Dialogs and overlays | Export/import, repair, close, delete, paste, command caution, and colour dialogs use Klyro modal theme; destructive actions use danger styling and explicit consequences. | Implemented + source-tested | cross-surface UX contracts; device pending |
| 16 | System states — back, IME, rotation, large font, themes, TalkBack | Back routes are explicit per surface; root uses safe-drawing + IME padding; layouts branch on width/font scale. | Partially tested | Compose UI tests + lint; **Device validation blocked** |
| 17 | Touch feedback — haptics | Terminal extra keys, pinned shortcuts, the keyboard page switch and the session drawer share one soft cue vocabulary. The terminal bell uses the light clock tick; long-press keeps its distinct cue. The platform “touch feedback” setting remains authoritative. | Implemented + JVM/source-tested + Compose tests compiled | `KlyroHaptics`, `KlyroSessionDrawer`, `OrynTerminalSessionClient`; `KlyroHapticsTest`, `TerminalExtraKeyUiTest`, `KlyroSessionDrawerUiTest`; device feel pending |

## This pass: implemented changes

1. **Pinned commands are discoverable.** Removed the hidden overflow toggle and
   the non-interactive dot row. Added an always-visible, labelled
   `KlyroKeyboardModeSwitch` in the terminal tab strip with selected state,
   TalkBack action label, and 48 dp target. Removing the dot row returns 12 dp
   to the terminal viewport.
2. **Home top-level navigation is persistent.** Plugins and Settings moved from
   the end of the Home scroll into a fixed bottom utility bar, so Settings is
   reachable before the Bash runtime exists and regardless of scroll position.
3. **Workspace session management is direct.** Removed the global Edit mode and
   the decorative infinite row animation. Each session row now exposes a
   standard actions menu for Rename and Close, with the existing consequence
   dialog.
4. **Command Palette pinning is compact and stateful.** Replaced per-row
   “Pin/Unpin” text buttons with a 48 dp icon toggle using filled/outline pin
   glyphs, reducing row density while keeping an explicit accessible name.
5. **Keyboard page switch matches its selected state.** The switch label and
   icon now name the page that is currently visible, and `selected` agrees with
   it. Previously the label named the *destination* page while `selected`
   described the current page, so TalkBack could announce “Keys, selected”
   while Pinned commands were on screen.
6. **Workspaces is reachable from Home before a second workspace exists.** The
   old “Last workspace” row was hidden while `workspaces.size == 1`, which also
   hid the only Home route to the sheet's “New workspace” action. The row is now
   always present, labelled Workspaces, and shows the current workspace name.
7. **Settings Back is consistent.** System Back used to dismiss the whole sheet
   while the visible Back arrow moved one level up. Both now use
   `KlyroSettingsBackPolicy`, with a JVM test for every section.
8. **Cancelling a developer-tool confirmation keeps the typed argument.** The
   picker is cleared only after `dispatch()` actually queues the command, so a
   Cancel no longer forces the user to retype paths or task names.
9. **Run-now pins require a session-bound final review.** Bash Readline input
   is not exposed to Klyro, so the exact command and a warning appear before
   sending payload plus Enter. Cancel dispatches nothing; changing target
   session closes the review. Insert-only pins stay one-tap.
10. **Workspace deletion reports persistence failure.** Mutations publish a
    copied catalog only after `SharedPreferences.commit()` succeeds. A failed
    delete keeps the sheet open, shows a retry message, and announces the error
    as a polite live region.

## Cycle 2 continuation — 2026-12-03

The continuation pass focused on state that disappeared under rotation, errors
that were indistinguishable, and touch feedback that felt heavier on one surface
than another.

1. **Export dialog keeps its context.** The relative path is capped at 512 code
   points, invalid input stays in the dialog with an inline error, and the
   dialog/path/error/picker target survive recreation.
2. **Home keeps its reading state.** Technical details stay expanded across
   rotation, and the recent-session card shows the workspace and directory as
   separate facts instead of one replacing the other.
3. **Warnings and empty states tell the truth.** A multi-warning summary says
   only the first warning is shown and points to technical details for all;
   retry/clear/no-match actions no longer show a navigation chevron.
4. **Counts are shared and correct.** `KlyroCounts` pluralizes the import toast,
   plugin command counts, workspace counter and colour counter.
5. **Editor and pin failures are specific and retryable.** The workspace editor
   distinguishes duplicate names from save failures, announces errors, and
   reports a failed session move. Pinned-command edit/run/delete state survives
   rotation, and delete failure keeps a retry path.
6. **Palette and developer tools cannot silently lose work.** Palette feedback
   survives rotation, pin writes use checked `commit()` with rollback, and a
   failed clear-recent keeps the dialog and reports the failure. Developer-tool
   confirmation is gated by saved id/argument and stale feedback is cleared.
7. **Secondary surfaces show progress and honest availability.** Freeze-report
   delete/export show progress and retry; plugin removal shows “Loading
   plugin…” with Cancel enabled; unavailable saved colours say they cannot be an
   accent instead of advertising “Use”.
8. **Touch feedback is one soft vocabulary.** `KlyroHaptics` maps taps and
   toggles to the light `TextHandleMove` tick, long-press to its distinct cue,
   and the bell to `CLOCK_TICK`. Terminal keys, pinned shortcuts, the keyboard
   page switch and the session drawer share it. The platform touch-feedback
   setting is never bypassed.
9. **Session close is one dialog.** `KlyroCloseSessionDialog` owns the
   live-process vs retained-output consequence on terminal, session and
   workspace surfaces, so the same destructive action does not explain itself
   differently depending on where it starts.

### Continuation status split

| Layer | Result |
|---|---|
| Implemented in source | All nine groups above |
| JVM/source-tested | `KlyroCountsTest`, `KlyroHapticsTest`, workspace/pin/palette/DevTools/freeze/saved-colour contracts, 701 Python tests |
| Compose-compiled | Empty-state, pinned-command, extra-key, session-drawer and DevTools tests |
| Device-validated | **None** — no attached device; ARM64-only APK |
| Blocked | Haptic feel, TalkBack, 200% font, landscape, IME, light/dark, full APK assembly |

## Verification split

| Layer | Result |
|---|---|
| Python source contracts | **701 tests, OK** |
| Kotlin compile (`:app:compileDebugKotlin`) | **BUILD SUCCESSFUL** (one deprecation warning) |
| Android test compile (`:app:compileDebugAndroidTestKotlin`) | **BUILD SUCCESSFUL** |
| JVM unit tests (`:app:testDebugUnitTest` + `:terminal-emulator:testDebugUnitTest`) | **568 tests, 0 failures, 0 errors, 1 skipped** (app 513; emulator 55) |
| Android Lint (`:app:lintDebug`) | **BUILD SUCCESSFUL — 0 errors, 81 warnings** |
| Compose instrumented tests | Added/updated; compiled, not executed |
| Screenshot / TalkBack / haptics / large-font / rotation | **Blocked** — no device attached; APK is ARM64-only and the hosted x86 emulator cannot load its native libraries |

## Open findings / next priorities

1. Validate the new Home utility bar and keyboard mode switch on a physical
   ARM64 device, including TalkBack, 200% font, and landscape.
2. Consider making the terminal tab strip switch icon-only under extreme width
   pressure; currently the label is allowed to ellipsize.
3. Audit first-run onboarding and every runtime-failure branch with real device
   captures.
4. Confirm the pin toggle does not conflict with the row's insert action under
   TalkBack focus traversal.
5. Re-check workspace session menus at 200% font and after closing the last
   session in a workspace.
6. **Resolved in the current direct-create flow:** the per-session “New
   terminal” action now starts Bash directly, matching the tab-strip “+”. The
   unused one-option chooser and its stale state/focus guards were removed;
   Compose regression coverage checks dispatch and disabled-at-cap semantics.
7. **Verify haptic feel on hardware:** terminal taps, long-press, the bell,
   pinned shortcuts, the keyboard page switch and session switching, with the
   system touch-feedback setting both on and off. The source contracts prove the
   cue choice; only a device can prove it feels soft and seamless.
