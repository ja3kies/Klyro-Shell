"""Settings are accessible from Home before Bash startup and share one diagnostic source."""
from pathlib import Path
from tools.klyro_settings_test_sources import read_settings_sources
import unittest
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/oryn/terminal"
M=(ROOT/"MainActivity.kt").read_text()
P=(ROOT/"ui/TerminalPane.kt").read_text()
D=(ROOT/"ui/KlyroHomeDestinations.kt").read_text()
S=read_settings_sources(ROOT/"ui")
class HomeSettingsUX(unittest.TestCase):
 def test_home_has_settings_without_creating_pty(self):
  self.assertIn('"Open Kopa settings"',D)
  self.assertIn('showHomeSettings = true',M)
  self.assertRegex(M, r'if \(showHomeSettings\) \{\s*CompositionLocalProvider\(LocalHomePatternVisibility provides homePatternVisibility\) \{\s*KlyroSettingsSheet\(')
  self.assertIn('onDismiss = { showHomeSettings = false }',M)
  settings=M.split('CompositionLocalProvider(LocalHomePatternVisibility provides homePatternVisibility)',1)[1].split('if (showRepairConfirmation)',1)[0]
  self.assertNotIn('launchBash()',settings)
 def test_font_preferences_are_not_duplicated_in_app_state(self):
  self.assertIn('getSharedPreferences("klyro_terminal_preferences"',M)
  self.assertIn('homeFontPrefs.edit().putString("font_family", homeFontFamily).apply()',M)
  self.assertIn('homeFontPrefs.edit().remove("font_size_sp").apply()',M)
  self.assertIn('LaunchedEffect(showHomeSettings)',M)
 def test_diagnostics_available_from_both_surfaces(self):
  self.assertEqual(1, M.count('val diagnosticReport = remember('))
  self.assertEqual(1, M.count('KlyroHealthReport.format('))
  self.assertIn('withContext(Dispatchers.IO)', M)
  self.assertIn('diagnosticReport = diagnosticReport,',M)
  self.assertIn('Klyro health snapshot',M)
  self.assertIn('Share Klyro report',M)
 def test_verification_button_reflects_running_check(self):
  self.assertIn('healthPhase = healthPhase',M)
  self.assertIn('healthPhase = healthPhase',P)
  self.assertIn('enabled = canRecheck',S)
  self.assertIn('KlyroEnvironmentVerdict(healthPhase, lastEnvironmentCheck)',S)
  self.assertIn('KlyroHealthReport.Phase.CHECKING -> R.string.health_checking',S)
  self.assertIn('runningPtyCount = terminalState.liveSessionCount',M)
  self.assertIn('onRecheck = ::requestEnvironmentRecheck',M)
  self.assertIn('verifyRuntime(prepareProfile = false)',M)
  self.assertIn('if (prepareProfile) TermuxBootstrapInstaller',M)
 def test_existing_terminal_modifier_release_preserved(self):
  self.assertIn('onResetModifiers = viewClient::releaseModifiers',P)
  self.assertIn('onResetModifiers = { viewClient?.releaseModifiers() }',M)
  self.assertIn('val controlActive = viewClient.isControlDown()',P)

 def test_native_input_releases_observable_modifiers(self):
  bridge=(ROOT/'ui/OrynTerminalViewClient.java').read_text()
  self.assertIn('SnapshotIntStateKt.mutableIntStateOf(0)',bridge)
  self.assertIn('public boolean onCodePoint(int codePoint, boolean ctrlDown, TerminalSession session) {',bridge)
  callback=bridge.split('public boolean onCodePoint(',1)[1].split('}',1)[0]
  self.assertIn('releaseModifiers();',callback)
  self.assertIn('return false;',callback)
if __name__=="__main__":unittest.main()
