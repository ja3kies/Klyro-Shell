import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/oryn/terminal/workspace"


class WorkspaceFocusTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which("javac") and shutil.which("java"), "JDK needed")
    def test_scoped_order_selection_and_legacy_general(self):
        with tempfile.TemporaryDirectory() as out:
            probe = Path(out) / "Probe.java"
            probe.write_text("""
import com.oryn.terminal.workspace.WorkspaceSessionFocus;
import java.util.List;
import java.util.Map;
public class Probe {
    static void same(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual))
            throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        var order = List.of(1L, 3L, 2L, 4L, 5L);
        var map = Map.of(1L, "a", 3L, "b", 2L, "a", 4L, "general");
        var a = WorkspaceSessionFocus.visible(order, map, "a");
        same(List.of(1L, 2L), a);
        same(List.of(3L), WorkspaceSessionFocus.visible(order, map, "b"));
        same(List.of(4L, 5L), WorkspaceSessionFocus.visible(order, map, "general"));
        same(2L, WorkspaceSessionFocus.choose(a, 2L));
        same(1L, WorkspaceSessionFocus.choose(a, 3L));
        same(null, WorkspaceSessionFocus.choose(WorkspaceSessionFocus.visible(order, map, "empty"), 2L));
        same(List.of(1L, 3L, 2L, 4L, 5L), order);
    }
}
""")
            subprocess.run(["javac", "-d", out, str(PACKAGE / "KlyroWorkspaceCatalog.java"),
                            str(PACKAGE / "WorkspaceSessionFocus.java"), str(probe)], check=True)
            subprocess.run(["java", "-cp", out, "Probe"], check=True)

    def test_terminal_uses_scoped_tabs_for_header_and_drawer_but_not_global_workspace_sheet(self):
        pane = (ROOT / "app/src/main/java/com/oryn/terminal/ui/TerminalPane.kt").read_text()
        self.assertIn("val inlineTabs = scopedTabs.take(inlineSessionCount)", pane)
        self.assertIn("val overflowTabs = scopedTabs.drop(inlineSessionCount)", pane)
        self.assertIn("tabs = scopedTabs,", pane.split("KlyroSessionDrawer(", 1)[1])
        self.assertIn("tabs = tabs,", pane.split("if (showWorkspaceSheet)", 1)[1])
        self.assertIn("val canStartSession = tabs.size < 8 && !launchingBash", pane)
