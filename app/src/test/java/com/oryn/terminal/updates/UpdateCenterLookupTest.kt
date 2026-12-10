package com.oryn.terminal.updates

import org.junit.Assert.*
import org.junit.Test

class UpdateCenterLookupTest {
    private fun build(code: Long) = KlyroUpdateCandidate(
        UpdateChannel.PREVIEW, KlyroVersion(code, "build-$code"), "Fix $code",
        "https://github.com/ja3kies/Klyro-Shell/releases/download/preview-latest/klyro-shell.apk",
        "sha256:" + "a".repeat(64), false, 1000
    )

    @Test fun picksHighestAvailableVersion() {
        val old = UpdateLookup.Available(build(11))
        val latest = UpdateLookup.Available(build(12))
        assertEquals(latest, newestPreview(old, latest))
        assertEquals(latest, newestPreview(latest, old))
        assertEquals(latest, newestPreview(UpdateLookup.NonePublished, latest))
    }

    @Test fun currentRetainsBuildDetails() {
        val current = UpdateLookup.Current(build(20))
        assertEquals(current, newestPreview(current, UpdateLookup.AheadOfChannel(build(19))))
        assertEquals("Fix 20", current.latest.notes)
    }

    @Test fun aheadDoesNotBecomeFalseCurrent() {
        val older = UpdateLookup.AheadOfChannel(build(15))
        val newer = UpdateLookup.AheadOfChannel(build(18))
        assertEquals(newer, newestPreview(older, newer))
        assertEquals(newer, newestPreview(UpdateLookup.NonePublished, newer))
    }

    @Test fun missingNotesDoNotInventMaintenance() {
        assertEquals("Detailed release notes are not available for this build.", previewUserNotes("", ""))
    }
}
