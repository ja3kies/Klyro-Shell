"""User-approved workspace actions and cumulative APK delivery are protected contracts."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
S = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroWorkspaceSheet.kt").read_text()
POLICY = (ROOT / "docs/BRANCH_AND_RELEASE_POLICY.md").read_text()
CI = (ROOT / ".github/workflows/android-build.yml").read_text()

class ProtectedProductContracts(unittest.TestCase):
    def test_workspace_edit_delete_are_direct_and_protected(self):
        actions = S.split("// Protected product behavior:", 1)[1].split("if (editorId != null)", 1)[0]
        self.assertIn("entry.id != KlyroWorkspaceCatalog.GENERAL", actions)
        self.assertIn("onClick = { editProject(entry.id, entry.name) }", actions)
        self.assertIn("onClick = { deletingId = entry.id }", actions)
        self.assertIn('contentDescription = "Edit " + entry.name', actions)
        self.assertIn('contentDescription = "Delete " + entry.name', actions)
        self.assertNotIn("DropdownMenu(", actions)
        self.assertIn("onRenameProject(editTarget.id, editorText)", S)
        self.assertIn("if (onDeleteProject(id)) deletingId = null else deleteFailed = true", S)
        self.assertIn("renameSessionId = id", S)
        self.assertIn("closeSessionId = id", S)

    def test_session_edit_mode_and_motion_are_protected(self):
        self.assertIn('Text(if (editingSessions) "Done" else "Edit")', S)
        self.assertIn("var editingSessions by rememberSaveable", S)
        self.assertIn("enabled = !current && !editingSessions", S)
        self.assertIn("if (editingSessions)", S)
        self.assertIn("projectTabs.isNotEmpty() && editingSessions && motionEnabled", S)
        self.assertIn("closeSessionId == null && editorId == null && deletingId == null", S)
        self.assertIn("KlyroCloseSessionDialog(", S)
        self.assertIn("Session Edit/Done", POLICY)

    def test_cumulative_publication_is_head_and_ancestry_checked(self):
        self.assertIn("Non-negotiable product contracts", POLICY)
        self.assertIn("Cumulative APK delivery", POLICY)
        self.assertIn('head_sha="$(gh api', CI)
        self.assertIn('metadata["commitSha"] != os.environ["GITHUB_SHA"]', CI)
        self.assertIn('lineage" == ahead || "$lineage" == identical', CI)
        self.assertIn('Isolated branch: publish its own Preview only.', CI)
