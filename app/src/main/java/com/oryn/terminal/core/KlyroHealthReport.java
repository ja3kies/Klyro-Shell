package com.oryn.terminal.core;

import java.time.Instant;

/** Local diagnostic facts. Never accepts probe text, filesystem paths or command output. */
public final class KlyroHealthReport {
    private KlyroHealthReport() {}

    public enum Phase {
        MISSING(false), INSPECTION_FAILED(false), INSTALLING(false), CHECKING(false),
        UNCHECKED(true), PROBE_FAILED(true), READY_WITH_WARNINGS(true), READY(true);

        private final boolean canRecheck;
        Phase(boolean canRecheck) { this.canRecheck = canRecheck; }
        public boolean canRecheck() { return canRecheck; }
    }

    /** Snapshot of the last finished probe attempt; no raw stdout or stderr is retained here. */
    public static final class Check {
        public final long completedAtMillis;
        private final boolean complete, ready, bash, uid, apt, pkg, warnings;

        private Check(long completedAtMillis, boolean complete, boolean ready,
                      boolean bash, boolean uid, boolean apt, boolean pkg, boolean warnings) {
            this.completedAtMillis = completedAtMillis;
            this.complete = complete;
            this.ready = ready;
            this.bash = bash;
            this.uid = uid;
            this.apt = apt;
            this.pkg = pkg;
            this.warnings = warnings;
        }

        public static Check completed(long atMillis, boolean ready, boolean bash, boolean uid,
                                      boolean apt, boolean pkg, boolean warnings) {
            return new Check(atMillis, true, ready && bash && uid && apt && pkg, bash, uid, apt, pkg, warnings);
        }

        public static Check failed(long atMillis) {
            return new Check(atMillis, false, false, false, false, false, false, false);
        }
    }

    public static Phase phase(boolean inspected, boolean installed, boolean installing,
                              boolean checking, Check lastCheck) {
        if (installing) return Phase.INSTALLING;
        if (checking) return Phase.CHECKING;
        if (!inspected) return Phase.INSPECTION_FAILED;
        if (!installed) return Phase.MISSING;
        if (lastCheck == null) return Phase.UNCHECKED;
        if (!lastCheck.ready) return Phase.PROBE_FAILED;
        return lastCheck.warnings ? Phase.READY_WITH_WARNINGS : Phase.READY;
    }

    public static String format(
            String version, int androidApi, boolean bootstrap, boolean runtime,
            Phase phase, Check lastCheck, int runningSessions, int projects,
            long usableBytes, boolean lastErrorPresent) {
        StringBuilder report = new StringBuilder("KLYRO HEALTH SNAPSHOT\n");
        report.append("App: ").append(version != null && version.matches("[A-Za-z0-9._+\\-]{1,80}")
                ? version : "UNKNOWN").append('\n');
        report.append("Android API: ").append(androidApi).append('\n');
        report.append("CPU: ARM64 target\n");
        boolean layoutKnown = phase != Phase.INSPECTION_FAILED && phase != Phase.INSTALLING;
        report.append("Private bootstrap: ").append(layoutKnown ? installation(bootstrap) : "UNKNOWN").append('\n');
        report.append("Private runtime layout: ").append(layoutKnown ? installation(runtime) : "UNKNOWN").append('\n');
        report.append("Environment check: ").append(phase.name().replace('_', ' ')).append('\n');
        report.append("Last completed check: ").append(lastCheck == null ? "NONE" :
                Instant.ofEpochMilli(lastCheck.completedAtMillis).toString()).append('\n');
        if (lastCheck != null && lastCheck.complete) {
            report.append("Local probe: Bash ").append(outcome(lastCheck.bash))
                    .append(", UID ").append(outcome(lastCheck.uid))
                    .append(", APT ").append(outcome(lastCheck.apt))
                    .append(", pkg ").append(outcome(lastCheck.pkg)).append('\n');
            report.append("Runtime warnings: ")
                    .append(lastCheck.warnings ? "PRESENT" : "NONE REPORTED").append('\n');
        } else if (lastCheck != null) {
            report.append("Probe results: UNAVAILABLE\n");
        }
        report.append("Running PTY sessions: ").append(Math.max(0, runningSessions)).append('\n');
        report.append("Saved workspaces: ").append(Math.max(0, projects)).append('\n');
        report.append("Private storage available: ");
        if (usableBytes < 0) report.append("UNKNOWN\n");
        else report.append(usableBytes / (1024 * 1024)).append(" MiB\n");
        if (lastErrorPresent) report.append("Last reported error: PRESENT (details hidden)\n");
        report.append("Scope: a local probe does not test network access or running commands.\n");
        return report.toString();
    }

    private static String outcome(boolean passed) { return passed ? "PASS" : "NOT CONFIRMED"; }
    private static String installation(boolean present) { return present ? "INSTALLED" : "MISSING"; }
}
