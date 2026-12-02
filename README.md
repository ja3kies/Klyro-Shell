# Klyro Shell

Klyro is an Android terminal with private Bash sessions, workspaces, searchable output and offline command packs. It installs as `com.klyro.shell` and keeps its files separate from Termux. The packaged runtime targets ARM64.

## Install and update

Use the [release page](https://github.com/ja3kies/Klyro-Shell/releases) to inspect the channel and version before installing. Preview builds are for testing. Android requires a compatible signing identity for an in-place update. Keep a copy of important project files before switching channels.

## Build and run

On a Linux host, install JDK 17, Python 3, gpgv, dpkg-deb and the Android SDK. With the SDK command-line tools on your PATH, run from the repository root:

```sh
sdkmanager 'platforms;android-36' 'build-tools;36.0.0' 'ndk;27.0.12077973' 'cmake;3.22.1'
python3 tools/prepare_proot_runtime.py build/klyro-runtime
mkdir -p app/src/main/jniLibs app/src/main/assets
cp -R build/klyro-runtime/jniLibs/. app/src/main/jniLibs/
cp -R build/klyro-runtime/assets/. app/src/main/assets/
./gradlew :app:assembleDebug
```

The local APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Use a separate test device or profile when testing local builds and check signing compatibility with existing installs.

## Test

- Host checks: `python3 -m unittest discover -s tools`
- JVM behavior: `./gradlew :app:testDebugUnitTest :terminal-emulator:testDebugUnitTest`
- Physical Android acceptance: [Pixel daily trial](docs/PIXEL_DAILY_TRIAL_ACCEPTANCE.md). Package operations, interactive input and recovery require the installed runtime.

## Interface and project status

[Home](docs/validation/ui-refinement-20261116/home-before.png) and [command packs](docs/validation/ui-refinement-20261116/plugins-explore-before.png) are historical device captures from November 16. The [documentation index](docs/README.md) identifies current entry points and historical evidence. Use the release assets and matching commit when assessing a particular build.
