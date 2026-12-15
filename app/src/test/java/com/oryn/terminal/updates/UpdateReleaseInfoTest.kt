package com.oryn.terminal.updates

import org.junit.Assert.*
import org.junit.Test

class UpdateReleaseInfoTest {
    @Test fun headingsAndTechnicalRowsDoNotMasqueradeAsReleases() {
        val notes = updateHighlights("""
            ## What's new
            - feat(terminal): keep the caret in view — Follow the current command.
            - test(update): add a regression
              Technical description must not leak.
            - fix: [restore the scroll bar](https://example.com)
              Drag to reach the oldest output.
            - perf: shorten startup
            - docs: update release instructions
            Showing 6 of 8 source commits.
        """.trimIndent())
        assertEquals(listOf("Keep the caret in view", "Restore the scroll bar", "Shorten startup"), notes.map { it.title })
        assertEquals(listOf("Follow the current command.", "Drag to reach the oldest output.", null), notes.map { it.description })
        assertEquals(listOf(UpdateNoteKind.FEATURE, UpdateNoteKind.FIX, UpdateNoteKind.PERFORMANCE), notes.map { it.kind })
    }

    @Test fun noNotesDoesNotInventBenefitsAndDupesAreNotShownTwice() {
        assertTrue(updateHighlights("Detailed release notes are not available for this build.").isEmpty())
        assertEquals(1, updateHighlights("- fix: keep shell alive\n- fix: keep shell alive").size)
    }

    @Test fun installReceiptRequiresExactNewInstalledIdentityAndMustNotReplay() {
        val release = UpdateReleaseInfo(UpdateChannel.PREVIEW, "build-20", 20, "Fix")
        assertTrue(completedUpdate(18, release, KlyroVersion(20, "build-20"), 18))
        assertFalse(completedUpdate(0, release, KlyroVersion(20, "build-20"), 0))
        assertFalse(completedUpdate(18, release, KlyroVersion(18, "build-18"), 0))
        assertFalse(completedUpdate(18, release, KlyroVersion(20, "other-20"), 0))
        assertFalse(completedUpdate(18, release, KlyroVersion(21, "build-21"), 0))
        assertFalse(completedUpdate(18, release, KlyroVersion(20, "build-20"), 20))
    }

    @Test fun stableHistoryKeepsTheVerifiedLocalEditionAndDoesNotInventAnInstallCode() {
        val first = UpdateReleaseInfo(UpdateChannel.STABLE, "1.1.0", null, "Notes",
            "2026-11-30T12:00:00Z", "v1.1.0")
        val verified = first.copy(code = 10, notes = "Verified")
        val second = first.copy(name = "1.2.0", date = "2026-12-01T12:00:00Z", tag = "v1.2.0")
        assertEquals(listOf(second, verified), mergeReleaseHistory(listOf(verified), listOf(first, second)))
        assertTrue(isStableHistoryTag("v1.2.0"))
        assertFalse(isStableHistoryTag("preview-latest"))
        assertFalse(isStableHistoryTag("v01.2.0"))
    }
}
