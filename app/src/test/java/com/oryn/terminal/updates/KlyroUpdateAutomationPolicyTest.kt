package com.oryn.terminal.updates

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroUpdateAutomationPolicyTest {
    @Test fun checksOnlyWhenAppUpdatesIsOpenAndAutomaticChecksAreEnabled() {
        assertTrue(KlyroUpdateAutomationPolicy.shouldCheckPeriodically("updates", true))
        assertFalse(KlyroUpdateAutomationPolicy.shouldCheckPeriodically("updates", false))
        assertFalse(KlyroUpdateAutomationPolicy.shouldCheckPeriodically("appearance", true))
    }

    @Test fun downloadsOnceOnlyForCompletePermittedCandidateWhenIdle() {
        assertTrue(KlyroUpdateAutomationPolicy.shouldDownload(
            automaticDownload = true, candidatePresent = true, candidateChannelPermitted = true,
            candidateComplete = true, alreadyDownloaded = false, checking = false,
            downloading = false, verifying = false, installing = false,
            awaitingInstallerReturn = false, stale = false
        ))
    }

    @Test fun noAutoDownloadWhenDisabledMissingPartialUnpermittedDownloadedBusyOrStale() {
        val ready = mapOf(
            "automaticDownload" to true, "candidatePresent" to true,
            "candidateChannelPermitted" to true, "candidateComplete" to true,
            "alreadyDownloaded" to false, "checking" to false, "downloading" to false,
            "verifying" to false, "installing" to false, "awaitingInstallerReturn" to false,
            "stale" to false
        )
        for (blocked in ready.keys) {
            val values = ready.toMutableMap(); values[blocked] = !(values[blocked] as Boolean)
            // `automaticDownload=false`, `candidatePresent=false`, etc.; inverted ready values block.
            // The `candidateComplete` ready value true inverted false; others ready false inverted true.
            val result = KlyroUpdateAutomationPolicy.shouldDownload(
                automaticDownload = values["automaticDownload"]!!,
                candidatePresent = values["candidatePresent"]!!,
                candidateChannelPermitted = values["candidateChannelPermitted"]!!,
                candidateComplete = values["candidateComplete"]!!,
                alreadyDownloaded = values["alreadyDownloaded"]!!,
                checking = values["checking"]!!, downloading = values["downloading"]!!,
                verifying = values["verifying"]!!, installing = values["installing"]!!,
                awaitingInstallerReturn = values["awaitingInstallerReturn"]!!, stale = values["stale"]!!)
            assertFalse("blocked=$blocked", result)
        }
    }

    @Test fun periodicCheckIntervalIsConservativeAndFinite() {
        assertTrue(KlyroUpdatePolicy.AUTOMATIC_CHECK_INTERVAL_MILLIS >= 60 * 60 * 1000L)
        assertTrue(KlyroUpdatePolicy.AUTOMATIC_CHECK_INTERVAL_MILLIS <= 24 * 60 * 60 * 1000L)
    }
}
