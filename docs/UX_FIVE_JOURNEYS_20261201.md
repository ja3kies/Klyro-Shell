# Klyro Shell: five-journey UX audit and implementation record

**Date:** 2026-12-01  
**Scope:** first launch → first command; Home → resumed work; terminal interaction; workspace/session management; error recovery.  
**Personas:** first-time terminal user; regular user; experienced developer.  
**Method:** source-level audit of `MainActivity`, `TerminalPane`, `TerminalSessionViewModel`, `KlyroSessionService`, `KlyroSessionSheets`, `KlyroTerminalSessionTab`, `KlyroWorkspaceSheet`, `KlyroWorkspaceCatalog`, `KlyroWorkspaceStore`, `KlyroPinnedCommands`, `KlyroCommandPalette`, setup/recovery policies and existing tests; implementation changes; JVM + Python regression runs. No emulator/device run was available, and no accessibility-service run was performed. Passing tests are not treated as proof of on-device UX.

## Baseline friction found

### First launch → first command
- Setup state could be verbose; retry/diagnostics were available but first safe command guidance was buried in terminal output.
- Command Palette microcopy said insert-only, while Developer Tools can explicitly run reviewed commands.
- First-time users had to discover the separate Welcome guide and then choose a harmless command themselves.

### Home → resumed work
- Primary `Return to terminal` and `Last session` duplicated the same active-tab target. `homeRecentSession` selects `activeTabId`, not a separately last-used session.
- `hasRunningSessions` actually meant “any tab”, while `hasLiveSessions`, `hasOpenSessions`, and `hasRunningPtys` were distinct.
- `klyro_had_sessions` used `hasLiveSessions()`, but process-death detection inspected `sessions.size`; a retained finished-only session could disappear silently.
- Home called `Current session` work; workspace/session wording varied (`project`, `workspace`, `terminal`, `session`, `tab`, `shell`).
- `onClose`, `closeBash`, `closeSession`, `KlyroSessionRecovery.recoveryMessage`, `CONFIGURATION_CHANGE_MESSAGE`, `UNEXPECTED_EXIT_MESSAGE`, and `canResumeWithoutNewProcess` were not usefully wired.

### Terminal interaction
- Existing terminal already uses the real PTY, bounded output batching, stable session IDs, `TerminalActionPolicy`, `ClipboardPastePolicy`, `TerminalPasteReview`, stale-tab checks, bracketed-paste checks, explicit pinned insertion, and modal focus restoration.
- `KlyroTerminalSessionTab` disables indication, says `project` instead of `workspace`, and lacks an explicit unavailable state.
- Pinned commands with `runImmediately` can append + Enter while shell readline is non-empty; UI asks for an empty prompt but cannot verify it.
- Pinned-command drafts were not `rememberSaveable`; outside-dismiss could discard unsaved work; reorder saved each move immediately.
- Clear/output retention behavior needs clearer copy; `CLEAR` is scrollback-only, not shell-history deletion.

### Workspace/session management
- Eight-session limit was hard-coded repeatedly and counted retained finished tabs.
- Session close had three confirmation implementations with inconsistent checks and wording; one path hard-coded `running=true`.
- Rename `canSave` checked raw trimmed text while `renameTab` later applied `cleanName`, permitting silent no-op. Name limits mixed UTF-16 units and Unicode code points.
- `pinnedWorkspaceId` (active-tab workspace) and `selectedWorkspaceId` (new-session/workspace sheet) were conflated in UX.
- `KlyroWorkspaceStore` used `apply`, had no `readFailed`/`writeFailed`, and could not report persistence failure.
- Workspace-only pinned cleanup ran only while `TerminalPane` was active.
- `KlyroSessionViewModel` extends `ViewModel` but is process-global; `onCleared` is not called and `closeAllSessions` is unused.
- Only workspace/active-workspace metadata and pinned commands are persisted; no PTY/session restoration exists.

### Error recovery
- `KlyroSessionRecovery` had unused variants; `PROCESS_DEATH_MESSAGE` did not explicitly say retained output/scrollback would not return.
- Unexpected-exit text differed between `KlyroSessionRecovery`, `TerminalSessionViewModel`, and terminal UI.
- Some storage paths were honest, but `KlyroWorkspaceStore` failures were not exposed.
- Android’s 8-session cap and terminal-unavailable paths need consistent recovery copy.

## Implemented in this change

### Shared first-command foundation
- Added `KlyroFirstCommandPolicy`.
- Safe first command is `pwd`, literal, never auto-submitted; copy says it only prints the current directory.
- Added an accessible `Try pwd` action in Command Palette.
- Expanded `KlyroWelcomeGuide` with first-command instructions and clarified explicit insertion/run behavior.
- Corrected Command Palette copy: built-ins insert; Developer Tools can run after explicit confirmation.
- `KlyroFirstCommandPolicyTest`.

### Honest process recovery
- `KlyroSessionRecovery` now distinguishes no automatic retry, unexpected exit, resumable live sessions, and process death.
- `PROCESS_DEATH_MESSAGE` explicitly states no command replay, no retained-output/scrollback restoration, and unchanged saved workspaces/favorites/files.
- `klyro_had_sessions` is saved from `hasOpenSessions()`, matching the process-death check.
- `TerminalSessionViewModel.renameTab` returns `Boolean`.
- No claim of PTY restoration.

### Consistent naming
- `Close terminal` → `Close session`.
- Session fallback `Terminal` → `Session` in workspace session rows.
- `project $workspaceName` → `workspace $workspaceName`.
- `Last session` → `Current session`.
- `KlyroWorkspaceCatalog.cleanName` is shared for session renaming.

### Unicode-safe rename
- Session rename uses `KlyroWorkspaceCatalog.cleanName`.
- `canSave` compares cleaned current name with cleaned proposed name.
- Blank/control/format-only names cannot be saved.
- Code-point bound uses `KlyroWorkspaceCatalog.MAX_NAME_CHARS`.
- Workspace name remaining count uses code points, not UTF-16 units.
- Drafts remain `rememberSaveable`.

### Workspace persistence honesty
- `KlyroWorkspaceStore` now uses synchronous `commit`.
- `readFailed`, `writeFailed`, `lastError`, and nullable raw-read handling are exposed.
- `create`/`rename`/`delete`/`select` no longer return success when persistence fails.
- Failed writes restore the previous records and active workspace before exposing failure; the UI keeps a retryable confirmation.
- No silent successful save when commit fails.

### App update install responsiveness
- Final APK digest, package/version/signer verification, and install-permission lookup run on `Dispatchers.IO`; only launching Android Settings or Package Installer runs on the UI thread.
- The Install control is disabled during verification and displays progress text, preventing duplicate handoffs.
- The trust checks remain in place; on-device installation and permission flow remain unverified.

### Consistent session-close consequences
- Terminal, Session, and Workspace entry points now use `KlyroCloseSessionDialog`.
- The same running/finished copy names process termination or retained-output removal, and every path retains the session-target check in its caller.
- Compose assertions were updated to the shared wording; device interaction remains unverified.

### Pinned-command draft safety
- `editorOpen`, label, command, scope, run mode are saveable.
- `rememberSaveable` is imported explicitly.
- Outside-dismiss is blocked when dirty; explicit Save/Cancel remains.
- `KlyroInlineNotice` explains unsaved changes.
- Existing stale-editor, `readFailed`, and no-overwrite protections remain.

## Validation

Run in this worktree with `ANDROID_HOME=/data/data/com.termux/files/home/android-sdk` (latest rerun includes the update installer change):

1. `:app:compileDebugKotlin` and `:app:compileDebugAndroidTestKotlin` — passed.
2. `:app:testDebugUnitTest` — **495 tests, 0 failures, 0 errors, 1 skipped**.
3. Targeted `KlyroWorkspaceStoreTransactionTest` — **1 test passed**.
4. `python3 -m unittest discover -s tools -p 'test_*.py'` — **677 tests, OK** in the current worktree; two tests belong to separate unstaged edits and are excluded from this branch commit.
5. `git diff --check` — passed.
6. Workspace and session-close Compose tests compiled; no attached Android device, so they were not executed.

## Evidence-based unresolved friction

These were identified but not claimed as fully solved:

1. **No process-death session snapshot/restore.** `KlyroSessionService` is `START_NOT_STICKY`; no tab/order/rename/workspace/output snapshot is persisted. Recovery is honest new-session creation, not resumed work. A future safe feature must not replay commands or claim PTY restoration.
2. **No retained-output export before close.** Closing discards output; `CLEAR` discards scrollback. No undo/session archive.
3. **No shell-readline-empty proof.** `KlyroJobProbe` detects foreground process, not typed input. Run-now pins now preview the exact command and require confirmation, but cannot prove Bash input is empty.
4. **Session-close wording is shared.** `KlyroSessionSheet`, `TerminalPane`, and `KlyroWorkspaceSheet` now call the same dialog; target checks remain in each owner. Live physical confirmation remains pending.
5. **Workspace pinned pruning timing.** `KlyroPinnedCommandStore.removeMissingWorkspaces` is called by `TerminalPane`, not immediately on workspace deletion from Home. Workspace store mutations now publish state only after persistence succeeds, and the delete sheet exposes failure with retry.
6. **Home resume reachability needs device validation.** The active session summary and standalone Resume action are now one contextual card; physical reachability remains unverified.
7. **Workspace filtering.** Selecting a workspace does not filter the global tab strip; pinned commands use active-tab workspace. No per-session workspace move from Home.
8. **Lifecycle global.** `TerminalSessionViewModel` is process-global rather than `ViewModelStore`-owned; `onCleared`/`closeAllSessions`/output-batch close are not reliably invoked. No change made because lifecycle ownership needs device validation.
9. **Accessibility needs device verification.** Semantics and 48dp targets are extensive, but tab indication, TalkBack order, large-font, narrow-screen, dark/light, and system-Back behavior require instrumented screenshots/accessibility checks on Android.
10. **No on-device task-completion metrics.** Success should be measured with first-launch completion, time-to-first-command, Home resume, accidental-close prevention, rename success, workspace move, paste review, process-death recovery, and recovery-after-error tasks. No fabricated metrics are reported.
11. **Earlier PRoot/lint limitation.** `gradle check` on this Android/Termux host has previously failed in NDK with `Unknown host CPU architecture: aarch64`; JVM and Python tests remain independently runnable.
