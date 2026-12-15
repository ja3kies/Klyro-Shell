package com.oryn.terminal.ui

import com.oryn.terminal.plugins.InstallableKind
import com.oryn.terminal.plugins.KlyroInstallable
import org.junit.Assert.*
import org.junit.Test

class PackageCatalogSearchTest {
    private val request = PackageCatalogSearch.Request("ripgrep", revision = 1, attempt = 0)
    private val existing = KlyroInstallable("ripgrep", "ripgrep", "", InstallableKind.PACKAGE, "APT")

    @Test fun matchingRowsSurviveRefreshFailureAndRetry() {
        val search = PackageCatalogSearch().succeed(request, listOf(existing))
        val refreshed = request.copy(revision = 2)
        assertEquals(listOf(existing), search.resultsFor(refreshed))
        assertFalse(search.fresh(refreshed))
        assertFalse(search.completed(refreshed))

        val failed = search.fail(refreshed)
        assertEquals(listOf(existing), failed.resultsFor(refreshed))
        assertTrue(failed.completed(refreshed))
        assertTrue(failed.failed(refreshed))

        val retry = refreshed.copy(attempt = 1)
        assertEquals(listOf(existing), failed.resultsFor(retry))
        assertFalse(failed.completed(retry))
        assertTrue(failed.showsRetry(retry))
        assertFalse(failed.showsRetry(retry.copy(query = "python")))
        assertFalse(failed.showsRetry(retry.copy(revision = 3)))
        val retried = failed.succeed(retry, listOf(existing.copy(version = "1.2")))
        assertTrue(retried.fresh(retry))
        assertFalse(retried.failed(retry))
        assertFalse(retried.showsRetry(retry))
        assertEquals("1.2", retried.resultsFor(retry)?.single()?.version)
    }

    @Test fun previousResultsNeverBelongToDifferentQueries() {
        val search = PackageCatalogSearch().succeed(request, listOf(existing))
        val other = request.copy(query = "python")
        assertNull(search.resultsFor(other))
        assertNull(search.fail(other).resultsFor(other))
        assertEquals(listOf(existing), search.fail(other).resultsFor(request))
    }

    @Test fun onlyCompletedSuccessfulEmptyRequestIsEvidenceOfNoMatches() {
        val search = PackageCatalogSearch().succeed(request, emptyList())
        assertEquals(emptyList<KlyroInstallable>(), search.resultsFor(request))
        assertTrue(search.fresh(request))
        assertNull(search.resultsFor(request.copy(revision = 2)))
        assertNull(PackageCatalogSearch().fail(request).resultsFor(request))
    }
}
