"""Verify the shipped Bash assets talk to a bounded, per-session mailbox."""
import os
from pathlib import Path
import tempfile
import time

import pexpect

from fixture import checked_ble

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets/prompt-editor"
EPOCH = "a" * 32
NEXT = "b" * 32
PROMPT = "KLYRO-BOX> "
RC = r'''
PS1='KLYRO-BOX> '
HISTFILE=/dev/null
HISTCONTROL=ignorespace
source "$KLYRO_TEST_ASSETS/mailbox.bash" || return
source "$KLYRO_TEST_ASSETS/editor.bash" || return
__test_dispatch() { printf '%s\n' "$1" >> "$KLYRO_TEST_LOG"; }
blehook PREEXEC+=__test_dispatch
'''


def wait_for(path):
    until = time.monotonic() + 5
    while not path.exists() and time.monotonic() < until:
        time.sleep(.025)
    return path.read_text()


with tempfile.TemporaryDirectory() as temporary:
    directory = Path(temporary)
    rc = directory / "rc"
    rc.write_text(RC)
    log = directory / "dispatch"
    box = directory / "mailbox"
    box.mkdir()
    event = box / "event"

    def snapshot(epoch, revision, items=()):
        staging = box / "new"
        staging.write_text("".join(f"{line}\n" for line in (epoch, revision, *items)))
        staging.replace(box / "snapshot")

    snapshot(EPOCH, 1)
    env = dict(HOME=temporary, PATH=os.environ["PATH"], TERM="xterm-256color", LC_ALL="C",
               USER="klyro-test", KLYRO_BLE_PATH=str(checked_ble()),
               KLYRO_PROMPT_ADMISSION=str(ASSETS / "admission.bash"), KLYRO_TEST_ASSETS=str(ASSETS),
               KLYRO_PROMPT_MAILBOX=str(box), KLYRO_TEST_LOG=str(log))
    with pexpect.spawn("bash", ["--noprofile", "--rcfile", str(rc), "-i"], env=env,
                       encoding="utf-8", timeout=10) as shell:
        shell.expect_exact(PROMPT)
        shell.sendline("false")
        assert wait_for(event) == f"{EPOCH}\n1\nfalse\n"
        event.unlink()
        shell.expect_exact(PROMPT)

        snapshot(EPOCH, 2, ["printf ALPHA"])
        shell.send("printf AL")
        shell.expect_exact("PHA")
        snapshot(NEXT, 3)
        shell.send("\x1b[C")
        time.sleep(.15)
        assert log.read_text().splitlines() == ["false"], "Right unexpectedly submitted a command"
        shell.sendline("")
        shell.expect_exact(PROMPT)
        assert log.read_text().splitlines() == ["false", "printf AL"]
        assert not event.exists(), "A pre-clear command was admitted after invalidation"

        shell.sendline("printf AL")
        assert wait_for(event) == f"{NEXT}\n0\nprintf AL\n"
        event.unlink()
        shell.expect_exact(PROMPT)

        shell.sendline("printf 'Authorization: secret'")
        shell.expect_exact(PROMPT)
        assert not event.exists(), "Sensitive input reached the transport"
        print("PASS: real mailbox event, late snapshot, stale Right rejected, clear epoch respected, secrets excluded.")
