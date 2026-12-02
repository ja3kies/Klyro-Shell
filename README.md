<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:13ceedb262244315fc6dec9eadf3093d6c1695c8c0b0057ad7b4dcf0d8739882 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:2829a55237ecf439aa8a7c90e17dcb99d3084b99e40596df4d36a843aadafaad -->

# Klyro Shell

[![Android build](https://github.com/ja3kies/Klyro-Shell/actions/workflows/android-build.yml/badge.svg?branch=main)](https://github.com/ja3kies/Klyro-Shell/actions/workflows/android-build.yml)

Klyro Shell is an Android terminal with a private Bash and package environment. It has session tabs, workspaces, scrollback search, a command palette, and configurable colors and keys.

**Status: developer preview.** Klyro ships for ARM64 devices. The APK declares Android 8.0 (API 26) as its minimum; the current device acceptance plan covers API 34–37. Successful builds and host tests do not establish that the shell works on a particular device.

## Try on a device

1. Open a successful [Android build](https://github.com/ja3kies/Klyro-Shell/actions/workflows/android-build.yml) for the commit you want to test. Download `klyro-shell-debug` when available. It contains the Klyro-signed APK and is the appropriate artifact for an existing install using that signer. The `klyro-shell-debug-key` artifact is for a disposable test device.
2. Install the APK on an ARM64 device and complete setup in the app. First run needs internet access to download and verify the pinned Termux bootstrap.
3. Try Bash and the package tools in Klyro's own environment. If Android rejects an update for a signature mismatch, keep the existing installation and obtain an APK with the matching signer.

Klyro installs as `com.klyro.shell` and runs PRoot with its own home, package prefix, and sessions inside Android's app sandbox. It does not need an installed copy of Termux or use Termux's private files. Android file access uses the system document picker; selecting a folder does not mount it in Bash. Android can end running sessions when it stops the app process. There is no full environment backup yet. An on-device Android SDK, Gradle and ADB workflow still needs device validation.

## Build from source

Use Linux with JDK 17 and Python 3.10 or newer. The Gradle wrapper selects Gradle 9.4.1. Install Git, curl, GnuPG (`gpgv`), `dpkg-deb`, and binutils (`readelf`). Set `ANDROID_HOME` to your Android SDK and install the required packages with Android Studio's SDK Manager or:

```sh
sdkmanager 'platforms;android-36' 'build-tools;35.0.0' 'build-tools;36.0.0' 'ndk;27.0.12077973'
```

From the repository root:

```sh
bash scripts/prepare-android-assets.sh
./gradlew :app:assembleDebug
```

Asset preparation is shared with CI. It checks signed Termux metadata and checksums for the pinned ARM64 runtime, verifies the bundled terminal fonts and licenses, then stages the generated files. The APK is `app/build/outputs/apk/debug/app-debug.apk`.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:bab9ebe9dd9dae5142634d838b6886e9bf8b0a0f6f51c21d9cfcc50132bdbb5f -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:4d44e735e0c1f2d75a31b98ce4653221837bdb1df44fa8c514d3728b2ed18528 -->

## Open a project in one step

Open **Workspaces** from Home or the terminal menu. For a named workspace, select **Start folder** in its options and enter a directory under Klyro's home, such as `projects/my-app`. Choose **Open terminal here** to start a new Bash session in that project. The folder preference survives app restarts; jobs and scrollback are not restored.

If the folder is moved or deleted, change or clear it in Workspaces. Klyro does not silently start in another folder. An empty folder setting starts in Home. Existing tabs and their jobs are unaffected.

## Automate a terminal task

<!-- /coderabbit-ai-generated:v1 -->

Open **Command Palette → Routines**. Start with a Git review, Android build and test, or recent device logs, or save your own one-line shell sequence. For example, `git status --short && git diff --check` stops before the second step if the first fails.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:05b03a6545ae46d272ba56c48d321fc8fa445840aa336816842903b891131b1c -->

Search routines by name or command, and duplicate a routine to make a variation. Save a routine for the current tab’s workspace or make it available in every workspace.

The preview shows the exact text. **Copy** puts it on the clipboard. **Insert** puts it into the current terminal; press **Enter** to run it. To supply a path or another value each time, write a routine such as `git log -- "$1"` and choose **Pass an argument**. This runs the routine in a child Bash and passes the value as one argument. Custom routines are stored on this device.

## Reuse terminal context

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:ad7efdf103b8060551ca35c9f165b9546e29884766446961e6fd7e63bb4e01e4 -->

Use **Whole words** in terminal Find to exclude longer identifiers. **Copy match page** copies the excerpts from the current results page in terminal order. In **Workspaces**, **Copy cd command** copies the command for the saved start folder, with spaces and quotes handled for you.

<!-- /coderabbit-ai-generated:v1 -->

<!-- /coderabbit-ai-generated:v1 -->

## Verify a change

```sh
bash scripts/check-project.sh fast  # Host regression checks; no Android SDK needed
bash scripts/check-project.sh full  # Verified assets, tests, lint, APKs, and native alignment
```

CI calls the same script. Use its `tests`, `lint`, or `package` mode to repeat a single stage. `package` expects the verified assets to be prepared.

<!-- /coderabbit-ai-generated:v1 -->

GitHub runs the Android build for eligible pull requests, branch pushes affecting the build, and version tags. To request a build manually, use **Run workflow** in GitHub Actions. The signed artifacts are optional and only appear when signing credentials are configured.

- [Branch and release policy](docs/BRANCH_AND_RELEASE_POLICY.md)
- [Runtime architecture and Termux compatibility evidence](docs/TERMUX_PARITY_ENGINEERING.md)
- [ARM64 device acceptance runbook](docs/ANDROID_RUNTIME_ACCEPTANCE_CI.md)
- [Manual device acceptance checklist](docs/KLYRO_ANDROID_ACCEPTANCE.md)


<!-- /coderabbit-ai-generated:v1 -->


<!-- /coderabbit-ai-generated:v1 -->

<p align="center">
  <strong>KLYRO SHELL</strong><br>
  <sub>Independent by design. Built for the command line.</sub>
</p>

### Live Compose editing with HotSwan

Use Gradle 9.4.1 and JDK 17. Install Compose HotSwan 2.3.0 in Android Studio and set
`klyroHotSwan=true` in your user Gradle properties. Sync, run the local debug
app, select the device in the HotSwan window, then save a composable. Remove
the property and rebuild to return to the ordinary debug app.
