# Klyro Shell — branch and release policy

## Versioning: semantic milestone vs. APK revision

- **Patch** (`0.4.11` → `0.4.12-dev`): fixes, security and reliability work without redefining the product's feature scope.
- **Minor** (`0.4.x` → `0.5.0`): a coherent, meaningful new compatible capability or feature milestone, with tests and Android acceptance evidence. A count of commits or corrections alone never triggers a minor change.
- **Major** (`0.x` → `1.0.0`): product readiness and a stable public contract, with explicit acceptance and compatibility checks. During 0.x development, even minor increments can carry incompatible changes; they must be documented.

### What the 0.4.x line currently represents

The evolving 0.4.x development branches cover the standalone private Bash/PRoot/PTY environment; multiple terminal sessions and workspaces; Command Palette, plugins and search; Android-native terminal controls, accessibility and visual personalization; and reliability/security testing (clipboard, lifecycle, session cleanup, installer and keyboard). **This is a retrospective feature grouping, not an official 0.4.0 release changelog.** Device validation is still required before claiming a release ready.

### Automatically version every CI-distributed APK

- The 0.4 maintenance baseline was `0.4.24-dev`. The current milestone is `0.5.0-beta.1`, for isolated workspace sessions, Android file opening, prompt suggestions and the cumulative interaction changes. Milestone labels change with **scope**, never with each build. The Android base stays `versionCode=31` to preserve the established update ordering.
- The existing `android-build.yml` workflow automatically builds each APK with `versionName=0.5.0-beta.1+build.<GITHUB_RUN_NUMBER>.<GITHUB_RUN_ATTEMPT>` and `versionCode=31 + 100 * GITHUB_RUN_NUMBER + GITHUB_RUN_ATTEMPT`. This applies to the debug, release and instrumented APK built in that run; both signed variants retain those manifest values. Canonical Preview uses the signed non-debuggable release variant; the internal debug APK stays separate.
- The CI rejects missing/invalid counters; supported `GITHUB_RUN_ATTEMPT` is 1..99, `GITHUB_RUN_NUMBER` is 1..20,000,000, keeping Android's code ceiling intact. Build verification compares the **packaged** debug APK metadata with the Gradle-calculated values.
- The run counter is scoped to this single workflow, **not** other repositories or workflow names. Avoid renaming or duplicating the APK-producing workflow without migrating the counter. A rerun of an *older* workflow execution remains an older build relative to more recently triggered executions, even if it finishes later; this prevents old code from upgrading over newer builds.
- Standalone local Gradle builds intentionally stay at reproducible `0.5.0-beta.1`, `versionCode=31`. **For installation/upgrades on Pixel, use the signed GitHub CI APK**, not the locally built debug APK, which can have a lower versionCode and a different signing key.
- A successful build does not prove an Android runtime/UI check. No version number or green CI automatically authorizes merging into `main`, tagging a release, or declaring the app production-ready.

## Protected reference
- `main` is the reference branch. Do not merge, publish, or rewrite it without explicit user approval.
- `integration/cycle-01` is the shared integration baseline for the first 25-action P0 cycle.
- `p0/stability` owns PTY lifetime, foreground service, process exit, idle policy and recovery.
- `p0/keyboard` owns shortcuts, clipboard, selection, navigation and accessibility.
- `p0/branding` owns launcher aliases, adaptive icons and original visual assets.
- `p1/developer-tools` owns toolchain diagnostics, Git and project workflows.
- `p1/plugins` owns plugin manifests, permissions and lifecycle.

## Definition of a validated cycle
A cycle requires at least 25 distinct substantive implemented actions, not 25 assertions, cosmetic edits or commits. Track each action with affected code, a reproducible before/after test, and evidence. A green CI proves only CI checks; Android launcher, PTY lifecycle and UI behavior require instrumented or physical-device evidence. All required actions must be integrated and tested together before declaring the cycle validated.

## Integration protocol
1. Develop in the corresponding specialist branch, preserving commits.
2. Review diff and test each specialist branch.
3. Merge into the integration branch after conflict review, rerun all tests.
4. Produce and inspect APK and signatures.
5. Verify on Android, including update-in-place and rollback compatibility.
6. Report unverified device behavior as unverified; never claim it passed.
7. Do not update `main` without user approval.

## Existing work
The prior `feat/p0-cycle1-25-actions-20261108` branch contains early P0 work. Its CI run 42507371954 passed at commit f9a0a949e57142988547b4aef5b0e550c127338a. This is **not** a completed 25-action cycle and is **not** evidence of Android-device validation.

## Non-negotiable product contracts — user-approved 2026-12-03

- **Workspace sheet:** every custom workspace exposes direct, accessible Edit and Delete actions. Editing uses the existing validated name editor; deletion requires explicit confirmation, protects General, reassigns sessions without deleting shell data or files, and reports persistence failure. Keep the existing session rename/close actions too. Do not remove, hide behind an overflow menu, or replace these features during a redesign without explicit user approval.
- **Cumulative APK delivery:** the user-facing Preview must be built from the current cumulative integration branch after all accepted changes have been integrated. A specialist-branch APK, higher version number, or successful isolated CI is not evidence that all accepted changes are present. Before reporting delivery, verify the release manifest commit, branch and APK digest against the validated cumulative build, and check ancestry against the previously published cumulative commit. Do not overwrite the canonical channel with diverged or older work. Stable is the separately validated main channel; promote accepted changes explicitly rather than confusing branch previews with cumulative releases.
- Treat the workspace actions and cumulative delivery rules as mandatory regression gates. Record missing or unverified changes as blockers, not as shipped features.

- **Session Edit/Done in the Workspace sheet (protected):** the Sessions heading exposes Edit whenever sessions exist (including General); Edit changes to Done, reveals direct per-session rename/close controls, prevents accidental session switching, and uses the staggered jiggle when motion is enabled. No infinite animation with no sessions or while a confirmation/editor is open. Session closure retains shared confirmation and stale-target protection. Never replace this interaction with an overflow-only menu.
- **Protected storage CLI contract:** `klyro-setup-storage` with no arguments, `--shared`, and the generated `termux-setup-storage` alias request explicit Android shared-storage permission; `--folder` alone opens the scoped folder picker. Never silently grant access, overwrite user storage links, or replace this default with SAF. On Android 11+ use the app-specific all-files access screen; new sessions expose `~/storage/downloads` only after a grant. Preserve this contract on upgrades of Klyro-owned helpers.
