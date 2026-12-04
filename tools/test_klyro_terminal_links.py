from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/oryn/terminal/ui"


class TerminalLinkWiring(unittest.TestCase):
    def test_terminal_tap_is_the_only_browser_entry_and_keeps_keyboard_fallback(self):
        client = (UI / "OrynTerminalViewClient.java").read_text()
        tap = client.split("public void onSingleTapUp", 1)[1].split("private boolean openTappedWebLink", 1)[0]
        self.assertIn("openTappedWebLink((TerminalView) view, event)) return;", tap)
        self.assertIn("manager.showSoftInput", tap)
        opener = client.split("private boolean openTappedWebLink", 1)[1].split("@Override", 1)[0]
        self.assertIn("view.getColumnAndRow(event, true)", opener)
        self.assertIn("KlyroTerminalLinks.at(hit.text, hit.offset)", opener)
        for guard in ("isSelectingText()", "SOURCE_MOUSE", "isMouseTrackingActive()", "isAlternateBufferActive()"):
            self.assertLess(opener.index(guard), opener.index("context.startActivity"))
        self.assertIn("Intent.ACTION_VIEW", opener)
        self.assertIn("Intent.CATEGORY_BROWSABLE", opener)
        self.assertEqual(client.count("context.startActivity"), 1)
