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
| 2 | Home — recent session / workspace | One recent session resumes directly. A **Workspaces** row is always visible and shows the current workspace, so the sheet (and “New workspace”) is reachable before a second workspace exists. | Implemented + source-tested | `KlyroHomeRecentSession`, `MainActivity` home route; JVM/source contracts; device pending |
| 3 | Home — runtime status card | Recheck, technical details, warnings, repair entry stay in the card; repair is gated while live sessions exist. | Implemented + source-tested | MainActivity + `KlyroRuntimeRepairPolicy`; device pending |
| 4 | Terminal — tab strip and chrome | The old pinned-command route was an overflow item plus a 12 dp non-interactive dot row. A labelled **Pinned/Keys** switch now lives in the always-visible tab strip; the dot row is removed, so the terminal viewport is not reduced. The label and icon name the page currently shown, matching `selected`. | Implemented + Compose test | `KlyroKeyboardModeSwitch`, `KlyroKeyboardModeSwitchUiTest`; device pending |
| 5 | Terminal — extra key rows | ESC/TAB/CTRL/ALT/SHIFT/FN, smart ALL, arrows/END/FIND/CLEAR; compact height uses one scrollable row to preserve PTY height. | Implemented | `TerminalExtraKey`; key-layout contract; device pending |
| 6 | Terminal — pinned commands | Four executable slots per workspace, insert/run-now distinction, per-slot options, add/edit/delete/reorder. Reached through the persistent Keys/Pinned switch. | Implemented + JVM/source-tested | `KlyroPinnedCommand*`; policy tests; device pending |
| 7 | Terminal — command palette | Search, Pinned/Installed filters, recent insertions, caution review. Pin is now a compact toggle icon with a filled/outline state instead of a full-width “Pin/Unpin” text button on every row. | Implemented + source-tested | `KlyroCommandPalette`; quick-access JVM tests; device pending |
| 7b | Command Palette — Developer tools | Concurrent feature work (not part of this structural pass): categorised Termux developer commands with argument entry, availability, favourites, explicit confirm for state-changing commands, and insert-only delivery. | Implemented + JVM-tested | `KlyroDevToolsCatalog`, `KlyroDevToolsBridge`, `KlyroDevToolsSection`; 26+ JVM tests; device pending |
| 8 | Workspaces — list and session management | Edit mode used a rotating/jittering row animation and duplicated rename/close behind a global mode. Removed. Every session row now has a direct 48 dp actions menu (Rename, Close session) with the existing close confirmation. Workspace name limits and counter use Unicode code points consistently. | Implemented + source-tested | `KlyroWorkspaceSheet`, `KlyroWorkspaceCatalogTest`; device pending |
| 9 | Sessions — action sheet and rename | Opening a tab's overflow focuses that session; destructive close keeps confirmation. New terminal creates the only verified shell, Bash, directly. | Implemented + Compose regression test | `KlyroSessionSheets`, `TerminalPane`; device pending |
| 10 | Terminal — select/paste/search | Selection is read-only and copied explicitly; multiline paste is reviewed; FIND keeps the last query and shows match position. | Implemented | `TerminalActionPolicy`, `TranscriptSearch`; JVM tests; device pending |
| 11 | Settings — Home / Appearance / Keyboard / Storage / Privacy / Diagnostics / About | Bottom sheet with section navigation, inline theme previews, font controls, storage grants, diagnostics, licenses. Shared modal geometry and 48 dp actions. System Back and the visible Back control both walk one level up (`freeze` → Diagnostics, section → Settings home) before closing. | Implemented + JVM/source-tested | `KlyroSettingsSheet`, `KlyroSettingsBackPolicyTest`; device pending |
| 12 | Plugins — Explore / Installed / detail / install | Two intents are separated by tabs, install requires explicit confirmation, and plugin state is restored on return. | Implemented + source-tested | `KlyroPluginsPage`; plugin UX contracts; device pending |
| 13 | Colour picker | Staged preset/HEX/alpha edits, saved favourites applied without entering edit, separate Apply/Cancel. | Implemented + JVM/Compose tests | `KlyroColorPickerDialog`; saved-accent tests; device pending |
| 14 | Freeze reports / diagnostics | Report list, deliberate-stall confirmation, “Hide details” toggle, copy/export paths. | Implemented + source-tested | `FreezeReportsPane`; freeze UI tests; device pending |
| 15 | Dialogs and overlays | Export/import, repair, close, delete, paste, command caution, and colour dialogs use Klyro modal theme; destructive actions use danger styling and explicit consequences. | Implemented + source-tested | cross-surface UX contracts; device pending |
| 16 | System states — back, IME, rotation, large font, themes, TalkBack | Back routes are explicit per surface; root uses safe-drawing + IME padding; layouts branch on width/font scale. | Partially tested | Compose UI tests + lint; **Device validation blocked** |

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
9. **The single-shell chooser added a redundant step.** The session action now
   creates the only supported shell, Bash, directly and names it explicitly.
   The chooser overlay and its lifecycle/focus branches are removed. A Compose
   interaction test covers direct creation and the eight-session limit.
10. **An empty workspace had no local recovery action after its last session
    closed.** The empty state now offers “New Bash terminal” only after runtime
    verification and below the eight-session limit. It creates a shell in the
    selected workspace and closes the sheet. Instrumented scenarios cover both
    the last-session path at 200% font scale and the pre-verification disabled
    state.
11. **Developer-tool favorite buttons sit inside a clickable command card.** A
    Compose regression test verifies that favoriting toggles state without
    opening command confirmation or dispatching a command.
12. **The terminal keyboard page label needed large-font coverage.** A Compose
    test verifies the visible label and selected semantics at 200% font scale.
13. **Workspace-name limits counted UTF-16 code units while calling them
    characters.** A supplementary Unicode character used two slots and reduced
    the available name length. Draft clipping, normalization, and the counter
    now use Unicode code points, so emoji remain intact and use one slot each.
    The JVM regression test covers clipping at the limit, remaining count, and
    normalized formatting characters.
14. **Session rename enforced a different Unicode limit from the session
    model.** Its input guard used `String.length`, rejecting names that the
    shared catalog accepts. The guard now counts code points; an instrumented
    regression test checks accepted input, rejects the 33rd point, and verifies
    that Save forwards the complete name.
15. **Multiline-paste review overstated Unicode text length.** Its preview
    bounded UTF-16 safely but described those code units as characters. The
    review now reports code-point counts; a JVM test checks the displayed
    preview/source count inputs with supplementary characters.
16. **Home labelled an exited session as resumable.** The card disclosed that
    output was retained, but its accessibility action still promised “Resume”.
    Finished sessions now say “Open finished session” and identify the exited
    state; active sessions retain “Resume”. A JVM test covers both labels.
17. **Terminal shortcut presses had no explicit haptic feedback.** Added a
    light tap response and a distinct long-press response to the custom key
    controls. Compose interaction tests assert exactly one response and that a
    long press still does not dispatch the short key; device execution remains
    pending.
18. **Developer tools announced the wrong first action for argument commands.**
    The row said “Review” or “Insert” although its first activation only opens
    the argument form. Its accessible action label now follows the actual step:
    enter arguments, complete a required value, then review. A Compose
    semantics test checks the label at each transition.
19. **Rejected developer-tool dispatch discarded the typed argument.** The
    terminal can reject a command after the review step when the prompt or
    session is no longer ready. Failed dispatch now keeps the argument form
    and text available for retry; a Compose interaction test covers the error
    path.
20. **Workspace duplicate names were only reported after Save.** The editor
    now checks the catalogue's case-insensitive uniqueness rule as the user
    types, explains the conflict inline, and disables Save. JVM and Compose
    regressions cover duplicate, normalized, and self-rename cases; the Compose
    test is compiled but still needs Android execution.
21. **Compose motion ignored two Android animation scales.** The shared motion
    gate observed only animator duration; zero window or transition scale did
    not stop Klyro's decorative motion. It now observes all three Android
    scales and disables motion if any is zero. A JVM policy test covers each
    scale and invalid input; device settings-change behavior remains untested.
22. **Duplicate saved-color names were indistinguishable to screen readers.**
    Existing favorites may share the default name “Custom”; use, edit, and remove
    actions now append the saved HEX value to their accessible names. JVM and
    Compose semantics tests cover duplicate labels without changing stored names.
23. **Unread session output relied on a color dot alone.** Inactive tabs now
    show a text “NEW” badge until selected, while preserving the
    existing TalkBack state description. A Compose regression checks badge
    presence and removal; Android execution remains pending.
24. **Terminal shortcut taps used a text-selection haptic.** The shared key
    control now requests Android's `KEYBOARD_TAP` feedback; long-press stays
    distinct. A Compose test records the platform constant and confirms one key
    dispatch. Physical haptic strength remains device-dependent.
25. **Removed plugins retained their expanded-row ID.** Reinstalling a plugin
    with the same stable ID could reopen its command list unexpectedly. The
    registry reconciliation now clears expansion only after a successful read
    confirms the ID is absent. A Compose install/expand/remove/reinstall flow
    is added; execution remains pending Android.
26. **Home runtime-card expansion ignored reduced-motion settings.** Its
    `animateContentSize()` used the default spring outside the motion gate. The
    shared Klyro size modifier now snaps when motion is disabled; a Compose
    clock test checks the target size on the first frame.
27. **Home illustration covered the status-bar surface and its color animation
    retriggered system-bar synchronization every frame.** A solid backdrop now
    fills the status inset with the active Klyro chrome; icon contrast follows
    the theme. The effect now keys only on navigation and theme. A Compose
    pixel test checks the backdrop color. GitHub issue #13 remains open pending
    Pixel portrait/landscape verification.
28. **A whitespace-only session rename disabled Save but also blocked Back and
    outside dismissal; IME Done silently did nothing.** Rename now compares the
    normalized name consistently, closes unchanged input on Done, and preserves
    the unsaved-edit guard for actual changes. A Compose IME regression test is
    added.
29. **HEX color sanitization did not retain an explicit text selection.** The
    picker now uses `TextFieldValue` and maps the cursor through ASCII HEX
    filtering, preserving insertion position while invalid characters are
    discarded. JVM mapping tests and a Compose interaction regression cover
    insertion in the middle of a partial value.
30. **Command Palette empty state ignored Developer Tool matches.** Searching
    a custom tool could display “No matching commands” alongside that tool.
    The empty-state condition now requires built-in, plugin, and Developer Tool
    results all to be empty; a Compose search test covers the contradictory UI.
31. **App update feedback leaked across channel changes.** A stale Preview
    error and “Find a newer Preview” prompt could remain visible after choosing
    another channel. Channel selection now clears channel-specific errors and
    stale-preview state before the next check.
32. **Workspace session rows hid whether a shell had exited.** Terminal tabs
    already tracked exited sessions, but the workspace list showed only the
    session name and current marker. It now shows a Finished label and exposes
    “Shell exited” or “Shell running” as state for assistive technology.
33. **Developer Tool argument entry required a second tap before typing.** The
    first tap revealed the argument field without focusing it. The field now
    receives focus, opens the keyboard, and scrolls into view when selected;
    a Compose test checks immediate focus and text entry.
34. **Developer Tool validation feedback outlived its input state.** Once an
    invalid argument produced an error, changing the field or cancelling entry
    did not clear it. Both actions now clear stale feedback; Compose interaction
    tests cover correction and cancellation.
35. **Fixed-choice tool entry offered an invalid freeform field and opened the
    software keyboard.** The JDK selector accepts only predefined versions.
    Fixed-choice entries now show only the options, avoiding rejected input and
    the IME; a Compose regression selects an option through confirmation.
36. **Imported choice arguments could have no options.** The bridge then
    treated them as freeform input, contradicting the CHOICE contract. Import
    now rejects such a definition; a JVM regression reproduces the rejection.
37. **An expanded argument card could dispatch from its background.** The
    card stayed clickable after revealing its field, so tapping empty card space
    could run an argument command without using the visible Continue button.
    The card action is now removed while its argument picker is open; an
    instrumented regression verifies that only Continue dispatches it.
38. **Android Back stopped navigating out of workspace editing.** The sheet
    disables its own Back dismissal while a draft is open, but its inline-editor
    BackHandler had been removed. The handler is restored so the first Back can
    hide the IME and the next cancels editing without dismissing Workspaces; an
    instrumented regression checks both steps.
39. **A finished active session could not be moved between workspaces.** The
    action stayed visible, but its callback required a running shell even though
    it changes only tab metadata. Assignment now checks current tab identity
    without requiring a live process; JVM and Compose regressions cover ended,
    stale, and visible-action paths.

## Verification split

| Layer | Result |
|---|---|
| Python source contracts | **673 tests, OK** |
| Kotlin compile (`:app:compileDebugKotlin`) | **BUILD SUCCESSFUL** |
| JVM unit tests (`:app:testDebugUnitTest`) | **493 tests, 0 failures, 0 errors, 1 skipped** |
| Android Lint (`:app:lintDebug`) | **BUILD SUCCESSFUL — 0 errors, 54 warnings** (native configure/build excluded) |
| Compose instrumented tests | Updated and compiled; require an emulator or device to execute |
| Screenshot / TalkBack / large-font / rotation | **Blocked** — no device attached; APK is ARM64-only and the hosted x86 emulator cannot load its native libraries |

## Follow-up verification — 2026-12-01

- **Distinct UX fixes:** 29 in this follow-up; tracked total is 38/150. Tests,
  cleanup, and validation gaps do not increment the count.
- **Developer Tool argument entry:** selecting an argument-taking tool now
  focuses the field, requests the keyboard, and brings it into view. The
  Compose focus-and-entry test compiles; its runtime execution still needs an
  Android device.
- **Developer Tool validation:** editing an argument or cancelling entry now
  removes stale validation text; Compose interaction tests cover both paths and
  await device execution.
- **Fixed-choice Developer Tools:** enumerated arguments now render only their
  options; the Compose regression checks selection through confirmation. Device
  execution remains pending.
- **Imported choice definitions:** CHOICE manifests without a non-empty option
  list are now rejected before display; a JVM regression covers this failure.
- **Developer Tool dispatch:** an expanded argument card no longer remains a
  second, less-visible dispatch target; only its explicit Continue button can
  deliver the configured command. The Compose regression compiles but has not
  been executed on Android.
- **Workspace editor Back:** restored the prior editor-level Back behavior and
  extended the IME lifecycle test to assert the second Back cancels the draft
  while leaving the sheet open. The regression compiles; device execution is
  still pending.
- **Finished-session workspace assignment:** tab membership is now guarded by
  current tab identity rather than shell liveness. A JVM policy regression and
  a Compose test for the visible move action were added; the instrumented test
  compiles but has not run on a device.
- **Python contracts:** 674 tests, all passed on this workspace state.
- **App JVM tests:** 498 tests, 0 failures, 0 errors, 1 skipped.
- **Android test compilation:** `:app:compileDebugAndroidTestKotlin` passed;
  tests were not executed because `adb devices -l` found no device/emulator.
- **Diff validation:** `git diff --check` passed.
- **Kotlin compile:** `:app:compileDebugKotlin` passed.
- **Instrumented test compile:** `:app:compileDebugAndroidTestKotlin` passed;
  tests were not run because `adb devices -l` listed no device or emulator.
- **Lint:** `:app:lintDebug` passed with 0 errors and 54 warnings. Native
  configure/build tasks were excluded because NDK `ndk-build` on this Termux
  `aarch64` host reports `Unknown host CPU architecture: aarch64`.
- **APK assembly:** not completed. `:app:assembleDebug` reaches the same NDK
  host-architecture blocker; no APK for this follow-up is claimed.
- **Unresolved hardware checks:** Pixel validation, TalkBack focus traversal,
  minimum-width layout, 200% system font, landscape, and actual touch/focus
  restoration remain pending device execution.
- **Unicode counter follow-up:** `:app:testDebugUnitTest` passed (492 tests,
  0 failures, 0 errors, 1 skipped); `:app:compileDebugAndroidTestKotlin`
  passed with a Compose test asserting that one emoji leaves 31 characters.
  The instrumented test was compiled but not executed because no device is
  attached. `:app:lintDebug` passed with 0 errors and 54 warnings; native NDK
  configure/build tasks were excluded for the Termux `aarch64` host.
- **Session rename Unicode follow-up:** added a Compose test for the 32-point
  limit and Save callback. `:app:compileDebugAndroidTestKotlin` passed with it;
  it was not run because no Android device is attached. Updated the Python
  source contract to assert the code-point rule; all 673 Python tests pass.
- **Home finished-session follow-up:** the policy test covers both live and
  exited-session action labels; `:app:testDebugUnitTest` passed with 493 tests,
  and instrumented test compilation passed. Physical screen-reader traversal
  remains unverified.
- **Workspace duplicate-name feedback:** targeted catalog JVM test passed;
  `:app:compileDebugAndroidTestKotlin` passed with the duplicate-name
  interaction test. Instrumented execution remains blocked by the unavailable
  Android device.
- **Reduced-motion settings:** JVM policy test verifies that each zero Android
  animation scale disables Klyro motion. Activity observer response to live
  setting changes remains pending device validation.
- **Saved-color accessibility:** JVM verifies distinct accessible names for
  duplicate labels; Compose semantics test checks the actual picker actions.
  The test is compiled but not yet executed on Android.
- **Unread session badge:** instrumented test checks the visible label while
  unread and its removal after read; it still needs device execution.
- **Terminal shortcut haptics:** instrumented test verifies `KEYBOARD_TAP` and
  one dispatch; device vibration strength/feel remains unverified.
- **Plugin expansion:** regression test compiles through the real review/install
  and remove/reinstall UI path; it is not executable here without an Android
  test device.
- **Home status-card motion:** Compose test checks immediate size after expand
  when motion is disabled and an intermediate frame when motion is enabled;
  instrumented execution is pending.
- **Status-bar surface:** Compose pixel test covers the production inset
  backdrop; the Pixel 9 status/navigation inset and icon contrast checks for
  issue #13 remain pending.
- **Session rename:** Compose test covers trailing-whitespace no-op followed
  by IME Done; device IME behavior and Back/outside dismissal remain pending.
- **HEX editor:** JVM cursor mapping tests and the mid-string Compose test are
  present; instrumented execution and real keyboard behavior remain pending.
- **Command Palette search:** the Compose regression checks a matching developer
  tool and absence of the contradictory empty state; instrumented execution is
  pending.
- **Update channel switch:** source-contract test covers stale-error and expired
  Preview state reset; real network/channel behavior remains unverified.
- **Workspace session state:** Compose regression covers visible and semantic
  states for live and exited shells; instrumented execution is pending.

## Open findings / next priorities

1. Validate the Home utility bar, keyboard page switch, and workspace recovery
   on a physical ARM64 device, including TalkBack, 200% system font, and landscape.
2. Audit first-run onboarding and runtime-failure branches with real device
   captures.
3. Confirm developer-tool favorite focus traversal with TalkBack. Compose test
   covers touch dispatch only, not Android accessibility focus navigation.
4. Re-check workspace session menus on a physical device at 200% font and after
   closing the last session. Instrumented Compose coverage does not prove
   physical layout or TalkBack behavior.
5. Terminal tab-strip width under the smallest supported device remains a
   device-validation item; current Compose coverage confirms 200% label and
   selected semantics, not the narrowest hardware layout.
6. Validate the Home status-bar surface and icon contrast for issue #13 on
   Pixel portrait and landscape; no device is connected in this environment.
