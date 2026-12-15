"""One filled-action palette; preserve different roles for navigation and destructive flows."""
import re
import unittest
from pathlib import Path

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/oryn/terminal/ui"


class ComponentConsistency(unittest.TestCase):
    def test_feature_screens_do_not_define_filled_action_styles(self):
        for path in sorted(UI.glob("*.kt")):
            if path.name in {"KlyroActionButtons.kt", "KlyroDialog.kt"}:
                continue
            with self.subTest(screen=path.name):
                self.assertNotRegex(path.read_text(), r"\bButton\s*\(")

    def test_find_uses_modal_commit_and_quiet_dismiss(self):
        source = (UI / "TerminalPane.kt").read_text()
        find = source.split("if (showTranscriptSearch) {", 1)[1].split("if (showWorkspaceSheet) {", 1)[0]
        self.assertIn('KlyroModalPrimaryButton(', find)
        self.assertIn('enabled = selectedMatch != null && !searchingTranscript', find)
        self.assertIn('KlyroModalQuietButton(onClick = { showTranscriptSearch = false }', find)

    def test_dialog_roles_remain_distinct(self):
        source = (UI / "KlyroDialog.kt").read_text()
        primary, rest = source.split("internal fun KlyroModalPrimaryButton(", 1)[1].split(
            "internal fun KlyroModalDangerButton(", 1
        )
        danger, quiet = rest.split("internal fun KlyroModalQuietButton(", 1)
        self.assertIn("containerColor = colors.accent", primary)
        self.assertIn("containerColor = colors.dangerContainer", danger)
        self.assertIn("TextButton(", quiet)
        self.assertIn("contentColor = LocalKlyroColors.current.muted", quiet)
        for role in (primary, danger, quiet):
            self.assertIn("heightIn(min = KlyroUiMetrics.minTouch)", role)


if __name__ == "__main__":
    unittest.main()
