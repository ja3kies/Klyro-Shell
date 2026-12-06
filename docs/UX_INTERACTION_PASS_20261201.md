# Klyro interaction-usability pass

**Scope:** product-design review of Klyro Home, terminal, workspaces, sessions, command palette/Developer Tools, pinned commands, settings/plugins, and shared sheets. **This is not a claim of visual screenshot inspection or on-device validation.**

## Distinct UX fixes tracked toward 150

The active continuation began at 9/150. Seven distinct findings have since been
fixed: the one-choice shell picker inserted a needless step; Workspace close
confirmation described a finished tab as though it would stop a live process
while omitting that retained output would be discarded; Home exposed two
clickable paths to the same active tab; a run-now pin could submit unseen text
already present at the Bash prompt without a final review; and a pending run
review was not bound to the session that opened it; workspace deletion hid
write failures while the store changed its in-memory catalog before commit;
the deletion confirmation closed even when persistence failed; and the final
APK revalidation synchronously hashed and inspected the package on the UI
thread. Run-now
pins now show the exact command, warn about Readline input and close the review
if the target session changes. Workspace mutations publish candidate state
only after persistence succeeds, and failed deletion remains retryable. Current
APK verification now runs on IO before the main-thread Package Installer
handoff. Six cross-surface blind spots were closed: the Command Palette no longer
uses the same “Pinned” label as executable terminal slots; developer-tools
read failures have a working retry and a distinct empty state; Home's workspace
sheet now exposes and assigns the active session; the read-failure/empty state
no longer presents duplicate Retry actions; session-close consequences now
come from one shared dialog across Terminal, Session, and Workspace; and leaving
Settings is blocked during final APK verification to avoid silent cancellation.
A failed update check now retains the verified APK when the candidate is unchanged; changed or withdrawn candidates invalidate it. The Install action is disabled during recheck. A recheck could also race with installation verification and delete its APK. One shared busy guard now prevents channel changes, checks, and install taps from overlapping. The Plugins screen also had misleading chevrons on Retry/Clear filters, ambiguous counts such as “1 commands,” and a removal confirmation that called an item unavailable while its catalog was still loading and blocked Cancel. These now use action affordances, singular-aware counts, and a cancellable loading state. Runtime warning text now discloses that only the first warning is shown. Developer-tool recovery actions no longer imply navigation. The Workspaces “Sessions” subsection now exposes heading semantics for screen-reader heading navigation. Current code-level count: **31/150**.
Test-contract maintenance and CI repair are not counted as UX fixes.

## Evidence available

- Source-level audit of Compose controls, `DropdownMenu`, sheets/dialogs, `combinedClickable`, keyboard gestures, `BackHandler`, `ModalDismissal`, `KlyroUiComponents`, and `KlyroUiMetrics`.
- Existing screenshots `docs/validation/ui-refinement-20261116/home-before.png` and `plugins-explore-before.png` (864×1939 PNG; sRGB; no image-content inspection is possible in this model).
- Klyro robot smoke report generated at `/data/data/com.termux/files/usr/tmp/opencode/klyro-ux` (`klyro_ui_robot.py --mode smoke`); result: **0 assertions, 0 warnings beyond unavailable evidence, 0 screenshots**, no Gfxinfo, no installed-APK/source match, and an explicit `NON VÉRIFIÉE` notice. This is not runtime usability evidence.
- No emulator/attached Android device and no TalkBack session was available. No fabricated interaction traces or before/after measurements are reported.

## Before → after: frequent interaction costs

| Journey / action | Before observed cost | After | Status |
|---|---:|---:|---|
| Create a new terminal from session options | open session sheet → New terminal → review one-item `KlyroChooseShellSheet` containing only Bash → choose Bash | open session sheet → New terminal | **Implemented**; extra sheet and its unreachable state path are removed. `canCreateSession`, session cap, and `launchingBash` remain enforced. Compose tests cover dispatch and the session-cap disabled state; execution still requires Android. |
| Safe first command | locate Command Palette → Welcome guide → find `pwd` → insert → find Enter | `Try pwd` inserts literal `pwd`; user still presses Enter | Existing `KlyroFirstCommandPolicy`; not auto-run. |
| Rename session | open manage → rename → edit → Save/Cancel | unchanged | Existing `KlyroRenameSessionDialog`, `rememberSaveable`, Unicode-safe validation, IME action. |
| Return Home / resume | Home/Back → separate Return to terminal button and clickable Current session card | One “Return to terminal” card containing session name, directory and retained-output state | Compose regression checks label, button semantics, displayed context and callback; execution still requires Android. |
| Close session | manage → Close session → confirm | Workspace close now distinguishes a running shell from a finished tab and states that retained output will be discarded. | Compose regression test added; execution still requires Android. |
| Pinned run-now | `runImmediately` could submit multiline/tabbed content | only single-line padded-free safe commands | Existing safety hardening. |
| Workspace save/cancel | inline editor with blocked external dismissal | unchanged | Existing; pinned drafts now equivalently protected. |

No aesthetic redesign is claimed; Klyro’s validated visual identity and design tokens are preserved.

## Unresolved interaction friction (not claimed solved)

1. Home now has one contextual resume action; physical reachability and TalkBack reading order remain unverified.
2. The chooser composable had no remaining caller after the direct-flow change; it and its stale state/focus bookkeeping were removed. The callback now names the actual action (`onNewTerminal`).
3. Terminal, Session, and Workspace now share one session-close confirmation while retaining caller-owned target checks. Device behavior remains unverified.
4. `onClose`, `closeBash`, `closeSession`, and other unused callbacks remain.
5. `KlyroPinnedCommands` uses immediate per-step reorder saving; no atomic undo/cancel redesign was implemented.
6. `KlyroTerminalSessionTab` deliberately suppresses ripple through the app's quiet-touch theme; its scale modifier reflects press and its border reflects keyboard focus. This is not a missing pressed state. Physical perception and disabled-state semantics are not validated here.
7. `KlyroPinnedCommandPolicy` cannot verify that Bash readline is empty before `runImmediately`.
8. Native keyboard/IME, `pasteWithResult`, `inputRejectedWhilePaused`, and lifecycle findings from source audit need on-device validation; no terminal-emulator changes were made in this pass.
9. No runtime screenshots, Gfxinfo, TalkBack traces, task-completion timing, or heuristic scoring can be claimed.
10. `KlyroUiComponents` and `KlyroSheet` have broad APIs; not every screen was migrated to a new shared control.

## Verification for the continued fixes

- Python regression suite: **680 tests passed**.
- CI [run 46787950042](https://github.com/ja3kies/Klyro-Shell/actions/runs/46787950042): **success**; 559 JVM tests passed (504 app + 55 emulator), 0 failures/errors, Android lint completed with 56 warnings, ARM64 APK build, metadata, 16 KiB alignment and signatures passed. App APK [artifact](https://github.com/ja3kies/Klyro-Shell/actions/runs/46787950042/artifacts/15559419647) is `0.4.24-dev.1854.1`, versionCode `185432`; instrumented-test APK [artifact](https://github.com/ja3kies/Klyro-Shell/actions/runs/46787950042/artifacts/15560269675) was compiled, not run.
- Full local Python regression suite: **680 tests passed**.
- Downloaded APK SHA-256 matches `klyro-update.json`; local `apksigner verify` reports valid v2/v3 signature, certificate `CN=Klyro Shell, O=Klyro`.
- Compose interaction tests were compiled, not executed; no Android device is
  attached. Physical visual, TalkBack, and touch validation remains pending.

## Run-now pin review

- **Finding:** `TerminalEmulator.submitPasteWithResult()` atomically appends
  the pinned payload and carriage return. Neither it nor the UI can inspect
  Bash Readline's current input buffer. Existing guidance said to use an empty
  prompt, but the tile still executed on its first tap.
- **Change:** The tile now opens a confirmation containing the exact command
  and the prompt-combination warning. Cancel sends nothing; confirmation
  dispatches once. The confirmation belongs to the opening session and is
  removed if that session changes. Insert-only pins keep their one-tap
  insertion behavior.
- **Evidence:** Added Compose tests for cancel/no-dispatch and confirm/one
  dispatch, plus stale-review dismissal on session change.
  `:app:compileDebugKotlin` and
  `:app:compileDebugAndroidTestKotlin` passed; the targeted JVM policy suite
  passed (15 tests), all Python contracts passed (674 tests), and
  `git diff --check` passed. No device is attached, so Compose interactions
  were compiled but not run.
- **Limit:** This reduces accidental execution but cannot prove the Bash input
  line is empty. The dispatch path still rechecks terminal/session readiness;
  a physical interaction test is pending.

## Workspace deletion failure

- **Finding:** `KlyroWorkspaceSheet` discarded the delete dialog regardless of
  the callback result. `KlyroWorkspaceStore` mutated its shared catalog before
  `SharedPreferences.Editor.commit()` succeeded; failed commits therefore
  left the visible in-memory list inconsistent with persisted workspace data.
- **Change:** Workspace store mutations now edit a candidate catalog and
  publish it only after persistence succeeds. Delete callbacks return success;
  the sheet keeps the confirmation open with a retry message on failure.
- **Evidence:** Added a JVM regression using a failing `SharedPreferences`
  commit and Compose coverage for failed delete followed by successful retry.
  The JVM transaction test passed (1 test); Python contracts passed (674
  tests); main and Android test sources compiled; `git diff --check` passed.
  Compose tests compiled but were not executed because no Android device is
  attached.
- **Limit:** Compose interaction was not physically executed; storage failure
  and process interruption still need device validation.

## App update install responsiveness

- **Finding:** the Download action had already hashed the APK and inspected its
  package on `Dispatchers.IO`; tapping Install repeated file hashing and
  `getPackageArchiveInfo` synchronously from the Compose click callback.
- **Change:** final APK/signature/version validation and install-permission
  lookup now run on IO. Only the user-approved Settings or Package Installer
  activity handoff runs on the main thread. The button exposes a disabled
  “Verifying update…” state and remains protected against a second tap.
- **Evidence:** update contract regression checks the IO validation path and
  confirms the click path no longer calls the old synchronous installer. The
  focused contract suite passed (17 tests), as did the full local Python suite
  (679 tests) and Android/Kotlin Gradle tasks, including the dismissal guard.
- **Limit:** no real update APK installation was exercised on an Android
  device; permission prompts and Package Installer behavior remain unverified.

## Cross-surface navigation and recovery

- **Command Palette terminology:** its saved list is now “Quick access,” while
  terminal executable slots retain “Pinned.” Accessible labels and recent-clear
  wording now identify the correct collection.
- **Developer-tools recovery:** catalog read failure offers a retry that bumps
  discovery; an empty filtered failure state has exactly one retry action.
- **Home workspace assignment:** the Home route now passes the actual active
  session and delegates workspace assignment to the same state owner as the
  Terminal route.
- **Session-close consistency:** all three entry points use one shared dialog
  for running and finished sessions. Caller-owned target checks are preserved.
- **Update verification lifecycle:** system Back, Close, and sheet dismissal
  are disabled while final APK validation runs, so leaving Settings cannot
  silently cancel the operation.
- **Evidence:** Compose regression for the duplicate retry compiles, and Python
  contracts pass (678). Full JVM suite and Android main
  and instrumented-source compilation pass (495 JVM tests, 0 failures, 1
  skipped). Instrumented tests were not run on a device.

## Concrete next design work

- Validate the Home summary/CTA hierarchy and touch perception on a physical Android device.
- Add atomic reorder with undo.
- Add press/hover state and explicit semantics to session tabs.
- Verify shell readline state before run-now pins.
- Run device screenshots, TalkBack, large-font, narrow-screen, one-handed reachability, keyboard/system-Back, and interaction-cost studies.

## Preserve verified update downloads during recheck

- **Finding:** entering App Updates or tapping Check deleted the already verified APK before the network lookup completed. An offline or failed request therefore forced a full download again.
- **Change:** retain the current result while checking; on a successful lookup, keep the APK only when channel, version, URL, digest, and archive format still match. Remove it when the candidate changes or is withdrawn. Disable Install during recheck.
- **Evidence:** JVM policy test covers same candidate, changed candidate, no published update, and missing prior candidate. Python contracts and Gradle unit/source compilation pass.
- **Limit:** end-to-end update download and installation require Android and network testing; not run on a device.

## Serialize update operations

- **Finding:** the Preview/Stable selector and manual Check remained enabled during final installer verification. Changing channel deleted the APK while the IO worker validated it; Check could also run concurrently and invalidate the same file.
- **Change:** one `KlyroUpdatePolicy.operationsIdle` invariant gates channel selection, recheck, and update actions.
- **Evidence:** JVM policy covers each busy state; Python contract ensures all four UI entry points use the guard. Python passes; Gradle and CI verification for this guard remain pending.
- **Limit:** no on-device rapid-tap or Package Installer race test is available here.

## Plugin catalog feedback

- **Findings:** Retry and Clear filters looked like navigation; singular plugin counts were grammatically wrong; a stale removal confirmation hid the catalog-loading state and prevented cancellation.
- **Change:** remove the navigation chevron from both recovery actions, format item counts with `KlyroCounts`, and keep Cancel available while the plugin catalog loads.
- **Evidence:** full Python suite passes (680 tests); Android build, lint and instrumented-source compilation pass on [CI run 46787950042](https://github.com/ja3kies/Klyro-Shell/actions/runs/46787950042). The build previously failed before compilation because the signed Termux index exposed multiple PRoot versions; the parser fix is in commit `c9c617d3`.
- **Limit:** no physical device interaction was run. Compose test execution remains unverified.

## Runtime and accessibility feedback

- **Findings:** runtime status listed multiple distinct warnings while rendering only the first; Developer Tools Retry/Clear buttons inherited navigation chevrons; the Workspaces “Sessions” subsection was not a semantic heading.
- **Change:** disclose that technical details contain all warnings, remove misleading chevrons from action buttons, and expose the session subsection as a heading.
- **Evidence:** Compose test covers workspace session heading semantics. The developer-tool retry Compose test is present. CI run `46787950042` passed lint and Android compilation before the heading change; the new assertion will be compiled by the next CI run.
- **Limit:** no TalkBack or physical-device session was available. Visual rendering was not inspected.
