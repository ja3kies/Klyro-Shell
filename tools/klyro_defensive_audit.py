"""Run named Klyro defensive source and host-tool checks (no networking)."""
from __future__ import annotations

import json
from pathlib import Path
import sys
import unittest

TOOLS = Path(__file__).resolve().parent
GROUPS = {
    "updates": ("in_app_updates_contract", "extra_protection_wiring"),
    "android_platform": ("platform_defensive_boundary", "background_resume_contract", "p0_lifecycle_shortcuts"),
    "terminal_input": ("native_paste_request_races", "select_paste_adversarial", "session_paste_review_ux",
                       "shortcut_contract", "shortcut_dispatch_race", "adversarial_three_passes"),
    "plugin_data": ("plugin_async_import", "plugin_busy_dismissal", "plugin_confirm_rotation", "plugin_import_rotation",
                    "plugin_missing_bundle", "plugin_picker_mime", "plugin_registry_io", "plugin_registry_refresh_race",
                    "plugin_rotation_completion", "plugin_stale_remove", "plugins_import_arbitration",
                    "ux_closure_plugins_palette"),
    "runtime_and_targeting": ("failed_pty_recovery", "end_session_rotation", "session_confirmation_rotation",
                              "setup_recovery_ux", "stale_action_guards", "workspace_delete_target",
                              "workspace_editor_rotation", "terminal_runtime_warning_action",
                              "protected_product_contracts"),
}
EXTRA_TOOL_MODULES = ("test_prepare_proot_runtime",)


class Ledger(unittest.TextTestResult):
    def __init__(self, *args):
        super().__init__(*args)
        self.rows = {}

    def addSuccess(self, test):
        super().addSuccess(test)
        self.rows[test.id()] = "PASS"

    def addFailure(self, test, err):
        super().addFailure(test, err)
        self.rows[test.id()] = "FAIL"

    def addError(self, test, err):
        super().addError(test, err)
        self.rows[test.id()] = "ERROR"

    def addSkip(self, test, reason):
        super().addSkip(test, reason)
        self.rows[test.id()] = "SKIP"


def main(file: str) -> int:
    sys.path.insert(0, str(TOOLS))
    modules = {
        f"test_klyro_{suffix}" if suffix != "in_app_updates_contract" else f"test_{suffix}": group
        for group, suffixes in GROUPS.items() for suffix in suffixes
    }
    modules.update({name: "host_runtime_tool" for name in EXTRA_TOOL_MODULES})
    for module in modules:
        if not (TOOLS / f"{module}.py").is_file():
            raise SystemExit(f"Missing audited module: {module}")
    suite = unittest.defaultTestLoader.loadTestsFromNames(sorted(modules))
    res = unittest.TextTestRunner(verbosity=1, resultclass=Ledger).run(suite)
    rows = [{"id": name, "group": modules.get(name.split(".", 1)[0], "loader"),
             "result": value} for name, value in sorted(res.rows.items())]
    Path(file).write_text(json.dumps(rows, indent=2) + "\n", encoding="utf-8")
    print(f"Recorded {len(rows)} distinct named source/tool checks.")
    return 0 if res.wasSuccessful() and len(rows) == res.testsRun else 1


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(f"Usage: {sys.argv[0]} <evidence.json>")
    raise SystemExit(main(sys.argv[1]))
