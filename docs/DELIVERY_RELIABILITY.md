# Delivery reliability and UX evidence

## Source baseline

- Base working revision: `7e60638762e06b17a6a23c583dd0eaf585f34bee` on `ux/product-polish-dec01`.
- Concurrent, pre-existing tracked edits were preserved. This change does not use `git add -A`, does not overwrite those edits, and does not rewrite history.
- Pre-existing untracked local artifacts are left untouched.

## Preview publication contract

`Android build` first runs its Python regressions, Kotlin/Java tests, Android lint, APK packaging, native-runtime checks, and 16 KiB alignment checks. Preview publication requires both a successful `debug-apk` job and `debug-apk.outputs.preview_signed == true`.

Preview distribution uses Android's real signing secrets, not debug signing:

- `KLYRO_KEYSTORE_BASE64`
- `KLYRO_KEYSTORE_PASSWORD`
- `KLYRO_KEY_ALIAS`
- `KLYRO_KEY_PASSWORD`

All four are read only inside the signing steps. The keystore is decoded to runner temporary storage, restricted to mode `0600`, never printed, and never committed. No debug-signed artifact is published under the signed `klyro-shell-debug` artifact name. Debug-key APKs remain available under distinct CI-only artifact names. If any required value is absent, publication is skipped rather than substituting another signature. The secure shortest resolution is to set the missing repository/environment secret without changing its name; secret values must not be placed in source, logs, issue text, or release notes.

The signed artifact is checked with `apksigner verify`. `klyro-update.json` is generated from the packaged APK digest and contains `packageName`, `versionCode`, `versionName`, `apkSha256`, `branch`, `commitSha`, and meaningful `releaseNotes`. Before publication, the workflow rechecks metadata against `GITHUB_REF_NAME`, `GITHUB_SHA`, and the actual APK SHA-256.

Android `versionCode` is monotonic: `base + GITHUB_RUN_NUMBER * 100 + GITHUB_RUN_ATTEMPT`. Retries receive a greater attempt number; later runs receive greater run numbers. Publication downloads prior metadata and refuses `new_code <= old_code`. Concurrency is serialized with `cancel-in-progress: false`. Cumulative publication checks that the current branch still names the built SHA, that the previous cumulative SHA is a valid ancestor (`ahead` or `identical`), and refuses non-descendant replacement. Cumulative promotion advances only with non-force `force=false`. Existing successful releases remain available when a later build fails.

App Updates reads `klyro-shell.apk` plus `klyro-update.json`, verifies package/channel/branch/version/digest constraints in `KlyroUpdateRepository`, and requires signed update installation. Canonical in-app Preview selection is `integration/senior-release-20261121`, with both branch-scoped and `preview-latest` fallbacks as implemented in `KlyroUpdateRepository`. See `docs/CUMULATIVE_PREVIEW.md`.

## P1: command discovery and efficient palette ranking

`KlyroCommandQuickAccess` preserves pinned-first, recent-second, original-catalog ordering for blank queries and quick access. For an explicit query, `KlyroCommandSearch.relevance` ranks:

1. exact command/title match;
2. command/title prefix;
3. command/title substring;
4. token matches in the command;
5. token matches in purpose, category, and note.

Pinned/recent entries are stable tie-breakers, not stronger matches. Sorting is stable and locale-independent. This improves contextual command suggestions without changing insertion-only safety, confirmation for immediate execution, installed-command filtering, plugin isolation, pinned command persistence, or reordering. Existing shortcut reordering remains available; command history is still not fabricated from unreliable shell files.

## Validation evidence

Repository documentation intentionally distinguishes source implementation, local tests, CI builds, signed artifacts, published releases, and verified update compatibility. CI run/artifact/Preview URLs and exact published version are recorded below only after those systems actually succeed.

### Local checks on this working tree

- `python3 -m unittest discover -s tools -p 'test_*.py'`: source contracts; see latest result recorded in commit/CI logs.
- `gradle :app:testDebugUnitTest --tests com.oryn.terminal.ui.KlyroCommandQuickAccessTest --tests com.oryn.terminal.ui.KlyroCommandSearchTest --tests com.oryn.terminal.ui.KlyroCommandCatalogTest`: targeted palette tests.
- `git diff --check`: required before commit.

### CI and delivery

Observed on source commit `bcc524cb056e3edeade3425d389341a93b1c71e0`, GitHub Actions run [46801080207](https://github.com/ja3kies/Klyro-Shell/actions/runs/46801080207): `fast-gate`, full `debug-apk` including Android-test compilation, native/APK checks, Klyro signing, signed metadata, `publish-preview (branch)`, and `publish-preview (global)` succeeded.

Published branch Preview: `preview-1b8ed4ddd8cdfea01590c1b5ebab1f664b6fd4d094621b985d0c0e2af8e66129`; release `Klyro Preview · ux/product-polish-dec01`; `commitSha=bcc524cb056e3edeade3425d389341a93b1c71e0`; `versionCode=187032`; `versionName=0.4.24-dev.1870.1`. The downloaded `klyro-shell.apk` passed `apksigner verify`, package `com.klyro.shell`, `versionCode=187032`, minSdk 26/targetSdk 36, APK SHA-256 `7c6e9de87a2bfa2dea6142712c4fc19c5fe97f9d0103103cedd00fe901700e25` matching `klyro-update.json`. Its signing certificate SHA-256 `01a7e05326237fdfa4cda54e75fb8164cbe12bbc964d36e2d9c2d1a8ef7e5c14` exactly matches the prior canonical Preview APK. `new_code` is greater than the prior canonical `versionCode=178532`; no signature change or data clearing is needed.

The `promote-cumulative-preview` job concluded success but logged `Branch-only Preview: this commit does not include the cumulative channel.` `integration/senior-release-20261121` remained at `14297a3958d42ce1a8ee98f7d60b085d261a2f24`. Therefore the signed branch Preview and signature/version compatibility are verified, but **canonical `preview-latest` and in-app discovery of these changes are not claimed**. Reconcile this branch with the cumulative branch without discarding concurrent work and run canonical publication before closing P0. No physical-device installation, TalkBack, screenshot, keyboard/IME, or App Updates update on an existing device was executed.

An earlier source commit `e5d0dc6c86a08c9b0f8b5e2c8dbe7ddb52e8ace0`, run `46799869493`, failed Android-test compilation on unsupported `assertIsHeading`; `bcc524cb` replaces it with explicit `SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)`. Source Python contracts `682 tests`, targeted Kotlin tests, Android-test compilation, and local `git diff --check` passed. A full local `gradle test` on resource-constrained Android/Termux hit two 120-second test-worker timeouts and `QueueAdversarialTest` timeouts; the subsequent full CI build on the corrected committed tree passed. Canonical `OutputBoundsTest` and physical runtime results are not inferred from this local failure.

### Runtime validation limits

This environment has no attached Android device or usable emulator. The workflow `.github/workflows/android-device-robot.yml` requires a trusted self-hosted ARM64 `klyro-android-device` device and cannot substitute a standard x86 emulator for Klyro's ARM64-only native runtime. Standard Android instrumentation/emulator validation remains unexecuted locally; CI success alone does not prove physical ergonomics or update compatibility on an existing installation.
