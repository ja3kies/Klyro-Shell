"""Optional Clear diagnostics for the disposable emulator. No changes to the APK or acceptance result."""
from contextlib import contextmanager
import json
import subprocess
import time
import uuid


DURATION = 45
LIMIT = 2 * 1024 * 1024
CONFIG = f"""
buffers {{ size_kb: 1024 fill_policy: RING_BUFFER }}
data_sources {{ config {{ name: "linux.ftrace" ftrace_config {{
  ftrace_events: "sched/sched_process_fork"
  ftrace_events: "sched/sched_process_exec"
  ftrace_events: "sched/sched_process_exit"
}} }} }}
duration_ms: {DURATION * 1000}
write_into_file: true
max_file_size_bytes: {LIMIT}
"""


def adb(*args, data=None):
    return subprocess.run(["adb", *args], input=data, capture_output=True, check=True, timeout=8).stdout


def control():
    # The PID printed by this shell is unchanged by its successful exec.
    pid = adb("shell", "echo $$; exec /system/bin/true").strip()
    if not pid.isdigit():
        raise ValueError("known shell exec did not report a PID")
    return int(pid)


@contextmanager
def trace_clear(evidence):
    remote = "/data/misc/perfetto-traces/klyro-clear-" + uuid.uuid4().hex
    report = {"status": "unavailable"}
    started = False
    try:
        try:
            adb("shell", "perfetto", "--background", "--txt", "-c", "-", "-o", remote, data=CONFIG.encode())
            deadline = time.monotonic() + DURATION + 2
            started = True
            report["controlBeforePid"] = control()
        except (OSError, ValueError, subprocess.SubprocessError) as exc:
            report["reason"] = "Could not start tracing or its first control: " + str(exc)[:250]
        try:
            yield
        finally:
            if started and "reason" not in report:
                try:
                    report["controlAfterPid"] = control()
                    time.sleep(max(0, deadline - time.monotonic()))
                    # Bound both the remote trace and the host read, independently.
                    trace = adb("exec-out", "head", "-c", str(LIMIT + 1), remote)
                    if not 0 < len(trace) <= LIMIT:
                        raise ValueError("missing or oversized trace")
                    (evidence / "clear-sched.perfetto-trace").write_bytes(trace)
                    report.update(status="captured-unverified", bytes=len(trace),
                        interpretation="Verify fork, exec of /system/bin/true, and exit for both control PIDs "
                        "in Perfetto before interpreting the trace. Check event loss, time coverage, "
                        "and the launchedPid in the Clear test log. An absent event alone is inconclusive.")
                except (OSError, ValueError, TypeError, subprocess.SubprocessError) as exc:
                    report["reason"] = "Could not capture the scheduling trace: " + str(exc)[:250]
    finally:
        try:
            adb("shell", "rm", "-f", remote)
        except (OSError, subprocess.SubprocessError):
            report["cleanup"] = "Temporary trace removal unconfirmed"
        try:
            (evidence / "clear-sched.json").write_text(json.dumps(report, indent=2) + "\n")
        except OSError as exc:
            print(f"Optional Clear trace report unavailable: {exc}")
