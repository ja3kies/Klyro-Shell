package com.oryn.terminal.plugins

import org.junit.Assert.*
import org.junit.Test

class KlyroCliToolsTest {
    @Test fun curatedToolsAreDistinctFromTheExistingPackagesAndRemainAptEntries() {
        val tools = KlyroCliTools.entries
        assertEquals(25, tools.map { it.id }.toSet().size)
        assertEquals(setOf(5), tools.groupingBy { it.section }.eachCount().values.toSet())
        assertEquals(KlyroCliSection.entries.toSet(), tools.map { it.section }.toSet())
        assertTrue(tools.none { tool -> KlyroInstallableCatalog.featured.any { it.id == tool.id } })
        tools.forEach { tool ->
            val packageEntry = checkNotNull(KlyroInstallableCatalog.knownPackage(tool.id))
            assertEquals(tool.id, KlyroPackageIndexPolicy.packageId(packageEntry.id))
            assertEquals(InstallableKind.PACKAGE, packageEntry.kind)
            assertEquals("Private Termux APT", packageEntry.source)
            assertNull(packageEntry.version)
        }
    }

    @Test fun receiptsOfferOnlyFixedLocalVersionChecksForEveryTool() {
        val safeVersionCheck = Regex("[a-z][a-z0-9-]+ (?:--version|-V|version)")
        KlyroCliTools.entries.forEach { tool ->
            val action = checkNotNull(KlyroPackageInstallReceipt(tool.id, tool.name, "1").nextStep)
            assertEquals(KlyroPackageNextStep.Action.CHECK, action.action)
            assertEquals(tool.checkCommand, action.command)
            assertTrue(tool.id, safeVersionCheck.matches(action.command))
        }
        assertEquals("mlr --version", KlyroCliTools["miller"]?.checkCommand)
        assertEquals("sqlite3 --version", KlyroCliTools["sqlite"]?.checkCommand)
        assertEquals("difft --version", KlyroCliTools["difftastic"]?.checkCommand)
        assertEquals("delta --version", KlyroCliTools["git-delta"]?.checkCommand)
        assertNull(KlyroPackageInstallReceipt("unknown-example", "Unknown", "1").nextStep)
    }

    @Test fun curatedToolSearchHandlesNamesExecutablesAndLocalizedQueries() {
        assertTrue(KlyroCliTools["sqlite"]!!.matches("SQLITE3 locale", "Interroger une base locale."))
        assertTrue(KlyroCliTools["glow"]!!.matches("LIRE Mémo Markdown", "Lire un mémo Markdown."))
        assertTrue(KlyroCliTools["miller"]!!.matches("CSV mlr", "Filtrer des tableaux CSV."))
        assertFalse(KlyroCliTools["miller"]!!.matches("CSV Markdown", "Filtrer des tableaux CSV."))
    }
}
