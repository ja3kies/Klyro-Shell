"""Profile launch keeps CLI data out of Bash, and private SSH metadata out of UI auth."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/oryn/terminal"


class SshProfileContract(unittest.TestCase):
    def test_explicit_launch_has_private_argv_and_no_shell_or_shared_storage(self):
        bootstrap = (APP / "termux/TermuxBootstrapInstaller.java").read_text()
        launch = bootstrap.split("String[] buildSshCommand(", 1)[1].split("class SshLaunchUnavailable", 1)[0]
        self.assertIn("isPrivateKey(paths.getHome().toPath(), profile.keyName)", launch)
        self.assertIn("buildCommand(null, OrynPaths.TERMUX_VIRTUAL_HOME, null)", launch)
        self.assertIn('argv.add(OrynPaths.TERMUX_VIRTUAL_PREFIX + "/bin/ssh")', launch)
        self.assertIn("Collections.addAll(argv, profile.arguments(", launch)
        self.assertNotIn('"-c"', launch)
        self.assertIn("return startInteractive(profile.name, client, bootstrap.buildSshCommand(profile)",
                      (APP / "session/TerminalSessionManager.java").read_text())

    def test_persistence_never_connects_and_parameters_are_localized(self):
        view = (APP / "ui/KopaSshProfileSheet.kt").read_text()
        self.assertEqual(view.count("onConnect(selected)"), 1)
        self.assertIn('testTag("ssh-connect")', view)
        self.assertIn("onSuccess = { editingId = null; selectedId = value.id }", view)
        metadata = (APP / "ssh/KopaSshProfileStore.kt").read_text()
        self.assertIn("Context.MODE_PRIVATE", metadata)
        self.assertNotIn("readAllBytes", metadata)
        names = [set(node.attrib["name"] for node in ET.parse(
            ROOT / f"app/src/main/res/{locale}/ssh_profiles.xml"
        ).getroot()) for locale in ("values", "values-fr")]
        self.assertEqual(names[0], names[1])
