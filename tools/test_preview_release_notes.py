"""Behavioral tests for build-specific Preview notes, using temporary Git repositories."""
import json
import os
import sys
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import preview_release_notes as notes

class PreviewReleaseNotesTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        cwd = os.getcwd()
        os.chdir(self.temp.name)
        self.addCleanup(os.chdir, cwd)
        subprocess.run(["git", "init", "-q"], check=True)
        subprocess.run(["git", "config", "user.email", "fixture@example.com"], check=True)
        subprocess.run(["git", "config", "user.name", "Fixture"], check=True)
        self.base = self.commit("feat: old highlight")

    def commit(self, title):
        subprocess.run(["git", "commit", "-q", "--allow-empty", "-m", title], check=True)
        return notes.git("rev-parse", "HEAD")

    def test_exact_published_range_changes_between_builds(self):
        first = self.commit("fix: restore keyboard touch")
        second = self.commit("feat: add update center")
        old = notes.notes_for(first, self.base)
        new = notes.notes_for(second, first)
        self.assertIn("restore keyboard touch", old["releaseNotes"])
        self.assertNotIn("old highlight", old["releaseNotes"])
        self.assertIn("add update center", new["releaseNotes"])
        self.assertNotIn("restore keyboard touch", new["releaseNotes"])
        self.assertEqual(new["notesBaseSha"], first)
        self.assertEqual(new["changes"][0]["sha"], second)
        self.assertEqual(new["changeCount"], 1)

    def test_notes_preserve_unicode_line_separators_in_a_git_subject(self):
        title = "Find improvements\u2028Recherche améliorée"
        head = self.commit(title)
        new = notes.notes_for(head, self.base)
        self.assertEqual(new["changes"], [{"sha": head, "title": title}])
        self.assertEqual(new["releaseNotes"], "- " + title)

    def test_rebuild_reports_no_new_source_commits(self):
        data = notes.notes_for(self.base, self.base)
        self.assertEqual(data["changeCount"], 0)
        self.assertEqual(data["changes"], [])
        self.assertIn("rebuild", data["releaseNotes"])

    def test_missing_baseline_is_disclosed(self):
        head = self.commit("fix: next")
        data = notes.notes_for(head, "0" * 40)
        self.assertEqual(data["notesScope"], "recentHistory")
        self.assertIsNone(data["notesBaseSha"])
        self.assertIn("next", data["releaseNotes"])

    def test_non_object_previous_manifest_uses_recent_history(self):
        previous = Path("previous.json")
        previous.write_text("[]")
        current = Path("current.json")
        current.write_text(json.dumps({"branch": "main", "commitSha": self.base}))
        with patch.object(sys, "argv", ["notes", "--metadata", str(current), "--previous", str(previous)]):
            notes.main()
        updated = json.loads(current.read_text())
        self.assertEqual(updated["notesScope"], "recentHistory")
        self.assertEqual(updated["changes"][0]["sha"], self.base)

    def test_bounded_history_is_disclosed(self):
        for i in range(notes.LIMIT + 2):
            head = self.commit(f"feat: change {i}")
        data = notes.notes_for(head, self.base)
        self.assertEqual(len(data["changes"]), notes.LIMIT)
        self.assertEqual(data["changeCount"], notes.LIMIT + 2)
        self.assertIn("Showing", data["releaseNotes"])
        self.assertLessEqual(len(data["releaseNotes"]), 8000)

if __name__ == "__main__":
    unittest.main()
