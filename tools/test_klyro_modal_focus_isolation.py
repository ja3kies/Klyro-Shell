"""Terminal focus is restored only when the entire modal stack has closed."""
from pathlib import Path
import re
import unittest
S=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
class ModalFocusIsolation(unittest.TestCase):
 def test_main_terminal_does_not_take_focus_from_nested_dialogs(self):
  effect=re.search(r'LaunchedEffect\(\s*activeTabId,\s*activeTerminalView,', S)
  self.assertIsNotNone(effect)
  block=S[effect.end():].split('\n    BackHandler(',1)[0]
  for state in ('showWorkspaceSheet','showCommandPalette','showTerminalSettings',
                'showTranscriptSearch','showEndSessionConfirmation',
                'selectedOutput','pendingMultilinePaste','sessionSheetId',
                'renameDialogId','shellChooserSourceId','showToolsMenu','exportUiVisible'):
   self.assertIn(state,block)
  self.assertIn('view.requestFocus()',block)

 def test_export_dialog_and_picker_disable_terminal_back(self):
  activity=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
  self.assertIn('exportUiVisible = showExportPathDialog || pendingExportPath != null',activity)
  self.assertIn('exportUiVisible = exportUiVisible',activity)
  back=S.split('BackHandler(',1)[1].split('endSessionTargetId = activeTabId',1)[0]
  self.assertIn('enabled = !exportUiVisible',back)
if __name__=="__main__":unittest.main()
