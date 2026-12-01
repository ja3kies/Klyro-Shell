package com.oryn.terminal.plugins

import com.oryn.terminal.ui.KlyroCommandSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class KlyroDevToolsCatalogTest {

    @Test fun allEntriesHaveUniqueIds() {
        val ids = KlyroDevToolsCatalog.all().map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test fun allTemplatesPassSafetyCheck() {
        for (entry in KlyroDevToolsCatalog.all()) {
            assertTrue("Unsafe template: ${entry.template}",
                KlyroDevToolsCatalog.isSafeTemplate(entry.template))
        }
    }

    @Test fun searchFindsKnownCommands() {
        val results = KlyroDevToolsCatalog.search("maintain")
        assertTrue(results.any { it.id == "dev-maintain" })
    }

    @Test fun searchIsCaseInsensitive() {
        val lower = KlyroDevToolsCatalog.search("status")
        val upper = KlyroDevToolsCatalog.search("STATUS")
        assertEquals(lower.map { it.id }, upper.map { it.id })
    }

    @Test fun blankSearchReturnsAll() {
        assertEquals(KlyroDevToolsCatalog.all().size, KlyroDevToolsCatalog.search("").size)
        assertEquals(KlyroDevToolsCatalog.all().size, KlyroDevToolsCatalog.search("  ").size)
    }

    @Test fun oversizedQueryReturnsEmpty() {
        val longQuery = "x".repeat(KlyroCommandSearch.MAX_QUERY_LENGTH + 1)
        assertTrue(KlyroDevToolsCatalog.search(longQuery).isEmpty())
    }

    @Test fun byCategoryGroupsCorrectly() {
        val grouped = KlyroDevToolsCatalog.byCategory()
        assertTrue(grouped.containsKey(KlyroDevToolsCatalog.CATEGORY_MAINTENANCE))
        assertTrue(grouped.containsKey(KlyroDevToolsCatalog.CATEGORY_ALIASES))
        for ((category, entries) in grouped) {
            assertTrue(entries.all { it.category == category })
        }
    }

    @Test fun buildInsertionAppendsArgumentWhenRequired() {
        val entry = KlyroDevToolsCatalog.all().first { it.requiresArgument }
        val withArg = entry.buildInsertion("myproject")
        assertTrue(withArg.startsWith(entry.template))
        assertTrue(withArg.endsWith("myproject"))
    }

    @Test fun buildInsertionIgnoresBlankArgument() {
        val entry = KlyroDevToolsCatalog.all().first { it.requiresArgument }
        assertEquals(entry.template, entry.buildInsertion(""))
        assertEquals(entry.template, entry.buildInsertion("  "))
        assertEquals(entry.template, entry.buildInsertion(null))
    }

    @Test fun buildInsertionRejectsControlCharacters() {
        val entry = KlyroDevToolsCatalog.all().first { it.requiresArgument }
        assertEquals(entry.template, entry.buildInsertion("arg\u0000bad"))
    }

    @Test fun nonArgumentEntryIgnoresBuildArgument() {
        val entry = KlyroDevToolsCatalog.all().first { !it.requiresArgument }
        assertEquals(entry.template, entry.buildInsertion("ignored"))
    }

    @Test fun isSafeTemplateRejectsDangerousInput() {
        assertFalse(KlyroDevToolsCatalog.isSafeTemplate(""))
        assertFalse(KlyroDevToolsCatalog.isSafeTemplate("ls;rm -rf /"))
        assertFalse(KlyroDevToolsCatalog.isSafeTemplate("cmd\nsecond"))
        assertFalse(KlyroDevToolsCatalog.isSafeTemplate("cmd\r"))
        assertFalse(KlyroDevToolsCatalog.isSafeTemplate("\u0000null"))
        assertFalse(KlyroDevToolsCatalog.isSafeTemplate("a".repeat(161)))
    }

    @Test fun isSafeTemplateAcceptsValidCommands() {
        assertTrue(KlyroDevToolsCatalog.isSafeTemplate("dev-maintain"))
        assertTrue(KlyroDevToolsCatalog.isSafeTemplate("git status"))
        assertTrue(KlyroDevToolsCatalog.isSafeTemplate("pkg search test"))
    }

    @Test fun isAvailableChecksBinaryExistence() {
        val root = Files.createTempDirectory("klyro-devtools-test").toFile()
        val binDir = File(root, "bin").apply { mkdirs() }
        try {
            val entry = KlyroDevToolsCatalog.all().first()
            assertFalse(KlyroDevToolsCatalog.isAvailable(entry, listOf(root)))

            val binary = File(binDir, entry.template.split(" ").first())
            binary.createNewFile()
            binary.setExecutable(true)
            assertTrue(KlyroDevToolsCatalog.isAvailable(entry, listOf(root)))
        } finally {
            binDir.deleteRecursively()
            root.deleteRecursively()
        }
    }

    @Test fun toPluginCommandPreservesFields() {
        val entry = KlyroDevToolsCatalog.all().first()
        val cmd = KlyroDevToolsCatalog.toPluginCommand(entry)
        assertEquals(entry.label, cmd.label)
        assertEquals(entry.template, cmd.insert)
        assertEquals(entry.description, cmd.description)
    }

    @Test fun toPluginCommandIncludesArgument() {
        val entry = KlyroDevToolsCatalog.all().first { it.requiresArgument }
        val cmd = KlyroDevToolsCatalog.toPluginCommand(entry, "test-arg")
        assertTrue(cmd.insert.contains("test-arg"))
    }

    @Test fun stateChangingCommandsAreFlagged() {
        val maintain = KlyroDevToolsCatalog.all().first { it.id == "dev-maintain" }
        assertTrue(maintain.stateChanging)
        val doctor = KlyroDevToolsCatalog.all().first { it.id == "dev-doctor" }
        assertFalse(doctor.stateChanging)
    }

    @Test fun allExpectedCommandsArePresent() {
        val expectedIds = listOf(
            "dev-maintain", "dev-update", "dev-doctor", "dev-backup",
            "dev-space", "dev-sync", "dev-projects", "dev-status", "dev-find",
            "pj", "dev", "dev-ai", "oc-project", "oc", "klyro", "noma",
            "oryn", "jdk", "gw", "gs", "gd", "gl", "dev-help"
        )
        val actualIds = KlyroDevToolsCatalog.all().map { it.id }
        for (expected in expectedIds) {
            assertTrue("Missing command: $expected", expected in actualIds)
        }
    }
}
