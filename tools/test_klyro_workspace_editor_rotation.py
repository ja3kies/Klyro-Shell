"""Workspace name drafts are not lost by rotation or accidental sheet dismiss."""
import unittest
from pathlib import Path
S=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/KlyroWorkspaceSheet.kt").read_text()
class WorkspaceDraftTest(unittest.TestCase):
    def test_draft_state_saved(self):
        for k in ("editorId", "editorText", "editorError", "deletingId", "renameSessionId", "sessionMode", "sessionModeWorkspace", "draftOrder", "closeSelection", "closeReview"):
            self.assertIn(f"var {k} by rememberSaveable",S)
    def test_external_dismiss_preserves_editor_draft(self):
        self.assertIn("KlyroSheet(onDismissRequest = onDismiss,", S)
        self.assertIn("dismissEnabled = editorId == null && deletingId == null &&", S)
        self.assertIn("Save or Cancel this edit before closing Workspaces.", S)
    def test_save_requires_nonempty_name(self):
        self.assertIn("val canSave = editorText.trim().isNotEmpty()", S)
        self.assertIn("enabled = canSave", S)
        self.assertIn("KeyboardActions(onDone = { if (canSave) saveWorkspaceEdit() })", S)
if __name__=="__main__": unittest.main()
