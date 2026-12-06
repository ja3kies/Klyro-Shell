"""Entry-point wiring for user actions delivered after state has changed."""
from pathlib import Path
import unittest

APP = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal"
MAIN = (APP / "MainActivity.kt").read_text()
STATE = (APP / "TerminalSessionViewModel.kt").read_text()
SHEET = (APP / "ui/KlyroWorkspaceSheet.kt").read_text()
PANE = (APP / "ui/TerminalPane.kt").read_text()


class StaleActions(unittest.TestCase):
    def test_workspace_sheet_passes_displayed_target_and_reads_actual_result(self):
        self.assertIn("onAssignCurrentTab(expectedTabId, selected.id)", SHEET)
        self.assertIn("onAssignCurrentTab = onAssignWorkspace", MAIN)
        self.assertIn("onAssignCurrentTab = onAssignWorkspace", PANE)
        boundary = MAIN.split("onAssignWorkspace = { tabId, workspaceId ->", 1)[1]
        boundary = boundary.split("currentSessionId", 1)[0]
        self.assertIn("workspaceStore.contains(workspaceId)", boundary)
        assign = STATE.split("fun assignWorkspace(", 1)[1].split("fun resetWorkspace(", 1)[0]
        self.assertIn("if (activeTabId != tabId) return false", assign)
        self.assertIn("return true", assign)
        self.assertIn("assignmentSucceeded = onAssignCurrentTab(expectedTabId, selected.id)", SHEET)

    def test_async_session_launch_does_not_attach_to_deleted_workspace(self):
        launch = MAIN.split("private fun launchBash()", 1)[1].split("private fun closeBash()", 1)[0]
        mark = "workspaceId = workspaceStore.existingOrGeneral(targetWorkspaceId)"
        self.assertIn(mark, launch)
        self.assertLess(launch.index("withContext(Dispatchers.IO)"), launch.index(mark))

    def test_runtime_install_and_session_open_do_not_cross(self):
        launch = MAIN.split("private fun launchBash()", 1)[1].split("private fun closeBash()", 1)[0]
        stress = MAIN.split("suspend fun startDiagnosticStress()", 1)[1].split("private fun launchBash()", 1)[0]
        install = MAIN.split("private fun installEnvironment(", 1)[1].split("private fun installProotRuntime()", 1)[0]
        self.assertIn("if (runtimeMutationInProgress())", launch)
        self.assertIn("if (runtimeMutationInProgress())", stress)
        self.assertIn("if (bashLaunchInProgress || diagnosticLaunchInProgress", install)
        for block in (launch, stress):
            self.assertGreaterEqual(block.count("runtimeMutationInProgress()"), 2)
            self.assertLess(block.rindex("runtimeMutationInProgress()"), block.index("terminalState.attachSession("))


if __name__ == "__main__":
    unittest.main()
