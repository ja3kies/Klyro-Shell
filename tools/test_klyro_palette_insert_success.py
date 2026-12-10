"""Accepted insertions alone enter the recent list; failed deliveries keep the palette open."""
from pathlib import Path
import unittest
UI=Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui"
P=(UI/"KlyroCommandPalette.kt").read_text()
T=(UI/"TerminalPane.kt").read_text()
class InsertSuccessContract(unittest.TestCase):
 def test_insert_callback_reports_delivery(self):
  self.assertIn('onInsert: (String) -> Boolean',P)
  self.assertIn('if (onInsert(snippet)) {\n            recordInsertion(id)\n            onDismiss()',P)
  self.assertIn('Return to the Bash prompt and retry',P)
  self.assertIn('val emulator = session.emulator',T)
  self.assertIn('TerminalActionPolicy.insertCommandIfCurrent(activeTabId, currentSessionId(), promptAvailable, snippet)',T)
 def test_palette_checks_prompt_and_live_registry(self):
  section=T.split("if (showCommandPalette) {",1)[1].split("if (showEndSessionConfirmation)",1)[0]
  self.assertIn("pluginManager.observeRegistry",section)
  self.assertIn("withContext(Dispatchers.IO)",section)
  self.assertIn("isPluginCommandActive = pluginManager::isActiveCommand",section)
  self.assertIn("pendingMultilinePaste == null && nativePasteRequest == null",section)
  self.assertIn("hasForegroundJob() != true",section)
  self.assertIn("emulator.insertPinnedCommandWithResult(it)",section)
  self.assertIn("if (!isPluginCommandActive(command))",P)
 def test_plugin_errors_never_look_like_success(self):
  self.assertIn('if (onInsert(command.insert))',P)
  self.assertIn('Terminal unavailable for insertion. Retry at the Bash prompt.',P)
  self.assertNotIn('recordInsertion(command.insert)',P)
 def test_empty_results_can_recover_from_both_filters(self):
  self.assertIn('pinnedOnly = false; availableOnly = false\n                                        clearSearch()',P)
  self.assertIn('query = ""; info = null; unsafeFeedback = false',P)
if __name__=="__main__":unittest.main()
