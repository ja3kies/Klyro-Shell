# Android project check (Preview)

> Historical Preview record. The dialog was later replaced by [project workspaces](WORKSPACE_PROJECT_DIRECTORY.md).
Open **Home → Workspaces → Prepare project**. Enter a directory relative to Klyro's private home; for example, `projects/Oryn`. Select **Check**.

- In Klyro, not in the separate Termux app, look for a Gradle settings/build file, wrapper script, wrapper JAR and wrapper properties. A complete wrapper does not require the global Gradle package. A wrapper is not run or trusted merely because its files exist.
- Report whether `java` and `javac` were found under the private runtime prefix. This does not verify their versions, ABI or launchability.
- Look for an unambiguous literal `compileSdk`/ `compileSdkVersion` in root or `app` Gradle files. Dynamic builds and ambiguous declarations are reported as undetermined. Look for the platform JAR within the private `sdk.dir`, or under `~/android-sdk` or `~/Android/Sdk` when none was declared. No project's code or shell environment is loaded; custom SDK paths outside those bounds and linked files are not checked.
- The Gradle and OpenJDK 17 actions open existing package sheets. Their normal signed-index, source and explicit installation gates still apply; the diagnostic cannot install anything. OpenJDK 17 is one option, not a diagnosis of the version required.
- The check does not validate build tools (such as AAPT2), downloaded Gradle dependencies, signing, or the ability to build an APK on the device.

Host regression tests cover an Oryn-shaped fixture, dynamic or conflicting declarations, an incomplete wrapper, private SDK detection, path boundaries, and script non-execution. On-device: check Oryn, confirm that a missing JDK opens its package sheet without installation, return to the same folder and recheck. The real Pixel build remains a separate acceptance step.
