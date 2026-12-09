package com.oryn.terminal.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroDiagnosticAutomationPolicyTest {
    @Test fun checksOnlyWhenDiagnosticsIsOpenAutomaticEnabledAndRecheckAvailable() {
        assertTrue(KlyroDiagnosticAutomationPolicy.shouldCheck("diagnostics", true, true))
        assertFalse(KlyroDiagnosticAutomationPolicy.shouldCheck("diagnostics", true, false))
        assertFalse(KlyroDiagnosticAutomationPolicy.shouldCheck("diagnostics", false, true))
        assertFalse(KlyroDiagnosticAutomationPolicy.shouldCheck("freeze", true, true))
    }

    @Test fun periodicIntervalIsBoundedAndPersistenceKeyIsStable() {
        assertTrue(KlyroDiagnosticAutomationPolicy.CHECK_INTERVAL_MILLIS in 60_000L..3_600_000L)
        assertTrue(KlyroDiagnosticAutomationPolicy.AUTOMATIC_CHECKS_KEY.isNotBlank())
        assertTrue(KlyroDiagnosticAutomationPolicy.PREFERENCES_FILE.isNotBlank())
    }
}
