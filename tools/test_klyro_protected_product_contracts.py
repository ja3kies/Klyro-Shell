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
        self.assertIn('contentDescription = "Edit " + entry.displayName', actions)
        self.assertIn('contentDescription = "Delete " + entry.displayName', actions)
        self.assertNotIn("DropdownMenu(", actions)
        self.assertIn("onRenameProject(editTarget.id, editorText)", S)
        self.assertIn("if (onDeleteProject(id)) deletingId = null else deleteFailed = true", S)
        self.assertIn("renameSessionId = id", S)
        self.assertIn("closeReview = selectedToClose.toLongArray()", S)
        self.assertIn("onCloseWorkspaceSessions(selected.id, reviewed.toList())", S)

    def test_original_workspace_session_jiggle_keeps_staggered_card_motion(self):
        # 1b4cca2c introduced this timing and per-session phase; PR #82 confirms it.
        self.assertIn("infiniteRepeatable(tween(2400, easing = LinearEasing))", S)
        rows = S.split("orderedTabs.forEachIndexed", 1)[1].split("sessionError?.let", 1)[0]
        self.assertIn("key(id)", rows)
        self.assertIn("val offset = (id % 17) / 17.0", rows)
        self.assertIn("rotationZ = (0.65 * sin(2 * Math.PI * (phase * 5 + offset)))", rows)
        self.assertIn("translationY = (sin(2 * Math.PI * (phase * 7 + offset * 2))).toFloat().dp.toPx()", rows)

    def test_cumulative_publication_is_head_and_ancestry_checked(self):
        self.assertIn("Non-negotiable product contracts", POLICY)
        self.assertIn("Cumulative APK delivery", POLICY)
        self.assertIn('head_sha="$(gh api', CI)
        self.assertIn('metadata["commitSha"] != os.environ["GITHUB_SHA"]', CI)
        self.assertIn('lineage" == ahead || "$lineage" == identical', CI)
        self.assertIn('Isolated branch: publish its own Preview only.', CI)
