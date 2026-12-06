"""Research probe for a pinned, opt-in ble.sh editor. Synthetic data only."""
import os
import sys
from pathlib import Path
import tempfile

import pexpect

from fixture import checked_ble

BLE = checked_ble()
ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets/prompt-editor"
RC = r'''
PS1='KLYRO-LIVE> '
HISTFILE=/dev/null
HISTCONTROL=ignorespace
declare -A probe_success=() probe_count=()
__probe_pre() {
  printf '%s\n' "$1" >> "$KLYRO_PROBE_EXEC_LOG"
}
_klyro_prompt_record() {
  local status=$1 command=$2
  probe_count[$command]=$(( ${probe_count[$command]:-0} + 1 ))
  probe_success[$command]=$(( ${probe_success[$command]:-0} + (status == 0) ))
}
_klyro_prompt_suggest() {
  local command score best_score=-1
  for command in "${!probe_count[@]}"; do
    [[ $command == "$1"* && $command != "$1" ]] || continue
    score=$(( ${probe_count[$command]} + ${probe_success[$command]} ))
    if ((score > best_score)); then
      best_score=$score
      candidate=$command
    fi
  done
  [[ -n $candidate ]]
}
source "$KLYRO_PROMPT_EDITOR" || return
blehook PREEXEC+=__probe_pre
'''

with tempfile.TemporaryDirectory() as d:
    rc = Path(d, 'test.bashrc')
    rc.write_text(RC)
    exec_log = Path(d, 'exec.log')
    env = {"HOME": d, "TERM": "xterm-256color", "PATH": os.environ["PATH"],
           "LC_ALL": "C", "USER": "klyro-test", "KLYRO_BLE_PATH": str(BLE), "KLYRO_PROMPT_EDITOR": str(ASSETS / "editor.bash"),
           "KLYRO_PROMPT_ADMISSION": str(ASSETS / "admission.bash"),
           "KLYRO_PROBE_EXEC_LOG": str(exec_log)}
    import re; emitted = lambda value: re.escape(chr(27)+'[?25h')+value+re.escape(chr(27)+'(B'+chr(27)+'[m'+chr(27)+'7')
    with pexpect.spawn("bash", ["--noprofile", "--rcfile", str(rc), "-i"], env=env,
                       encoding="utf-8", timeout=8) as child:
        if os.environ.get('TRACE'): child.logfile_read = sys.stdout
        prompt = 'KLYRO-LIVE> '
        child.expect_exact(prompt)
        for command in ('printf ALPINE', 'printf ALPHA', 'printf ALPHA'):
            child.sendline(command)
            # Ignore readline redisplays and wait for execution output.
            child.expect(emitted('ALP(?:HA|INE)'))
            child.expect_exact(prompt)
        seeded = ['printf ALPINE', 'printf ALPHA', 'printf ALPHA']
        assert exec_log.read_text().splitlines() == seeded
        child.send('printf AL')
        child.expect_exact('PHA')
        child.send('\x1b[C')
        # Candidate displayed and accepted; shell still has not run.
        assert child.expect([emitted('ALPHA'), pexpect.TIMEOUT], timeout=.3) == 1
        assert exec_log.read_text().splitlines() == seeded
        child.sendline('')
        child.expect(emitted('ALPHA'))
        child.expect_exact(prompt)
        child.send('printf AL')
        child.expect_exact('PHA')
        child.sendline('')
        # Bare Enter executes only the literal prefix, not its preview.
        child.expect(emitted('AL'))
        child.expect_exact(prompt)
        # Both tests begin with a real ghost. The left-only control
        # proves that Left really moved rather than only hiding the ghost.
        for move_right, expected in ((False, "AXL"), (True, "ALX")):
            child.send('printf AL')
            child.expect_exact('PHA')
            child.send('\x1b[D')
            if move_right:
                child.send('\x1b[C')
            child.send('X')
            child.sendline('')
            child.expect(emitted(expected))
            child.expect_exact(prompt)
        assert exec_log.read_text().splitlines() == seeded + [
            'printf ALPHA', 'printf AL', 'printf AXL', 'printf ALX',
        ]
        print('PASS: ranked ghost, Right inserts only, Enter is explicit, unaccepted prefix runs literally, and mid-line Right stays native.')
