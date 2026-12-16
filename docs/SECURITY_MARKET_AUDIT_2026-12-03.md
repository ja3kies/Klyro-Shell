# Klyro Shell — adversarial security and top-1 viability audit

**Date:** 2026-12-03  
**Baseline:** `d4b5ceb5` (`feat(ux): soften and unify haptic feedback`)  
**Scope:** Android attack surface, update/bootstrap trust, local data handling, release pipeline, licensing, and evidence for the claim that Klyro can become the top Android terminal.  
**Method:** source review, CI review, APK inspection with `aapt`/`apksigner`/`unzip`, Python and JVM test execution, and review of previously recorded compilation/lint results. No new physical-device testing was possible in this environment.

This is an audit, not a code change. It deliberately separates what is implemented, what is covered by tests, what was verified on a device, and what remains blocked.

---

## 1. Executive verdict

**Security:** Klyro has an unusually strong application-level security foundation for an early project. The manifest is tight, private storage is separated from the real Termux installation, update installs require a matching signing certificate, bootstrap downloads are pinned by SHA-256, SAF imports are bounded and canonicalised, and there is no WebView or dynamic code loading.

It is **not yet a hardened public release**. The published Preview and stable artifacts are debug-variant APKs with `application-debuggable`, the terminal has no screenshot/Recents protection, and the project has no top-level licence. Those are release-trust problems, not cosmetic ones.

**Top-1 viability:** Not supported by current evidence. The engineering and design direction are credible, and the "safe, polished terminal that coexists with Termux" niche is real. But "top 1 Android terminal" requires production release hygiene, device-validated reliability, broader ABI/device reach, store distribution, and clear licensing. Klyro currently has none of those fully closed.

The defensible current claim is: **a differentiated, well-engineered early build with a strong security posture and a credible path to top-tier status as a Termux companion.** The phrase "top 1" should not be used in public material yet.

---

## 2. Evidence classes

| Class | Meaning in this report |
|---|---|
| **Confirmed** | Verified directly in source and/or by a command run in this audit. |
| **Test-confirmed** | Covered by an automated test that was run successfully. |
| **Recorded** | Previously measured result, not re-executed in this pass. |
| **Source-only** | Reviewed in code/CI but not exercised on a real device. |
| **Blocked** | Cannot be verified in this environment. |
| **Unverified** | No sufficient evidence either way. |

Current measured evidence:

- Python quality suite: **701 tests, OK** (re-run in this pass).
- JVM unit tests: **568 passed, 0 failed, 1 skipped** (re-run in this pass; app 513 + emulator 55).
- Kotlin/AndroidTest compilation: **green** (recorded).
- Android lint: **0 errors, 81 warnings** (recorded).
- `Klyro-Preview.apk`: version `0.4.24-dev.1898.1`, versionCode `189832`, ARM64-only, signed by `CN=Klyro Shell, O=Klyro`, certificate SHA-256 `01a7e05326237fdfa4cda54e75fb8164cbe12bbc964d36e2d9c2d1a8ef7e5c14`, and **debuggable**.
- The JVM re-run used local Gradle `9.9.3` on JDK `21`; CI pins Gradle `9.4.1` on JDK `17`. The test outcome is green in both recorded contexts, but this difference is itself a reproducibility gap noted under P2.
- Physical-device checks: **blocked** — no Android device attached.
- Hosted x86 emulator: **blocked for native execution** — ARM64-only native libraries cannot load.
- Full APK assembly from Termux: **blocked** by the bundled NDK `ndk-build` not running on aarch64.

---

## 3. Findings

Severity reflects release risk for a terminal that may hold credentials, SSH keys, tokens, and source code.

### P0 — Published artifacts are debuggable

**Evidence (confirmed):**

- CI builds `:app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease` (`.github/workflows/android-build.yml:215`), but publication uses the debug APK.
- The debug APK is zipaligned and re-signed with the Klyro certificate, then copied to `klyro-shell.apk` (`android-build.yml:319-322`).
- That artifact is uploaded as `klyro-shell-debug` (`android-build.yml:365-371`) and consumed unchanged by both `publish-stable-release` (`:419-443`) and `publish-preview` (`:464-537`).
- The release build is compiled but never published, and no `signingConfigs` block exists in `app/build.gradle.kts`.
- Local inspection of `Klyro-Preview.apk` reports `application-debuggable`.

**Impact:**

- Any user or process with adb access can use `run-as com.klyro.shell` against a debuggable install and read private app data, including shell history, workspace state, and plugin preferences.
- Debuggers and heap inspection are enabled.
- The APK retains debug tooling and loses the release variant's shrink/obfuscation posture (`isMinifyEnabled = false` at `app/build.gradle.kts:65`).
- A terminal is a high-value target. Shipping a debuggable build undermines the otherwise strong storage and update design.
- Store review and security-conscious users will treat this as a production blocker.

**Fix:**

1. Add a real release build type with `isMinifyEnabled = true`, a release signing config, and `debuggable false`.
2. Publish only `app/build/outputs/apk/release/app-release.apk` (or the signed release equivalent).
3. Add a CI gate that fails publication if `aapt dump badging` contains `application-debuggable`, if the package/version does not match metadata, or if `apksigner verify` does not show the expected certificate.
4. Keep debug APKs as CI-only artifacts with short retention.

**Acceptance:** a fresh install and an in-app update both use a non-debuggable, signed, minified APK; the published metadata SHA-256 matches the published APK; the signing certificate matches the previously installed app.

---

### P1 — No screenshot or Recents protection

**Evidence (confirmed):** no use of `FLAG_SECURE`, `setRecentsScreenshotEnabled`, `setShowWhenLocked`, or equivalent in `app/src/main` (repository-wide search returned no matches).

**Impact:**

- Terminal output, hostnames, tokens, keys, and command lines can appear in the Recent-apps thumbnail, screenshots, and screen recordings.
- Android 13+ exposes a per-activity Recents screenshot control that is currently unused.
- For a developer terminal, this is a realistic secret-exposure path that does not require malware.

**Fix:**

- Set `WindowManager.LayoutParams.FLAG_SECURE` on the terminal surface by default, with an explicit user preference to allow screenshots.
- Call `setRecentsScreenshotEnabled(false)` on Android 13+ where appropriate.
- Consider hiding content in the Recents snapshot while keeping the app switcher entry usable.
- Add a device test that verifies the Recents thumbnail does not contain terminal text and that screenshots are blocked when the preference is on.

**Acceptance:** device evidence for Recents, screenshot, and screen-record behaviour in both preference states.

---

### P1 — Redistribution licence is unresolved

**Evidence (confirmed):**

- `git ls-files` contains no top-level `LICENSE`, `COPYING`, or equivalent.
- `terminal-emulator/LICENSE.md` states that `termux/termux-app` is GPLv3-only, with an Apache-2.0 exception for the `terminal-view` and `terminal-emulator` modules.
- `terminal-emulator/UPSTREAM.md` says: "Review upstream licensing before redistribution."
- `docs/UPSTREAM_NOTICES.md` says Klyro is "currently intended for personal use" and that exact upstream terms must be reviewed before redistributing source or binaries.
- `app/build.gradle.kts:99` excludes `/META-INF/{AL2.0,LGPL2.1}` from packaging, removing common dependency licence metadata from the APK.
- The APK ships only icon/font notices and a proot copyright file; there is no project licence or complete third-party notice bundle.

**Impact:**

- Public APK distribution, store listing, or source publication without a clear licence is a legal and reputational risk.
- The Termux exception covers the vendored terminal modules, but not the entire Klyro project, the Chimera-derived PTY bridge, or all transitive dependencies.
- "Top 1" implicitly requires a distributable product. This is currently a hard blocker for that claim.

**Fix:**

- Choose and add a top-level licence for Klyro-owned code.
- Audit the Chimera PTY provenance and terms; record the result.
- Generate a complete third-party notice bundle and ship it in the APK and repository.
- Stop excluding licence metadata unless the resulting notice bundle is demonstrably complete.
- Add an SPDX/licence header policy for new files.

**Acceptance:** legal review sign-off, a top-level licence, complete notices, and an APK whose licence assets cover every bundled component.

---

### P2 — Update metadata authenticity rests on TLS and repository control

**Evidence (confirmed):**

- `KlyroUpdateRepository` fetches release JSON and metadata over HTTPS from `api.github.com`/`github.com` only (`KlyroUpdateRepository.kt:306-312`, `:257-305`).
- The APK digest lives inside the same metadata object; there is no separate signature over the metadata.
- `KlyroUpdateInstaller` verifies size, SHA-256, package name, version code, newer-than-installed, and equality of the APK signing certificate with the installed app (`KlyroUpdateInstaller.kt:52-81`).

**Assessment:** the signing-certificate equality check is the real trust anchor and prevents an attacker without the Klyro keystore from installing a malicious update over an existing install. A compromise of the GitHub repository or a maintainer token could still publish arbitrary *content*, but the APK would need to be signed by the same key. That is a meaningful defence.

**Fix (defence in depth):**

- Sign the update metadata with an offline key (minisign, Sigstore/cosign, or an equivalent) and verify it in-app before trusting version, branch, and digest fields.
- Pin or document the public key and rotation process.
- Consider disabling automatic redirects or re-validating the final URL after redirect.
- Keep the existing certificate-equality check; do not weaken it.

**Acceptance:** tampered metadata with a valid-looking digest is rejected in a unit test; normal update flow still works.

---

### P2 — Supply chain and build reproducibility gaps

**Evidence (confirmed):**

- `gradle/`, `gradlew`, and `gradlew.bat` are untracked (`git status` shows `?? gradle/`, `?? gradlew`); the wrapper is not part of the repository.
- `gradle/wrapper/gradle-wrapper.properties` has no `distributionSha256Sum`.
- CI installs Gradle `9.4.1` through `gradle/actions/setup-gradle@v4` (`android-build.yml:96-100`) without an explicit checksum.
- `settings.gradle.kts:23` adds JitPack; `app/build.gradle.kts:126` consumes `com.termux.termux-app:terminal-view:0.118.0` from it.
- There is no Gradle dependency-verification metadata.
- GitHub Actions are referenced by moving tags (`actions/checkout@v4`, `actions/setup-java@v4`, `android-actions/setup-android@v3`, `gradle/actions/setup-gradle@v4`, `reactivecircus/android-emulator-runner@v2`, etc.), not commit SHAs.

**Impact:** a compromised upstream tag or repository can change build inputs without a Klyro code change. JitPack is a third-party build service and a weaker link than a checksum-verified Maven Central artifact. Untracked wrapper files make local and CI builds non-identical.

**Fix:**

- Commit the wrapper and add `distributionSha256Sum`.
- Enable Gradle dependency verification and commit the metadata.
- Pin actions to full commit SHAs; use Dependabot/Renovate to update them.
- Prefer a checksum-verified artifact for `terminal-view`, or vendor it with the same review discipline as `terminal-emulator`.
- Document the accepted build-input set.

---

### P2 — ARM64-only reach and testability

**Evidence (confirmed):** `app/build.gradle.kts:50` sets `abiFilters += setOf("arm64-v8a")`; APK inspection reports `native-code: 'arm64-v8a'`.

**Impact:**

- No x86_64 emulator support, which is why hosted instrumentation cannot execute the native PTY/proot path.
- No 32-bit ARM devices and no x86 Chromebooks.
- Modern phones are overwhelmingly ARM64, so this is not a mass-market blocker, but it is a reach and testability limitation and it weakens a broad "top 1" claim.

**Fix:** document supported devices; add an x86_64 debug variant for CI instrumentation if the native stack permits; keep the production APK ARM64-only if that is the deliberate support boundary.

---

### P2 — No new physical-device evidence

**Evidence (blocked):** no device is attached; instrumented tests compile but do not run; the hosted x86 emulator cannot load the ARM64 native libraries; full APK assembly on Termux is blocked by the NDK.

**Unverified behaviours:**

- TalkBack traversal and announcements.
- Haptic feel for TAP/TOGGLE/LONG_PRESS and the terminal bell.
- 200% font scaling and large-display layouts.
- Landscape and split-screen behaviour.
- IME switching, hardware-keyboard behaviour, and extra-key row.
- Light/dark theme rendering and contrast.
- Process death, Activity recreation, and session recovery.
- Background survival, foreground-service notification, and lock-screen behaviour.
- Actual bootstrap install, `pkg` operations, and proot package upgrades.

**Impact:** the product's strongest claims are UX polish and reliability. Without device evidence, those claims are source/test assertions, not demonstrated outcomes.

**Fix:** run a small but real ARM64 device matrix (for example Android 8/12/16 or the oldest supported plus a current Pixel-class device) and record evidence under `docs/validation/`.

---

### P3 — Exported launcher activity accepts arbitrary extras

**Evidence (confirmed):** `MainActivity` is `android:exported="true"` (`AndroidManifest.xml:27-28`) and has no intent filter of its own; the launcher aliases provide the MAIN/LAUNCHER entry points. `onNewIntent` only reads the boolean `freeze_reports` (`MainActivity.kt:808-812`).

**Impact:** any app can bring Klyro to the foreground and request the diagnostics panel. No user data is returned and no privileged action is performed. Low risk.

**Fix:** if the activity-alias model allows it, set `MainActivity` to `exported="false"` and verify both launcher aliases still work. Otherwise, require a documented action or ignore unknown senders. Do not change this without on-device alias testing.

---

### P3 — Minor logging and update-permission exposure

**Evidence (confirmed):**

- `MainActivity.onDestroy` logs lifecycle state and live-session count via `Log.i("KlyroLifecycle", ...)` (`MainActivity.kt:815-820`); storage code logs warnings.
- `REQUEST_INSTALL_PACKAGES` is declared (`AndroidManifest.xml:4`) to support in-app updates.

**Impact:** lifecycle logs are low-sensitivity and modern Android restricts logcat, but release builds should not emit operational detail. `REQUEST_INSTALL_PACKAGES` is a sensitive permission and a store-policy discussion point, though it is justified by the sideload update model.

**Fix:** gate diagnostic logs on `BuildConfig.DEBUG` or remove them from release. Document why the install permission is required, and consider a Play-distributed flavour that uses the platform update flow instead.

---

## 4. Confirmed strengths

These are not marketing claims; they are properties verified in source or by tests.

| Area | Evidence |
|---|---|
| No WebView, JavaScript bridge, or dynamic code loading | Repository search found no WebView/`addJavascriptInterface`/`loadUrl`; the plugin manager explicitly documents declarative command packs only (`KlyroPluginManager.kt:11`). |
| Backup and data extraction closed | `allowBackup="false"`, `fullBackupContent="false"`, and exclusion rules for root/device-root (`AndroidManifest.xml:9-11`; `res/xml/klyro_data_extraction_rules.xml`). |
| Provider not exported | Update `FileProvider` is `exported="false"` and exposes only `cache/updates/` (`AndroidManifest.xml:13-21`; `res/xml/klyro_update_file_paths.xml`). |
| Foreground service not exported | `KlyroSessionService` is `exported="false"` with `specialUse` type (`AndroidManifest.xml:57-64`). |
| PendingIntents immutable | `FLAG_IMMUTABLE` used for notification and freeze-report intents (`KlyroSessionService.kt:81,131`; `FreezeRecorder.kt:181`). |
| SAF imports are bounded and canonical | 32 MiB cap, canonical-root containment, symlink rejection, collision cap (`KlyroFileSafety.kt:13-14,43-53`). |
| Clipboard is conservative | Paste capped at 64 KiB UTF-8/UTF-16 with control-character rejection (`ClipboardPastePolicy.java`); OSC 52 terminal-originated clipboard writes are disabled (terminal-emulator upstream note). |
| Bootstrap is pinned and extracted defensively | SHA-256 pin for `bootstrap-2026.10.25-r1`, size/deadline limits, zip traversal and symlink protections, staging activation (`TermuxBootstrapInstaller.java:49-55` and extraction code). |
| Proot runtime is manifest-verified | APK-native files are checked against per-file SHA-256 entries before activation (`ProotRuntimeInstaller.java:211-224`). |
| Update install validates identity | Package name, version code, newer-than-installed, SHA-256, and signer equality (`KlyroUpdateInstaller.kt:52-81`). |
| Preview archives are strict | Only `klyro-shell.apk`, `klyro-update.json`, and `klyro-update.json.sig` allowed; duplicate/size checks, digest and signature re-verification (`KlyroUpdateRepository.kt` archive path). |
| Diagnostics are private and redacted | 700-character cap, private-path redaction, no stack traces; reports stored privately and exported only through user action (`KlyroDiagnostics.java`; `FreezeReportStore`). |
| No analytics or crash-reporting SDK | No Firebase/Crashlytics/Sentry/telemetry dependency found. |
| Plugin surface is not arbitrary code execution | Command packs are exact reviewed read-only templates; no scripting engine. |
| Python suite healthy | 706 tests pass (post-fix re-run; see §9). |
| JVM suite healthy | 571 tests pass, 1 skipped (post-fix re-run; see §9). |

The main lesson from this table is that Klyro's problem is **not** a weak application sandbox. It is release engineering, privacy defaults, legal readiness, and device proof.

---

## 5. Top-1 market assessment

### 5.1 What "top 1 Android terminal" actually requires

| Requirement | Why it matters | Klyro status |
|---|---|---|
| Production-trust release | Users install a terminal to hold secrets; debuggable builds and unclear licensing destroy trust. | **Blocker** (P0 debug artifacts, P1 licence). |
| Device reach | Top products must run on the devices people own, including x86/Chromebooks and older ARM32 hardware. | **Partial/blocker** (ARM64-only). |
| Distribution | Sideload-only limits reach and update trust; Play/F-Droid presence signals legitimacy. | **Weak** (repository ships GitHub release APKs with in-app sideload updates; no Play/F-Droid distribution path found in the repo). |
| Reliability on real devices | Multi-session survival, process death, background service, IME, and package operations must be proven. | **Unverified** (no device evidence in this pass). |
| Compatibility | Termux package ecosystem, proot paths, shell tooling, Android 8-16 behaviour. | **Promising but unverified** on device. |
| Experience | Terminal ergonomics, accessibility, typography, haptics, themes, small-screen layout. | **Strong source/test evidence; device evidence missing.** |
| Ecosystem/support | Docs, issue response, security policy, reproducible builds, community. | **Early.** |

### 5.2 Competitive reality

- **Termux** owns the local-Linux-on-Android category through a decade of package ecosystem, F-Droid distribution, plugins, and community knowledge. Matching it on package parity is a multi-year effort.
- **Termius** owns the polished SSH/multi-device niche, not the local shell niche.
- **UserLAnd/Andronix** own guided Linux-distro installation, not terminal craft.
- Klyro's credible differentiation is **coexistence with Termux + safety defaults + design quality**. That is a real gap in the market, but it is a "best companion/safe local terminal" position before it is a "replace Termux" position.

### 5.3 Verdict

Klyro can plausibly become **the best-designed, safest local Android terminal and the best Termux companion**. It cannot credibly claim **the top Android terminal overall** until:

1. Published builds are production builds.
2. Terminal privacy defaults are closed.
3. Licensing is resolved.
4. Reliability is demonstrated on physical ARM64 devices.
5. Reach and distribution are broadened.

That is not a rejection of the product. It is a sequencing statement: trust and proof first, market claim second.

---

## 6. Prioritised plan

### Now (release blockers)

1. **Publish a real release build.**
   - Non-debuggable, minified, signed with the Klyro certificate.
   - CI assertion on `application-debuggable`, package/version, SHA-256, and signer.
   - Publish only the release artifact; keep debug artifacts CI-only.
2. **Close screenshot/Recents exposure.**
   - `FLAG_SECURE` default with a user preference; Recents suppression on Android 13+.
   - Device evidence in both states.
3. **Resolve licensing.**
   - Top-level licence, Chimera PTY review, complete third-party notices, restore licence metadata excluded at `app/build.gradle.kts:99`.
4. **Run the physical-device matrix.**
   - TalkBack, 200% font, landscape, IME, haptics, process death, background, lock screen, light/dark.
   - Record evidence under `docs/validation/`.

### Next (hardening and reach)

5. Commit the Gradle wrapper with `distributionSha256Sum`; add dependency verification; pin actions by SHA; vendor or checksum-pin `terminal-view`.
6. Sign update metadata with an offline key and verify it in-app.
7. Add an x86_64 debug variant for instrumentation, or explicitly document ARM64-only support and its test consequences.
8. Prepare store distribution: privacy policy, data-safety declaration, permission justification for `REQUEST_INSTALL_PACKAGES`, reproducible-build notes.

### Later (market)

9. Publish a support matrix and a security policy.
10. Build a public evidence page: device test results, update verification, licence notices, release checks.
11. Only then use category-leading language, and only for the position actually earned.

---

## 7. Evidence table

| Claim | Evidence | Class |
|---|---|---|
| Published artifacts are debuggable | CI publishes `app-debug.apk`; `aapt` on `Klyro-Preview.apk` reports `application-debuggable` | **Confirmed** |
| Release APK is built but unused | `assembleRelease` in CI; publication consumes debug path | **Confirmed** |
| Release is unminified | `isMinifyEnabled = false` (`app/build.gradle.kts:65`) | **Confirmed** |
| No screenshot protection | No `FLAG_SECURE`/`setRecentsScreenshotEnabled` in source | **Confirmed** |
| No top-level licence | `git ls-files` has no licence file | **Confirmed** |
| Termux module has GPLv3/Apache exception | `terminal-emulator/LICENSE.md` | **Confirmed** |
| Redistribution caveat remains | `docs/UPSTREAM_NOTICES.md` | **Confirmed** |
| Update checks signer equality | `KlyroUpdateInstaller.kt:70-81` | **Confirmed** |
| Update metadata is unsigned | Metadata JSON is trusted after HTTPS; no detached signature | **Confirmed** |
| Bootstrap is SHA-256 pinned | `TermuxBootstrapInstaller.java:49-55` | **Confirmed** |
| Proot runtime is hash-verified | `ProotRuntimeInstaller.java:211-224` | **Confirmed** |
| SAF imports are bounded/canonical | `KlyroFileSafety.kt:13-14,43-53` | **Confirmed** |
| Clipboard paste is bounded | `ClipboardPastePolicy.java` | **Confirmed** |
| PendingIntents are immutable | `KlyroSessionService.kt:81,131`; `FreezeRecorder.kt:181` | **Confirmed** |
| No WebView/dynamic code | Repository search; `KlyroPluginManager.kt:11` | **Confirmed** |
| No analytics SDK | Dependency/search review | **Confirmed** |
| ARM64-only | `app/build.gradle.kts:50`; APK `native-code` | **Confirmed** |
| Wrapper untracked, no checksum | `git status`; `gradle-wrapper.properties` | **Confirmed** |
| Actions tag-pinned | Workflow `uses:` entries | **Confirmed** |
| Python suite passes | 706 tests, OK (post-fix re-run) | **Test-confirmed** |
| JVM suite passes | 571 pass, 1 skip (post-fix re-run) | **Test-confirmed** |
| Lint has 0 errors | 81 warnings (last recorded run) | **Recorded** |
| Device UX/accessibility | No device attached; ARM64 native libs block hosted emulator | **Blocked** |
| Bootstrap/package operations on device | Not executed | **Blocked** |
| Top-1 market position | Contradicted by debug artifacts, ARM64-only, sideload-only, missing device proof, unresolved licence | **Unsupported** |

---

## 8. Bottom line

Klyro does not have a malware-shaped security problem. It has a **production-trust problem**: the build users install is a debug build, the screen is not protected, the project is not licensed for redistribution, and the product has not been proven on a physical device in this audit.

Fix those four things before making any "top 1" claim. The underlying architecture, storage model, update signer check, bootstrap pinning, and bounded file/clipboard handling are good enough to build on. The next milestone is not another feature; it is a release users can trust.

---

## 9. Fix status addendum (2026-12-03)

This section records what changed after the audit. It deliberately separates code that is present from evidence that it works. No row is marked green without a command result, and nothing here replaces the blocked device matrix.

### Implemented and locally tested

| Finding | Change | Evidence class |
|---|---|---|
| P0 debug publication | `release` build enables R8, resource shrinking and `isDebuggable = false`; CI signs `app-release-unsigned.apk` with the `KLYRO_*` PKCS12 key, refuses `application-debuggable`, emits `signingCertificateSha256` and `releaseBuild: true`, and publishes only the release APK plus metadata. Debug APKs remain CI-only. | **Implemented; CI run not yet observed** |
| P1 screenshot/Recents | `FLAG_SECURE` and `setRecentsScreenshotEnabled(false)` are applied by default; Settings → Privacy has a labelled opt-out that updates the window immediately and survives restarts via `KlyroTerminalUiPreferences.SECURE_SCREEN`. | **Implemented; device behaviour not verified** |
| P1 licence | Top-level Apache-2.0 `LICENSE`, packaged copy at `assets/licenses/KLYRO-APACHE-2.0.txt`, `NOTICE.md`, updated upstream notices, and dependency `META-INF` licence files retained via `pickFirsts`. | **Implemented; Chimera PTY terms still unresolved, so redistribution is not fully cleared** |
| P2 unsigned update metadata | `klyro-update.json` is signed detached with RSA-2048/SHA-256 in CI (`KLYRO_UPDATE_SIGNING_KEY_B64`), verified in CI, and verified in-app before any field is trusted, for both release assets and Preview archives. Missing or invalid signatures reject the update. | **Test-confirmed on app and Python verifier; CI secret and CI run pending** |
| P2 supply-chain pinning | Gradle wrapper committed with `distributionSha256Sum`; every workflow `uses:` pinned by commit SHA; Actions remain annotated with version comments. | **Implemented; dependency verification not yet generated** |
| P2 ARM64-only reach | `docs/SUPPORT_MATRIX.md` records ARM64-only support, API 26 minimum, no x86_64/ARM32 build, hosted-emulator limits, and the required physical-device matrix. README links to it. | **Documented** |
| P3 exported activity | `MainActivity` is no longer exported; the launcher activity aliases remain the public MAIN/LAUNCHER entry points. | **Implemented; alias launching not device-verified** |
| P3 lifecycle logging | `Log.i` lifecycle messages are gated on `BuildConfig.DEBUG`. | **Implemented** |

### Verification run in this pass

- Python: `python -m unittest discover -s tools -p 'test_*.py'` — **706 tests, OK** (includes the new detached-signature verifier regression suite).
- JVM: `gradle :app:testDebugUnitTest :terminal-emulator:testDebugUnitTest` — **BUILD SUCCESSFUL; 571 tests, 0 failures, 1 skipped**.
- Workflow syntax: `bash -n` on the extracted `run:` blocks — **OK**.
- Local `gradle :app:lintDebug` — **blocked** by the bundled NDK `ndk-build` on an aarch64 host (`Unknown host CPU architecture: aarch64`). This is an environment limitation, not a lint result. The last recorded lint result remains 0 errors / 81 warnings.

### Still open

1. **CI publication has not been executed.** The release-signing and metadata-signing path must be observed in a real workflow run before the P0 and P2 update findings can be called green.
2. **`KLYRO_UPDATE_SIGNING_KEY_B64` must be created.** Generate the keypair locally, store the base64 PEM as a repository secret, and never commit it. The public half is already embedded in `KlyroUpdateSignature.kt`.
3. **Gradle dependency verification is not implemented.** Wrapper checksums and SHA-pinned actions reduce the attack surface, but dependency artifact checksums are still unverified.
4. **Physical-device evidence is still absent.** TalkBack, 200% font, landscape, IME, haptics, light/dark, process death, background service, lock screen, bootstrap/PRoot and package-manager operations remain unverified.
5. **Chimera PTY redistribution terms remain under review.** The Apache-2.0 choice covers Klyro-owned code only; it does not resolve that upstream question.
6. **ARM64-only remains a reach limit.** No x86_64 or ARM32 build is produced, and the hosted x86 emulator cannot execute the native runtime.

The release-trust blockers are now addressed in code. They become closed claims only after a successful signed CI publication, the metadata-signing secret, dependency verification, and dated physical-device evidence.
