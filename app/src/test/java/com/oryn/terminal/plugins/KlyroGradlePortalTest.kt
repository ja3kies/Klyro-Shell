package com.oryn.terminal.plugins

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class KlyroGradlePortalTest {
    private fun table(rows: String) = """<table id="search-results" class="table"><tbody>$rows</tbody></table>"""
    private fun row(id: String) = """<tr><td><h3 class="plugin-id"><a href="/plugin/$id">$id</a></h3></td></tr>"""

    @Test fun onlySafeIdsFromPortalResultsAreUsed() {
        val outside = row("wrong.outside")
        val remote = """<h3 class="plugin-id"><a href="https://elsewhere.test/plugin/foo">foo</a></h3>"""
        val altered = """<h3 class="plugin-id"><a href="/plugin/id%2Fbad">bad</a></h3>"""
        assertEquals(listOf("io.github.dev-vikas-soni.viewlint", "com.diffplug.spotless"),
            KlyroGradlePortal.resultIds(outside + table(remote + altered +
                row("io.github.dev-vikas-soni.viewlint") + row("io.github.dev-vikas-soni.viewlint") +
                row("com.diffplug.spotless")) + outside))
        assertEquals("https://plugins.gradle.org/plugin/com.diffplug.spotless",
            KlyroGradlePortal.pluginUrl("com.diffplug.spotless"))
        assertNull(KlyroGradlePortal.pluginUrl("../other"))
    }

    @Test fun distinguishesNoMatchesFromMissingOrChangedMarkup() {
        assertTrue(KlyroGradlePortal.resultIds(table("<em>No plugins found.</em>")).isEmpty())
        assertThrows(IOException::class.java) { KlyroGradlePortal.resultIds("<title>Unavailable</title>") }
        assertThrows(IOException::class.java) { KlyroGradlePortal.resultIds(table("<td>Changed layout</td>")) }
    }

    @Test fun limitsResultsAndEncodesQueriesForTheOfficialHost() {
        assertEquals(10, KlyroGradlePortal.resultIds(table((1..30).joinToString("") { row("id.$it") })).size)
        assertEquals("https://plugins.gradle.org/search?term=lint+%26+android%3Dyes",
            KlyroGradlePortal.searchUrl(" lint & android=yes "))
        assertNull(KlyroGradlePortal.searchUrl("x"))
        assertNull(KlyroGradlePortal.searchUrl("x\ny"))
        assertNull(KlyroGradlePortal.searchUrl("x".repeat(81)))
    }

    @Test fun copiedDeclarationsContainTheExactPinnedCoordinates() {
        val featured = KlyroGradlePortal.Featured.VIEWLINT
        assertEquals("id(\"io.github.dev-vikas-soni.viewlint\") version \"2.0.0\"", featured.declaration(false))
        assertEquals("id 'io.github.dev-vikas-soni.viewlint' version '2.0.0'", featured.declaration(true))
    }
}
