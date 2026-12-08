package com.oryn.terminal.core;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.oryn.terminal.core.KlyroHealthReport.Phase.*;

public class KlyroHealthReportTest {
    @Test public void showsDistinctReadinessStatesAndOnlyEnablesChecksWhenTheyCanRun() {
        assertSame(INSPECTION_FAILED, KlyroHealthReport.phase(false, false, false, false, null));
        assertSame(MISSING, KlyroHealthReport.phase(true, false, false, false, null));
        assertSame(UNCHECKED, KlyroHealthReport.phase(true, true, false, false, null));
        assertSame(INSTALLING, KlyroHealthReport.phase(true, true, true, false, null));
        assertSame(CHECKING, KlyroHealthReport.phase(true, true, false, true, null));
        assertFalse(MISSING.canRecheck());
        assertFalse(INSPECTION_FAILED.canRecheck());
        assertFalse(INSTALLING.canRecheck());
        assertFalse(CHECKING.canRecheck());
        assertTrue(UNCHECKED.canRecheck());
        assertTrue(PROBE_FAILED.canRecheck());
    }

    @Test public void reportsWhatActuallyCompletedWithoutEchoingProbeDetails() {
        var check = KlyroHealthReport.Check.completed(1000L, false, true, false, false, false, false);
        var phase = KlyroHealthReport.phase(true, true, false, false, check);
        assertSame(PROBE_FAILED, phase);
        String report = report(true, true, phase, check, 16777216L, true);
        assertTrue(report.contains("Environment check: PROBE FAILED"));
        assertTrue(report.contains("1970-01-01T00:00:01Z"));
        assertTrue(report.contains("Local probe: Bash PASS, UID NOT CONFIRMED, APT NOT CONFIRMED, pkg NOT CONFIRMED"));
        assertTrue(report.contains("Private storage available: 16 MiB"));
        assertTrue(report.contains("Running PTY sessions: 2"));
        assertTrue(report.contains("Saved workspaces: 3"));
        assertTrue(report.contains("details hidden"));
    }

    @Test public void missingMeasurementsCannotBeMistakenForZeroOrSuccessfulProbes() {
        String report = report(false, false, INSPECTION_FAILED, null, -1L, false);
        assertTrue(report.contains("Private bootstrap: UNKNOWN"));
        assertTrue(report.contains("Private runtime layout: UNKNOWN"));
        assertTrue(report.contains("Private storage available: UNKNOWN"));
        assertTrue(report.contains("Last completed check: NONE"));
        assertFalse(report.contains("Local probe"));
        assertFalse(report.contains("0 MiB"));
        assertFalse(KlyroHealthReport.format("v1\nToken: private", 37, true, true,
                UNCHECKED, null, 0, 0, 0, false).contains("private"));
    }

    @Test public void incompleteAttemptHasNoFabricatedChecksAndKeepsItsCompletionTime() {
        var check = KlyroHealthReport.Check.failed(2000L);
        assertSame(PROBE_FAILED, KlyroHealthReport.phase(true, true, false, false, check));
        String report = report(true, true, PROBE_FAILED, check, 1, true);
        assertTrue(report.contains("1970-01-01T00:00:02Z"));
        assertTrue(report.contains("Probe results: UNAVAILABLE"));
    }

    private String report(boolean bootstrap, boolean runtime, KlyroHealthReport.Phase phase,
                          KlyroHealthReport.Check check, long space, boolean hasError) {
        return KlyroHealthReport.format("0.4.5-dev", 37, bootstrap, runtime,
                phase, check, 2, 3, space, hasError);
    }
}
