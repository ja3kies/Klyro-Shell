# Klyro Shell

Klyro is an Android terminal with local shell sessions, workspaces and its own
Termux-compatible packages. It can run alongside Termux. The two apps do not
share a home directory, installed packages or shell configuration.

**Status:** development Preview. Builds are available for ARM64 devices running
Android 8.0 (API 26) or later. A successful CI build is not a Stable release.

## Install a Preview

Get the signed APK from [GitHub Releases](https://github.com/ja3kies/Klyro-Shell/releases).
If Klyro is already installed, use **Settings → App Updates → Preview**. Use
the signed Preview to upgrade an existing installation. A local debug build may
have a different signing key or a lower Android version code.

When you first open Klyro, set up its private environment from Home. This
downloads the shell bootstrap if it is missing. Nothing is installed into the
separate Termux app.

## What's in the Preview

- Bash sessions backed by a PTY, with ANSI rendering, extra keys, search and
  scrollback. You can group sessions into workspaces and switch between them.
  Android can stop the process in the background; a restored screen is not
  proof that the original command is still running.
- A command palette and a package catalog. The catalog can install packages
  from the signed indexes it can verify. Some entries are guides only.
- Terminal themes and key profiles from **Plugins**. Install a theme there,
  then apply it in **Settings → Appearance**.
- A read-only Android/Gradle project check under **Home → Workspaces → Prepare
  project**. It checks the wrapper, Java executables and the SDK platform.
  It does not configure the SDK or prove that the project builds on Android.

The [Preview notes](docs/PREVIEW_NOTES.md) cover changes in this development
series. The [Stable checklist](docs/KLYRO_STABLE_READINESS.md) lists the evidence
still needed before making a release.

## Source layout

| Path | What's there |
| --- | --- |
| `app/` | Android app, Compose screens, session manager, bootstrap and package catalog |
| `terminal-emulator/` | Vendored Termux emulator with Klyro-specific patches |
| `tools/` | Runtime preparation, CI checks and device QA tools |
| `third_party/termux-runtime/` | Notices for the packaged native runtime |
| `docs/` | Release policy, QA instructions and validation records |

Klyro keeps the legacy application ID `com.oryn.terminal` so existing installs
can upgrade in place. Paths expected by Termux binaries are mapped by PRoot
into Klyro's private storage. No access to another app's private data is needed.

## Build from source

The current [Android workflow](.github/workflows/android-build.yml) uses
**JDK 17**, **Gradle 9.4.1**, **Android SDK 36** and **NDK 27.0.12077973**.
Use the workflow as the source of truth for locally preparing the native
runtime and font assets. `tools/prepare_proot_runtime.py` requires Python 3,
`gpgv` and `dpkg-deb`. It verifies the Termux metadata and archives and
extracts files into a new staging directory; it doesn't install host packages.

Once the assets are in place, run:

```sh
gradle :app:testDebugUnitTest :terminal-emulator:testDebugUnitTest
gradle :app:lintDebug :app:assembleDebug
python3 -m unittest discover -s tools -p 'test_*.py'
```

The local debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
Run the [Android acceptance checks](docs/KLYRO_ANDROID_ACCEPTANCE.md) on a device
to verify startup, shell commands and lifecycle behavior. Building the APK
does not run those checks.

### Optional: live Compose editing

Install Compose HotSwan 2.3.0 in Android Studio and set `klyroHotSwan=true`
in your user Gradle properties. Sync and run the local debug app, then select
the device in HotSwan. Remove the property and rebuild for a normal debug build.

## Credits and conventions

Klyro uses components and packages from [Termux](https://github.com/termux).
See the [runtime notices](third_party/termux-runtime/) and the notices in the
vendored sources. The [design rules](DESIGN_RULES.md) and
[branch policy](docs/BRANCH_AND_RELEASE_POLICY.md) apply to changes in this repo.
