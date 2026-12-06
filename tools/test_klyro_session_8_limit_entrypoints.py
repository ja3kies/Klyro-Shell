"""All new-session entry points respect the eight PTY limit and sheet stack."""
from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui"
S=(P/"KlyroSessionSheets.kt").read_text()
U=(P/"KlyroUiComponents.kt").read_text()
T=(P/"TerminalPane.kt").read_text()
class SessionLimitConsistency(unittest.TestCase):
 def test_action_row_has_disabled_semantics(self):
  self.assertIn('enabled: Boolean = true',U)
  action=U.split('internal fun KlyroActionRow(',1)[1].split('internal fun KlyroMenuItem(',1)[0]
  self.assertRegex(action,r'\.clickable\([^)]*enabled\s*=\s*enabled\s*,\s*role\s*=\s*Role\.Button\s*,')
  self.assertIn('if (!enabled) stateDescription = "Unavailable"',U)
 def test_session_details_disable_new_when_full(self):
  self.assertIn('canCreateSession = tabs.size < 8',T)
  self.assertIn('enabled = canCreateSession',S)
  self.assertIn('"Maximum 8 sessions"',S)
 def test_direct_new_terminal_action_disables_at_limit(self):
  self.assertIn('canCreateSession = tabs.size < 8 && !launchingBash',T)
  self.assertIn('enabled = canCreateSession',S)
  self.assertIn('"Maximum 8 sessions"',S)
  self.assertIn('onNewTerminal = {',T)
  self.assertIn('onNewTab()',T)
 def test_removed_chooser_has_no_stale_state_or_focus_guard(self):
  self.assertNotIn('KlyroChooseShellSheet',S+T)
  self.assertNotIn('shellChooserSourceId',T)
 def test_stale_session_modals_released(self):
  self.assertIn('LaunchedEffect(tabs, sessionSheetId, renameDialogId)',T)
  self.assertIn('if (renameDialogId != null && renameDialogId !in availableIds)',T)
  self.assertIn('if (sessionSheetId != null && sessionSheetId !in availableIds)',T)
if __name__=="__main__":unittest.main()
