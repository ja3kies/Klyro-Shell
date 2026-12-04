package com.oryn.terminal.plugins

import com.oryn.terminal.plugins.KlyroPackageFailure.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KlyroPackageFailureTest {
    @Test fun distinguishesFailuresThatPreviouslyLookedLikeTheSameGenericError() {
        val failures = mapOf(
            "E: You don't have enough free space in /private/archives/" to Reason.STORAGE,
            "E: Could not get lock /private/dpkg/lock-frontend. It is held by process 1234" to Reason.LOCKED,
            "E: dpkg was interrupted, you must manually run 'dpkg --configure -a'" to Reason.INTERRUPTED,
            "E: Failed to fetch https://example.invalid/deb Hash Sum mismatch" to Reason.TRUST,
            "E: Failed to fetch https://example.invalid/deb  404  Not Found" to Reason.INDEX,
            "E: Failed to fetch https://example.invalid/deb Temporary failure resolving host" to Reason.NETWORK,
            "E: Unable to correct problems, you have held broken packages." to Reason.DEPENDENCIES,
            "dpkg: error processing package openjdk-17 (--configure): post-installation script failed" to Reason.CONFIGURATION,
            "Unrecognized failure while processing openjdk-17" to Reason.UNKNOWN
        )
        for ((log, reason) in failures) {
            val failure = KlyroPackageFailure(KlyroPackageIndexPolicy.Operation.INSTALL,
                KlyroPackageFailure.classify(log), 100)
            assertEquals(reason, failure.reason)
            assertEquals(100, failure.exitCode)
            assertNull(failure.message)
        }
    }

    @Test fun diskFailureTakesPrecedenceOverGenericDpkgFailure() {
        assertEquals(Reason.STORAGE, KlyroPackageFailure.classify(
            "No space left on device\nE: Sub-process /bin/dpkg returned an error code (1)"))
    }
}
