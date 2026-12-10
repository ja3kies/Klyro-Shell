"""Session sheet displays read-only activity and avoids pretending unknown is idle."""
from pathlib import Path
import unittest
P=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/KlyroSessionSheets.kt").read_text()
class SessionActivitySheet(unittest.TestCase):
 def test_status_and_uncertainty_visible_without_touching_pty(self):
  self.assertIn('activityStatus: String? = null',P)
  self.assertIn('activityDetail: String? = null',P)
  self.assertIn('.weight(1f, fill = false)',P)
  self.assertIn('.verticalScroll(rememberScrollState())',P)
  self.assertIn('Text("Done")',P)
  self.assertIn('if (!activityStatus.isNullOrBlank())',P)
  self.assertIn('Text(activityDetail, color = colors.muted',P)
  self.assertNotIn('session.write(',P)
 def test_existing_close_confirmation_preserved(self):
  self.assertIn('closeTargetId by rememberSaveable',P)
  self.assertIn('KlyroCloseSessionDialog(',P)
  D=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal/ui/KlyroCloseSessionDialog.kt").read_text()
  self.assertIn('Stops the shell and its running commands',D)
  self.assertIn('Clears this session’s retained output',D)
  self.assertIn('onClick = onConfirm',D)
  self.assertIn('Text("Keep session")',D)
if __name__=="__main__":unittest.main()
