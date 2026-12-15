"""Run the actual Java-generated terminal helper, not a second implementation."""

from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/oryn/terminal/termux"


@unittest.skipUnless(all(shutil.which(x) for x in ("javac", "java", "bash", "awk", "head")), "shell and JDK required")
class KlyroChartTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.temp.cleanup)
        cls.root = Path(cls.temp.name)
        main = cls.root / "ChartFixture.java"
        main.write_text("""
import com.oryn.terminal.termux.KlyroChart;
import java.io.File;
public class ChartFixture {
    public static void main(String[] args) {
        if (args.length == 0) System.out.print(KlyroChart.helperScript());
        else KlyroChart.installHelper(new File(args[0]));
    }
}
""", encoding="utf-8")
        subprocess.run(["javac", "--release", "17", "-d", str(cls.root), str(main),
                        str(PACKAGE / "KlyroChart.java"), str(PACKAGE / "KlyroShellHelperInstaller.java")],
                       check=True, timeout=25)
        cls.java = ["java", "-cp", str(cls.root), "ChartFixture"]
        cls.script = cls.root / "chart.sh"
        cls.script.write_bytes(subprocess.check_output(cls.java, timeout=10))
        subprocess.run(["bash", "-n", str(cls.script)], check=True, timeout=10)

    def call_chart(self, *args, data=""):
        return subprocess.run(["bash", str(self.script), *args], input=data, text=True,
                              capture_output=True, timeout=10)

    def test_braille_uses_consistent_top_and_bottom_dots_and_real_range(self):
        r = self.call_chart(data="0\n1\n")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual(r.stdout.splitlines(), ["⠈", "", "", "", "⡀", "samples: 2 | min: 0 | max: 1"])

    def test_ascii_works_on_a_narrow_font_and_accounts_for_all_samples(self):
        r = self.call_chart("--ascii", "--width", "8", data="\n".join(map(str, range(256))))
        self.assertEqual(r.returncode, 0, r.stderr)
        lines = r.stdout.splitlines()
        self.assertEqual(lines[-1], "samples: 256 | min: 0 | max: 255")
        self.assertTrue(all(set(line) <= {" ", "*"} and len(line) <= 8 for line in lines[:-1]))

    def test_non_numeric_input_oversize_or_bad_width_never_prints_a_chart(self):
        for args, data in [((), "1\n\x1b[31m"), ((), "1 " * 257), ((), " " * 8194), ((), "1e90"),
                           (("--width", "200"), "1"), ((), "")]:
            with self.subTest(data=data[:16], args=args, size=len(data)):
                r = self.call_chart(*args, data=data)
                self.assertEqual(r.returncode, 2)
                self.assertEqual(r.stdout, "")

    def test_same_value_series_and_demo_have_honest_numeric_summary(self):
        constant = self.call_chart(data="-.25 -0.25")
        self.assertEqual(constant.returncode, 0, constant.stderr)
        self.assertIn("samples: 2 | min: -0.25 | max: -0.25", constant.stdout)
        demo = self.call_chart("--demo")
        self.assertEqual(demo.returncode, 0, demo.stderr)
        self.assertIn("samples: 19 | min: 0 | max: 16", demo.stdout)

    def test_installs_only_when_dependencies_exist_and_leaves_existing_files(self):
        with tempfile.TemporaryDirectory() as d:
            prefix = Path(d)
            bin_dir = prefix / "bin"
            bin_dir.mkdir()
            target = bin_dir / "klyro-chart"
            subprocess.run(self.java + [d], check=True, timeout=10)
            self.assertFalse(target.exists())
            for utility in ("awk", "head"):
                (bin_dir / utility).symlink_to(shutil.which(utility))
            subprocess.run(self.java + [d], check=True, timeout=10)
            self.assertEqual(target.read_bytes(), self.script.read_bytes())
            self.assertTrue(target.stat().st_mode & 0o100)
            target.write_text("# user-owned chart\n")
            subprocess.run(self.java + [d], check=True, timeout=10)
            self.assertEqual(target.read_text(), "# user-owned chart\n")
            target.unlink()
            target.symlink_to(bin_dir / "awk")
            subprocess.run(self.java + [d], check=True, timeout=10)
            self.assertTrue(target.is_symlink())


if __name__ == "__main__":
    unittest.main()
