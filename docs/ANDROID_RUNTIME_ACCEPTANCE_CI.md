<!-- coderabbit-ai-generated:v1 -->

# Android runtime acceptance in CI

Use `Klyro Android runtime acceptance` to check the signed Klyro APK pair on a dedicated Android device. The hosted job verifies the Android build run belongs to the exact `main` commit selected for dispatch. The device job verifies the downloaded APKs match what is installed before starting instrumentation. The existing UI robot remains a separate smoke test.

## Prepare the runner and device

- Reserve a trusted Linux runner labeled `klyro-android-acceptance` with Bash, Python 3, `jq`, and `adb` on its PATH. Configure the Actions runner service environment with `KLYRO_ACCEPTANCE_SERIAL` set to the dedicated device's ADB serial. Use a dedicated host with only synthetic data, and restrict runner access to trusted code. Labels select runners; they do not grant or restrict access.
- Use an authorized ARM64 device on Android API 34–37. Keep it awake and unlocked. Confirm its current Android user is the test user. Instrumentation can restart Klyro, so finish every job in that user first.
- Select a successful **Android build** run from `main` at the commit to be tested. Download its two signed artifacts while they are available:

  ```sh
  gh run download BUILD_RUN_ID -n klyro-shell-debug -D ./acceptance-app
  gh run download BUILD_RUN_ID -n klyro-shell-tests -D ./acceptance-tests
  ```

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:724e53feba36e2a7d7168aba5294a67ce1b5ecb601a1e57c946e5a904aa98d86 -->

- On the dedicated device, get the current Android user ID with `adb -s DEVICE_SERIAL shell am get-current-user`. Install both APKs for that test user. The test APK needs `-t` to allow a test-only package:

  ```sh
  adb -s DEVICE_SERIAL install -r --user USER_ID ./acceptance-app/klyro-shell-signed.apk
  adb -s DEVICE_SERIAL install -r -t --user USER_ID ./acceptance-tests/klyro-shell-tests-signed.apk
  ```

  If an update is incompatible, stop and choose a clean disposable device or user rather than uninstalling an existing copy.

<!-- /coderabbit-ai-generated:v1 -->
- On that device, complete Klyro's first-run setup in the app. In Klyro Bash, install the acceptance tools deliberately with `pkg install git python nodejs curl openssh clang make nano vim`. Confirm npm is present; if the selected Node package ships it separately, install the matching npm package. Exit the preparation shell and leave no live Klyro jobs.

## Dispatch and interpret the result

1. In GitHub Actions, select **Klyro Android runtime acceptance** and **Run workflow** from `main`. The workflow must be present on the default branch before it can be dispatched.
2. Set `build_run_id` to the Android build run ID. Check `dedicated_device_ready` only after the matching APKs and runtime are ready.
3. Read the **klyro-runtime-acceptance** artifact for the build run ID, source commit, installed and supplied APK hashes, Android version, and instrumentation outcome. The uploaded JSON omits the ADB serial field and host instrumentation command. If provenance, runner setup or artifact download fails before instrumentation, use the failed step logs.
4. Treat only `VALIDATED` as a pass for the selected instrumented cases on that device and APK pair. Repeat on every OS version in the supported matrix before claiming cross-version acceptance. The suite expects a prepared environment; record first-run behavior, real package transactions, same-signer updates, and Gradle → ADB → Logcat separately. This manual workflow does not publish a release or make hosted CI proof of device acceptance.

For local evidence including the bounded raw instrumentation log, use the [direct acceptance runner](TERMUX_PARITY_ENGINEERING.md#executable-android-acceptance) on an authorized dedicated device.
