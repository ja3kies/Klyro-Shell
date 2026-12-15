package com.oryn.terminal

import org.junit.Assert.assertEquals
import org.junit.Test

class KlyroHomeSetupLabelPolicyTest {
    private fun label(
        installing: Boolean = false,
        verifying: Boolean = false,
        runtime: Boolean = false,
        bootstrap: Boolean = false,
        error: Boolean = false,
        sessions: Boolean = false
    ): KlyroHomeSetupLabel = KlyroHomeSetupLabelPolicy.label(
        installing, verifying, runtime, bootstrap, error, sessions)

    @Test fun anInstalledRuntimeAlwaysOffersVerificationNotReinstallation() {
        assertEquals(KlyroHomeSetupLabel.RECHECK, label(runtime = true, error = true))
        assertEquals(KlyroHomeSetupLabel.VERIFY, label(runtime = true))
        assertEquals(KlyroHomeSetupLabel.RECHECK, label(runtime = true, error = true, sessions = true))
    }

    @Test fun bootstrapAndRuntimeRepairAreExplicitlyDistinct() {
        assertEquals(KlyroHomeSetupLabel.RETRY_PROOT, label(bootstrap = true, error = true))
        assertEquals(KlyroHomeSetupLabel.INSTALL_PROOT, label(bootstrap = true))
    }

    @Test fun defaultSetupIsClearWithoutHidingRecoveryActions() {
        assertEquals(KlyroHomeSetupLabel.SETUP, label())
        assertEquals(KlyroHomeSetupLabel.RETRY_SETUP, label(error = true))
    }

    @Test fun activeSessionsAndOperationsHaveAccuratePriorities() {
        assertEquals(KlyroHomeSetupLabel.BLOCKED_BY_SESSION, label(sessions = true))
        assertEquals(KlyroHomeSetupLabel.INSTALLING, label(installing = true, sessions = true))
        assertEquals(KlyroHomeSetupLabel.VERIFYING, label(verifying = true, sessions = true))
    }
}
