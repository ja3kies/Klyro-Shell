from pathlib import Path
import unittest
from xml.etree import ElementTree

APP = Path(__file__).resolve().parents[1] / "app/src/main"
SRC = APP / "java/com/oryn/terminal"


class ContextualProgressTests(unittest.TestCase):
    def test_packages_use_bounded_status_stream_and_shared_indicator(self):
        launcher = (SRC / "termux/TermuxBootstrapInstaller.java").read_text()
        installation = launcher.split("case INSTALL:", 1)[1].split("break;", 1)[0]
        self.assertIn("APT::Status-Fd=1", installation)
        self.assertIn("APT::Get::AllowUnauthenticated=false", installation)
        catalog = (SRC / "plugins/KlyroInstallableCatalog.kt").read_text()
        self.assertIn("KlyroPackageProgress.verifying()", catalog)
        self.assertIn("ByteArray(1024)", catalog)
        screen = (SRC / "ui/KlyroInstallablePluginsPage.kt").read_text()
        self.assertIn("KlyroPackageProgress.state.collectAsState()", screen)
        self.assertIn("KlyroWorkProgress(phase", screen)

    def test_unknown_transfer_size_is_not_replaced_by_a_safety_limit(self):
        repo = (SRC / "updates/KlyroUpdateRepository.kt").read_text()
        self.assertIn("onProgress(total, declared.takeIf { it > 0 } ?: -1L)", repo)
        self.assertIn("onVerifying()", repo)
        center = (SRC / "ui/KlyroUpdateCenter.kt").read_text()
        self.assertIn("progress.takeIf { downloading && !verifying }", center)
        self.assertIn("KlyroWorkProgress(status", center)
        self.assertNotIn("?: maxBytes)", repo.split("onProgress(total", 1)[1].split("\n", 1)[0])

    def test_phase_is_announced_not_every_fraction_and_static_motion_is_supported(self):
        ui = (SRC / "ui/KlyroWorkProgress.kt").read_text()
        self.assertIn("liveRegion = LiveRegionMode.Polite", ui)
        self.assertIn("rememberHomeMotionEnabled()", ui)
        self.assertIn("ProgressBarRangeInfo.Indeterminate", ui)
        ids = [{el.attrib["name"] for el in ElementTree.parse(APP / "res" / locale / "work_progress.xml").getroot()}
               for locale in ("values", "values-fr")]
        self.assertEqual(ids[0], ids[1])

    def test_wait_animation_is_delayed_draw_only_and_not_a_second_progress_bar(self):
        ui = (SRC / "ui/KlyroWorkProgress.kt").read_text()
        self.assertIn("LaunchedEffect(Unit)", ui)
        self.assertIn("delay(1_000)", ui)
        self.assertLess(ui.index("delay(1_000)"), ui.index("showActivity.value = true"))
        self.assertIn("if (showActivity.value) WorkActivityDots(colors.muted, motion)", ui)
        self.assertIn("val cycle = if (animate)", ui)
        self.assertIn("cycle?.value", ui.split("Canvas(Modifier", 1)[1])
        self.assertEqual(ui.count("LinearProgressIndicator("), 1)
        self.assertIn("LinearProgressIndicator(progress = { known }", ui)
