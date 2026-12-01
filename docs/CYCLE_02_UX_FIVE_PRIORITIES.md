# UX cycle 02 — five priority corrections

Branch: `feat/ux-five-priorities-cycle-02`. Baseline: `integration/cycle-01`.
**Exclusion:** the user explicitly retained the contextual ALL/PASTE shortcut; its action and visuals remain unchanged.

## Changes grouped by UX principle

| ID | Area | Implemented behavior | Verification |
|---|---|---|---|
| UX02-01 | Shared actions | Screen readers receive a descriptive action label plus subtitle | `test_klyro_ux_five_priorities.py` |
| UX02-02 | Shared actions | Destructive actions announce their destructive state | Source contract |
| UX02-03 | Shared menus | Every menu item receives a 48 dp minimum touch target | Source contract |
| UX02-04 | Shared menus | Menu actions expose a consistent accessible name | Source contract |
| UX02-05 | Rename session | Empty invalid name has in-place explanatory feedback | Source contract |
| UX02-06 | Rename session | Name-length constraint is explained before Save | Source contract |
| UX02-07 | New terminal | The only verified shell, Bash, launches directly from the session sheet; the eight-session limit remains disabled and explained | Compose interaction regression |
| UX02-08 | Palette | Search text can be cleared without dismissing the palette | Source contract |
| UX02-09 | Palette | Empty search results offer Show all commands | Source contract |
| UX02-10 | Palette | Rejected plugin command insertion gives a visible reason | Source contract |
| UX02-11 | Palette | Inline error and requirements messages use a polite accessibility live region | Source contract |
| UX02-12 | Palette | Both built-in and plugin command rows meet 48 dp minimum target | Source contract |
| UX02-13 | Workspaces | An empty catalog renders recovery guidance instead of calling `entries.first()` | Source contract |
| UX02-14 | Workspaces | Remaining workspace-name characters are shown while editing | Source contract |
| UX02-15 | Workspaces | Save is disabled for blank project names | Source contract |
| UX02-16 | Workspaces | Saving an unchanged name is disabled in rename mode | Source contract |
| UX02-17 | Workspaces | Session navigation rows meet minimum touch height | Source contract |
| UX02-18 | Workspaces | Move-session action meets minimum touch height | Source contract |
| UX02-19 | Settings | Unknown deep-linked section falls back to Settings home | Source contract |
| UX02-20 | Settings | Android Back from a subpage returns to Settings home first | Source contract |
| UX02-21 | Settings | Nested color/licence dialogs retain their own Back dismissal | Source contract |
| UX02-22 | Launcher UX | Icon choices expose radio-button semantics to assistive tech | Source contract |
| UX02-23 | Launcher UX | Icon selection skips switching only if PackageManager confirms alias state | Source contract |
| UX02-24 | Launcher UX | Failed icon changes announce errors to accessibility services | Source contract |
| UX02-25 | Settings | Unavailable system-permission page announces a recoverable error | Source contract |
| UX02-26 | Settings | Done action meets the global minimum touch height | Source contract |
| UX02-27 | Plugins | Back dismisses a pending import/remove confirmation before leaving the page | Source contract |
| UX02-28 | Plugins | A failed plugin state change is not treated as success | Source contract |
| UX02-29 | Plugins | Enable/disable switch names correspond to actual active states | Source contract |
| UX02-30 | Plugins | Errors are announced by accessibility services | Source contract |
| UX02-31 | Plugins | Failed manifest installation retains its review dialog for retry | Source contract |
| UX02-32 | Plugins | Failed uninstall retains its confirmation dialog for retry | Source contract |
| UX02-33 | Plugins | Import/uninstall dialog shows errors in place rather than behind modal | Source contract |
| UX02-34 | Plugins | Bundled-install navigation changes only after a successful installation | Source contract |
| UX02-35 | Workspaces | Name clipping, validation and the remaining-character counter treat supplementary Unicode consistently | JVM regression + Compose interaction test (compiled; device execution pending) |
| UX02-36 | Sessions | Rename input accepts the same 32-code-point limit as the session metadata model | Compose interaction test (compiled; device execution pending) |
| UX02-37 | Terminal paste review | Preview and source lengths are reported by Unicode code point while the byte count stays explicit | JVM regression |
| UX02-38 | Home recent session | Accessibility action distinguishes opening retained output from resuming an active process | JVM regression |
| UX02-39 | Terminal shortcuts | Tap and long press provide distinct haptic feedback without changing key dispatch | Compose interaction test (compiled; device execution pending) |
| UX02-40 | Developer Tools | Argument-required command rows announce that the first activation opens argument entry, then announce the next available review action | Compose semantics test (compiled; device execution pending) |
| UX02-41 | Developer Tools | Rejected dispatch retains the typed argument for an explicit retry | Compose failure-path interaction test (compiled; device execution pending) |
| UX02-42 | Workspaces | Duplicate names show an inline conflict and disable Save before submission, using the catalogue's case-insensitive uniqueness rule | JVM catalog regression + Compose interaction test (compiled; device execution pending) |
| UX02-43 | Motion / Accessibility | Home and UI motion now stop when any window, transition, or animator scale is zero; observer watches all three settings | JVM motion-policy regression (setting observer requires device validation) |
| UX02-44 | Color picker / Accessibility | Use, edit, and remove actions include the saved HEX value so same-named colors remain distinguishable to screen readers | JVM naming rule + Compose semantics test (compiled; device execution pending) |
| UX02-45 | Terminal sessions | Inactive tabs use a readable “NEW” badge for unread output instead of a color-only dot; badge clears when read | Compose interaction regression (compiled; device execution pending) |
| UX02-46 | Terminal shortcuts | Tap haptics use Android's keyboard-tap feedback instead of the text-selection-handle effect; long-press feedback remains distinct | Compose test verifies platform feedback constant and single key dispatch (compiled; device execution pending) |
| UX02-47 | Plugins | Removing a plugin clears its expanded-command state, so reinstalling the same pack starts collapsed | End-to-end Compose flow covers review, install, expand, remove and reinstall (compiled; device execution pending) |
| UX02-48 | Home / Accessibility | Runtime-status card content-size motion snaps when system motion is disabled | Compose clock test checks immediate target size through the production motion modifier (compiled; device execution pending) |
| UX02-49 | System bars / Home | Home illustration no longer paints over the status-bar surface; system icon style no longer resynchronizes on every animated color frame | Compose pixel test checks the status inset backdrop color (compiled; device execution pending) |
| UX02-50 | Session rename | A whitespace-only edit is treated as unchanged consistently; IME Done dismisses instead of silently doing nothing, and Back/outside dismissal stays available | Compose interaction regression covers a trailing-space edit followed by IME Done (compiled; device execution pending) |
| UX02-51 | Appearance / HEX color input | Sanitizing HEX keystrokes now preserves the caret, so consecutive edits in the middle stay at the insertion point | Compose interaction regression inserts two characters mid-value; JVM tests cover cursor mapping (instrumented execution pending) |
| UX02-52 | Command Palette / Developer Tools | The empty-command message no longer contradicts a matching Developer Tool result | Compose UI test searches a unique tool and asserts its result appears without the empty state (instrumented execution pending) |
| UX02-53 | Settings / App updates | Changing update channels clears stale errors and the old Preview-expired prompt instead of showing feedback for the previous channel | Update UI state contract covers both resets; physical network/channel flow pending |
| UX02-54 | Workspaces / Sessions | The session list now distinguishes exited shells from live shells visually and in accessibility state | Compose test verifies the finished label and both state descriptions (instrumented execution pending) |
| UX02-55 | Developer Tools | Selecting an argument-taking tool focuses its input, opens the keyboard, and brings it into view so typing can begin immediately | Compose focus-and-entry interaction test (instrumented execution pending) |
| UX02-56 | Developer Tools | Correcting or cancelling invalid argument entry clears stale validation feedback | Compose correction and cancel interaction tests (instrumented execution pending) |
| UX02-57 | Developer Tools | Fixed-choice arguments expose only valid option chips; selecting an option continues into explicit confirmation without a freeform field | Compose selection-to-confirmation test (instrumented execution pending) |
| UX02-58 | Developer Tools / Import | CHOICE entries without options are rejected during manifest import instead of becoming arbitrary freeform arguments | JVM manifest regression |
| UX02-59 | Developer Tools / Argument entry | Once an argument picker is open, tapping unused card space cannot dispatch the command; the explicit Continue button remains the dispatch path | Compose interaction regression (compiled; device execution pending) |
| UX02-60 | Workspaces / Back navigation | First Back dismisses the IME; the next Back cancels the unsaved inline workspace draft without dismissing the protected sheet | Compose + Android Back interaction regression (compiled; device execution pending) |
| UX02-61 | Workspaces / Finished sessions | Moving a retained finished tab changes workspace metadata when its tab ID is still current; it no longer requires a live shell, while stale IDs remain rejected | JVM identity-policy tests + Compose move-action test (compiled; device execution pending) |

**Scope warning:** this is a source-level change ledger, not evidence that all 61 rows are proven on hardware. Some items are complementary subbehaviors of the same interaction. Do not use the count alone as a release verdict.

## Release gates
1. Run all Python, app JVM, terminal-emulator JVM and lint checks on the final cycle commit.
2. Build debug and release APK, verify metadata, signing and native 16 KiB alignment.
3. Execute physical Android scenarios: TalkBack for icons/errors/labels; 200% font; smallest portrait and landscape; Android Back and modal dismissal; empty workspace catalog; invalid workspace/session name; command search reset; plugin install/remove failure and retry.
4. Record screenshots or device logs for device findings and fix any regression.
5. Preserve `main` and avoid changing the contextual ALL/PASTE design.
