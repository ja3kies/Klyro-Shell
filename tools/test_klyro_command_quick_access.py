"""Curated command quick access cannot retain or execute sensitive shell input."""
from pathlib import Path
import unittest
S=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/KlyroCommandPalette.kt").read_text()
class CommandQuickAccessContract(unittest.TestCase):
 def test_only_curated_command_ids_persist(self):
  self.assertIn('getSharedPreferences("klyro_command_quick_access"',S)
  self.assertIn('KlyroCommandQuickAccess.encode(',S)
  self.assertIn('insertCurated(entry.command, snippet)',S)
  self.assertIn('if (onInsert(snippet))',S)
  self.assertIn('recordInsertion(id)',S)
  self.assertNotIn('recordInsertion(command.insert)',S)
 def test_pin_and_recent_ui(self):
  self.assertIn('togglePin(entry.command)',S)
  self.assertIn('No quick-access commands yet.',S)
  self.assertIn('Recently inserted',S)
  self.assertIn('You can pin up to 8 commands',S) if False else None
  self.assertIn('Quick access holds up to 8 commands.',S)
 def test_only_explicit_caution_acceptance_records_insertion(self):
  self.assertIn('pendingCautionId = entry.command',S)
  review=S.split('pendingCautionCommand?.let { command ->',1)[1]
  self.assertIn('KlyroCommandCatalog.isInstalled(entry, installedPrefix)',review)
  self.assertIn('KlyroCommandCatalog.safeInsertion(entry) == command',review)
  self.assertIn('insertCurated(entry.command, command)',review)
  self.assertIn('if (onInsert(snippet))',S)
  self.assertIn('not run automatically',S)
 def test_filter_ready_only_uses_prefix_check(self):
  self.assertIn('KlyroCommandQuickAccess.available(KlyroCommandCatalog.all(), installedPrefix)',S)
  self.assertIn('selected.filter { it.command in availableCommands.orEmpty() }',S)
  self.assertIn('withContext(Dispatchers.IO)',S)
  self.assertNotIn('KlyroCommandCatalog.isInstalled(entry, installedPrefix)',S.split('items(matches, key =',1)[1].split('onClick = {',1)[0])
  self.assertIn('KlyroCommandQuickAccess.rank(',S)
 def test_clear_recent_does_not_modify_bash_or_pins(self):
  self.assertIn('if (confirmClearRecent)',S)
  # Clearing must be confirmed by the platform, and a failed commit must not
  # pretend the list was cleared.
  self.assertIn('prefs.edit().remove("recent_inserts").commit()',S)
  self.assertIn('recentIds = emptyList()',S)
  self.assertIn('Recent insertions could not be cleared',S)
  self.assertNotIn('prefs.edit().clear()',S)
  self.assertIn('Bash history and terminal pinned commands stay unchanged.',S)
if __name__=="__main__":unittest.main()
