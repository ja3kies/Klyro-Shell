from pathlib import Path
import unittest
from xml.etree import ElementTree

APP = Path(__file__).resolve().parents[1] / "app/src/main"
UI = APP / "java/com/oryn/terminal/ui"


class TranscriptExportContract(unittest.TestCase):
    def test_existing_menu_opens_a_review_of_a_bounded_snapshot(self):
        pane = (UI / "TerminalPane.kt").read_text()
        menu = pane.split("val toolsMenu:", 1)[1].split("val tabStripScroll", 1)[0]
        self.assertIn("getTranscriptTail(KlyroTranscriptExportPolicy.MAX_UTF16_UNITS)", menu)
        self.assertIn("transcriptExport.offer(snapshot)", menu)
        self.assertNotIn("openOutputStream", menu)
        self.assertNotIn("launch(", menu)
        self.assertEqual(pane.count("onClick = { copySession() }"), 1)

    def test_confirmation_gates_the_document_picker_and_selected_destination(self):
        dialog = (UI / "KlyroTranscriptExport.kt").read_text()
        self.assertIn('ActivityResultContracts.CreateDocument("text/plain")', dialog)
        self.assertIn("if (!state.choosing && !state.writing && state.draft === snapshot)", dialog)
        self.assertEqual(dialog.count('createDocument.launch("klyro-terminal.txt")'), 1)
        self.assertIn('if (uri != null)', dialog)
        self.assertIn("val approved = state.choosing", dialog)
        self.assertIn('if (!approved || snapshot == null || uri.scheme != "content")', dialog)
        self.assertIn('KlyroTranscriptExportPolicy.writeUtf8(stream, snapshot.text)', dialog)
        self.assertNotIn("rememberSaveable", dialog)

    def test_review_exposes_scope_warning_and_translations(self):
        dialog = (UI / "KlyroTranscriptExport.kt").read_text()
        self.assertIn("if (snapshot.truncated)", dialog)
        self.assertIn("TerminalActionPolicy.selectionPages(reviewedText)", dialog)
        self.assertIn("if (isRecovery) SessionRecoveryStore.plainText(snapshot.text) else snapshot.text", dialog)
        sets = [{node.attrib["name"] for node in ElementTree.parse(APP / "res" / lang / "transcript_export.xml").getroot()}
                for lang in ("values", "values-fr")]
        self.assertEqual(*sets)
