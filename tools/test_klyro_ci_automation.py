"""Source contracts for Klyro CI orchestration."""
import importlib.util
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
BUILD = (ROOT / ".github/workflows/android-build.yml").read_text()
ROBOT = (ROOT / ".github/workflows/android-device-robot.yml").read_text()
TARGET = (ROOT / "tools/ci_targeted_tests.py").read_text()
REPORT = (ROOT / "tools/ci_build_report.py").read_text()


spec = importlib.util.spec_from_file_location("ci_targeted_tests", ROOT / "tools/ci_targeted_tests.py")
selector = importlib.util.module_from_spec(spec)
spec.loader.exec_module(selector)


class TargetedSelectorTests(unittest.TestCase):
    def test_single_test_file_runs_only_that_test(self):
        command = selector.command_for(["tools/test_klyro_ci_automation.py"])
        self.assertIn("tools.test_klyro_ci_automation", command)
        self.assertNotIn("discover", command)

    def test_kotlin_change_forces_full_suite(self):
        self.assertIn("discover", selector.command_for(["app/src/main/java/Foo.kt"]))

    def test_python_runtime_change_forces_full_suite(self):
        self.assertIn("discover", selector.command_for(["tools/klyro_ui_robot.py"]))

    def test_unknown_base_forces_full_suite(self):
        self.assertIn("discover", selector.command_for(None))

    def test_empty_diff_forces_full_suite(self):
        self.assertIn("discover", selector.command_for([]))

    def test_targeted_test_can_import_a_sibling_tool(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            tools = root / "tools"
            tools.mkdir()
            (tools / "fixture_helper.py").write_text("EXPECTED = 42\n")
            (tools / "test_fixture.py").write_text(
                "import unittest\n"
                "from fixture_helper import EXPECTED\n"
                "class Regression(unittest.TestCase):\n"
                "    def test_helper_import(self):\n"
                "        self.assertEqual(EXPECTED, 42)\n"
            )
            with mock.patch.object(selector, "ROOT", root):
                self.assertEqual(selector.run_checks(["tools/test_fixture.py"]), 0)

    def test_deleting_a_helper_alongside_a_test_edit_runs_full_suite(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)

            def git(*args):
                command = ["git", "-c", "user.name=CI Test", "-c", "user.email=ci@example.invalid", *args]
                return subprocess.check_output(command, cwd=root, text=True, stderr=subprocess.STDOUT).strip()

            git("init", "--quiet")
            tools = root / "tools"
            tools.mkdir()
            test = tools / "test_fixture.py"
            helper = tools / "fixture_helper.py"
            test.write_text("old test\n")
            helper.write_text("helper\n")
            git("add", ".")
            git("commit", "-qm", "Create fixture")
            base = git("rev-parse", "HEAD")
            helper.unlink()
            test.write_text("updated test\n")
            git("add", "-A")
            git("commit", "-qm", "Remove helper and update a test")
            with mock.patch.object(selector, "ROOT", root), mock.patch.dict(os.environ, {"CI_BASE_SHA": base}):
                self.assertIn("discover", selector.command_for(selector.changed_files()))

    def test_local_helpers_cannot_be_hidden_by_a_test_only_commit(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            def git(*args):
                return subprocess.check_output(
                    ["git", "-c", "user.name=CI Test", "-c", "user.email=ci@example.invalid", *args],
                    cwd=root, text=True, stderr=subprocess.STDOUT).strip()

            git("init", "-q")
            tools = root / "tools"
            tools.mkdir()
            test = tools / "test_fixture.py"
            helper = tools / "tracked.py"
            test.write_text("old test")
            helper.write_text("old helper")
            git("add", ".")
            git("commit", "-qm", "Baseline")
            base = git("rev-parse", "HEAD")
            test.write_text("new test")
            git("commit", "-qam", "Test edit")
            with mock.patch.object(selector, "ROOT", root), mock.patch.dict(os.environ, {"CI_BASE_SHA": base}):
                self.assertIn("tools.test_fixture", selector.command_for(selector.changed_files()))
                helper.write_text("dirty helper")
                self.assertIn("discover", selector.command_for(selector.changed_files()))
                helper.write_text("old helper")
                (tools / "untracked.py").write_text("new helper")
                self.assertIn("discover", selector.command_for(selector.changed_files()))


class AutomationContracts(unittest.TestCase):
    def test_progressive_gate_precedes_expensive_android_job(self):
        self.assertIn("fast-gate:", BUILD)
        self.assertIn("needs: fast-gate", BUILD)
        self.assertIn("bash scripts/check-project.sh fast", BUILD)
        self.assertIn("python3 tools/ci_targeted_tests.py", (ROOT / "scripts/check-project.sh").read_text())

    def test_cache_is_used_without_unverified_native_asset_caching(self):
        self.assertIn("gradle/actions/setup-gradle@v4", BUILD)
        self.assertIn("cache-read-only:", BUILD)
        self.assertNotIn("actions/cache@v3", BUILD)

    def test_targeted_tests_fail_closed_to_full_suite(self):
        self.assertIn('"unittest", "discover"', TARGET)
        self.assertIn('"git", "diff"', TARGET)
        self.assertIn("test_", TARGET)

    def test_report_always_runs_and_persists(self):
        self.assertIn("if: always()", BUILD)
        self.assertIn("tools/ci_build_report.py", BUILD)
        self.assertIn("klyro-build-summary", BUILD)
        self.assertIn("GITHUB_STEP_SUMMARY", REPORT)
        self.assertIn("klyro-shell-signed.apk", REPORT)
        self.assertIn("versionName", REPORT)

    def test_preview_requires_signed_artifact_and_never_substitutes_debug_signing(self):
        self.assertIn("id: preview_signing", BUILD)
        self.assertIn("preview_signed: ${{ steps.preview_signing.outputs.available }}", BUILD)
        self.assertIn("needs.debug-apk.outputs.preview_signed == 'true'", BUILD)
        self.assertIn("needs.debug-apk.result == 'success'", BUILD)
        self.assertIn("KLYRO_KEYSTORE_BASE64", BUILD)
        self.assertIn("KLYRO_KEYSTORE_PASSWORD", BUILD)
        self.assertIn("KLYRO_KEY_ALIAS", BUILD)
        self.assertIn("KLYRO_KEY_PASSWORD", BUILD)
        self.assertIn("apksigner\" verify --verbose app/build/outputs/apk/debug/klyro-shell-signed.apk", BUILD)
        self.assertNotIn("KLYRO_PREVIEW_KEYSTORE_BASE64", BUILD)

    def test_preview_metadata_matches_signed_apk_branch_commit_and_monotonic_version(self):
        self.assertIn('metadata["commitSha"] != os.environ["GITHUB_SHA"]', BUILD)
        self.assertIn('metadata["branch"] != os.environ["GITHUB_REF_NAME"]', BUILD)
        self.assertIn('metadata["apkSha256"] != hashlib.sha256', BUILD)
        self.assertIn("(( new_code <= old_code ))", BUILD)
        self.assertIn("A newer or identical Preview is already published; refusing downgrade.", BUILD)
        self.assertIn("cancel-in-progress: false", BUILD)
        self.assertIn("tools/preview_release_notes.py", BUILD)

    def test_robot_requires_real_device_and_uploads_evidence(self):
        self.assertIn("workflow_dispatch:", ROBOT)
        self.assertIn("self-hosted", ROBOT)
        self.assertIn("adb devices", ROBOT)
        self.assertIn("tools/klyro_ui_robot.py", ROBOT)
        self.assertIn("klyro-device-robot-evidence", ROBOT)
        self.assertIn("if-no-files-found: error", ROBOT)


if __name__ == "__main__":
    unittest.main()
