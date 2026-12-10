package com.oryn.terminal.plugins

import org.junit.Assert.*
import org.junit.Test

class KlyroPackageProgressTest {
    @Test fun followsAptDownloadInstallAndVerificationWithoutBleedingPercentAcrossStages() {
        val checking = PackageProgress("OpenJDK 17", PackagePhase.CHECKING)
        val waiting = checking.withStatusLine("dlstatus:1:1.0000:Retrieving file 1 of 34")
        assertEquals(PackagePhase.DOWNLOADING, waiting.phase)
        assertNull(waiting.percent)
        val downloading = waiting.withStatusLine("dlstatus:7:41.7500:Retrieving file 7 of 34")
        assertEquals(41, downloading.percent)
        assertEquals(downloading, downloading.withStatusLine("dlstatus:7:12.0000:Retrying"))
        val installing = downloading.withStatusLine("pmstatus:dpkg-exec:0.0000:Running dpkg")
        assertEquals(PackagePhase.INSTALLING, installing.phase)
        assertNull(installing.percent)
        assertEquals(installing, installing.withStatusLine("dlstatus:1:100.0000:Cached"))
    }

    @Test fun malformedOutputCannotCreateAMeasurementOrChangePhase() {
        val checking = PackageProgress("OpenJDK 17", PackagePhase.CHECKING)
        for (invalid in listOf(
            "Progress: 100%", "dlstatus:1:NaN:untrusted", "dlstatus:1:100.9:untrusted",
            "dlstatus:host:75:url", "pmerror:openjdk-17:40.0:error", "pmstatus::12.0:invalid",
            "pmstatus:openjdk-17:100.0"
        )) assertEquals(checking, checking.withStatusLine(invalid))
        val refresh = PackageProgress(null, PackagePhase.REFRESHING)
        assertEquals(refresh, refresh.withStatusLine("dlstatus:1:75.0:Receiving"))
    }

    @Test fun runningStateIsInMemoryAndCompletionClearsIt() {
        try {
            KlyroPackageProgress.begin("OpenJDK 17", refresh = false)
            assertEquals(PackagePhase.CHECKING, KlyroPackageProgress.state.value?.phase)
            KlyroPackageProgress.statusLine("dlstatus:1:40.0:Downloading")
            assertEquals(40, KlyroPackageProgress.state.value?.percent)
            KlyroPackageProgress.verifying()
            assertEquals(PackagePhase.VERIFYING, KlyroPackageProgress.state.value?.phase)
            assertNull(KlyroPackageProgress.state.value?.percent)
        } finally { KlyroPackageProgress.finish() }
        assertNull(KlyroPackageProgress.state.value)
    }
}
