"""Shared UX contracts: accessible controls, recoverable errors and consistent Settings back."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal"
C=(ROOT/"ui/KlyroUiComponents.kt").read_text()
S=read_settings_sources(ROOT/"ui")
M=(ROOT/"MainActivity.kt").read_text()
class SharedUXClosure(unittest.TestCase):
 def test_large_text_sheet_title_does_not_force_single_line(self):
  self.assertIn('maxLines = 2, overflow = TextOverflow.Ellipsis',C)
 def test_disabled_shared_controls_really_disable_and_explain(self):
  self.assertIn('enabled = enabled,\n        onClick = onClick',C)
  self.assertIn('if (!enabled) stateDescription = "Unavailable"',C)
  self.assertIn('val ink = if (!enabled) colors.muted',C)
 def test_notices_and_empty_states_are_reusable(self):
  self.assertIn('internal fun KlyroInlineNotice(',C)
  self.assertIn('internal fun KlyroEmptyState(',C)
  self.assertIn('liveRegion = LiveRegionMode.Polite',C)
 def test_settings_back_and_close_have_distinct_purpose(self):
  self.assertIn('onClick = ::navigateBack',S)
  self.assertIn('Text(stringResource(R.string.settings_sheet_close))',S)
  self.assertIn('cannotOpenPermissions -> cannotOpenPermissions = false',S)
  self.assertIn('onDismissRequest = onDismiss, dismissEnabled = canDismissSheet',S)
 def test_privacy_permissions_error_is_actionable(self):
  self.assertIn('KlyroInlineNotice(',S)
  self.assertIn('stringResource(R.string.settings_privacy_android_unavailable)',S)
  self.assertIn('onDismissPermissionsNotice()',S)
  self.assertIn('onDismissPermissionsNotice = { cannotOpenPermissions = false }',S)
 def test_home_avoids_nonessential_privacy_slogan(self):
  self.assertNotIn('Private shell · Local workspace · No cloud account required',M)
  self.assertNotIn('Your own space.',M)
if __name__=="__main__":unittest.main()
