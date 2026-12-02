"""Cold launcher timing on the disposable Preview emulator, in milliseconds."""
import re
from statistics import median

from run_android_acceptance import APP, command


def total_time(report):
    fields = dict(re.findall(r"^(Status|LaunchState|TotalTime|Activity):\s*([^\n]+)$", report.replace("\r", ""), re.M))
    if (fields.get("Status") != "ok" or fields.get("LaunchState") != "COLD"
            or not fields.get("Activity", "").startswith(APP + "/")
            or not re.fullmatch(r"[1-9][0-9]*", fields.get("TotalTime", ""))):
        raise ValueError(f"Android did not report a successful cold Klyro launch: {str(fields)[:240]}")
    return int(fields["TotalTime"])


def sample_launches():
    if command(["adb", "shell", "getprop", "ro.kernel.qemu"]) != "1":
        raise ValueError("Launch measurement requires a disposable emulator")
    def sample():
        return total_time(command(["adb", "shell", "am", "start", "-W", "-S",
            "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER",
            "-p", APP], timeout=45))
    sample()  # Exclude first-use and upgrade initialization from the steady-state series.
    samples = [sample() for _ in range(5)]
    return {"totalTimeMs": samples, "medianMs": median(samples)}
