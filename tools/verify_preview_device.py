"""Smoke test the exact release candidate as an in-place update on a disposable CI emulator."""
import json
import os
from pathlib import Path
import subprocess

from run_android_acceptance import RUNNER, capture_instrumentation, command, instrumentation_result, sha256


def verify():
    inputs = Path(os.environ["RUNNER_TEMP"])
    evidence = inputs / "preview-proof"
    evidence.mkdir(exist_ok=True)
    candidate = inputs / "candidate/klyro-shell.apk"
    manifest = inputs / "candidate/klyro-update.json"
    metadata = json.loads(manifest.read_text())
    if (metadata["commitSha"] != os.environ["GITHUB_SHA"] or metadata["apkSha256"] != sha256(candidate)
            or metadata["packageName"] != "com.klyro.shell"):
        raise ValueError("Candidate does not match its build")
    if command(["adb", "shell", "getprop", "ro.kernel.qemu"]) != "1":
        raise ValueError("Preview smoke tests require a disposable emulator")
    if "arm64-v8a" not in command(["adb", "shell", "getprop", "ro.product.cpu.abilist"]).split(","):
        raise ValueError("Image cannot run the signed ARM64 APK")
    previous = inputs / "previous/klyro-shell.apk"
    prior = json.loads(previous.with_name("klyro-update.json").read_text())
    if sha256(previous) != prior["apkSha256"] or prior["packageName"] != metadata["packageName"]:
        raise ValueError("Public Preview integrity check failed")
    # Installing over the real public package makes Android check certificate compatibility.
    command(["adb", "install", str(previous)], timeout=120)
    command(["adb", "shell", "run-as", "com.klyro.shell", "touch", "preview-upgrade-sentinel"])
    command(["adb", "install", "-r", str(candidate)], timeout=120)
    command(["adb", "shell", "run-as", "com.klyro.shell", "test", "-f", "preview-upgrade-sentinel"])
    command(["adb", "install", str(inputs / "tests/klyro-shell-tests-signed.apk")], timeout=120)
    cases = (
        ("com.oryn.terminal.ui.TerminalSessionManagementRouteUiTest", "centeredRainlineOpensPaletteAndRestoresSearch"),
        ("com.oryn.terminal.ui.TerminalClearLiveUiTest", "clearRearmsOnOutputAndPreservesThePendingLine"),
        ("com.oryn.terminal.ui.KlyroDevToolsArgumentUiTest", "onlyAConfirmedAvailableCommandRuns"),
        ("com.oryn.terminal.ui.KlyroDevToolsArgumentUiTest", "emptyFilterResetAndArgumentCancelDoNotRunCommands"),
        ("com.oryn.terminal.workspace.KlyroWorkspaceStoreFailureTest", "failedMutationsDoNotChangeVisibleWorkspaceSnapshot"),
    )
    for cls, method in cases:
        # One invocation per method: another passing method cannot replace the selected case.
        log = evidence / (method + ".txt")
        rc = capture_instrumentation(["adb", "shell", "am", "instrument", "-w", "-r",
            "-e", "class", cls + "#" + method, RUNNER], log)
        output = log.read_text(errors="replace")
        result = instrumentation_result(output, rc, expected_classes=(cls,))
        if (result["status"] != "VALIDATED" or result["tests_completed"] != 1
                or {line.removeprefix("INSTRUMENTATION_STATUS: test=") for line in output.splitlines()
                    if line.startswith("INSTRUMENTATION_STATUS: test=")} != {method}):
            # Only bounded system diagnostics from this disposable synthetic fixture.
            with (evidence / (method + "-logcat.txt")).open("w") as target:
                subprocess.run(["adb", "logcat", "-b", "crash", "-b", "main", "-b", "system", "-d", "-t", "3000", "TerminalSession:V",
                    "libc:V", "AndroidRuntime:E", "DEBUG:V", "*:S"], stdout=target, timeout=30, check=True)
            raise ValueError("Instrumentation failed: " + method)
        if method == "centeredRainlineOpensPaletteAndRestoresSearch":
            with (evidence / "rainline-terminal.png").open("wb") as image:
                subprocess.run(["adb", "exec-out", "run-as", "com.klyro.shell", "cat", "cache/rainline-terminal.png"],
                               stdout=image, check=True, timeout=30)
            if not (evidence / "rainline-terminal.png").read_bytes().startswith(b"\x89PNG\r\n\x1a\n"):
                raise ValueError("Missing Rainline capture")
    (evidence / "candidate.json").write_bytes(manifest.read_bytes())


if __name__ == "__main__":
    verify()
