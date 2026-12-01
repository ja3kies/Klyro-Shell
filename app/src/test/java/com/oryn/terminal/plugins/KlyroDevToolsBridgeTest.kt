package com.oryn.terminal.plugins

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroDevToolsBridgeTest {

    private val validManifest = """
        {
            "schema": "klyro-devtools-v1",
            "commands": [
                {
                    "id": "dev-test",
                    "label": "Test command",
                    "template": "dev-test",
                    "description": "A test command",
                    "category": "Testing",
                    "requiresArgument": false,
                    "argumentHint": "",
                    "stateChanging": false,
                    "icon": "terminal"
                },
                {
                    "id": "dev-maintain-custom",
                    "label": "Custom maintain",
                    "template": "dev-maintain-custom",
                    "description": "Custom maintenance",
                    "category": "Maintenance",
                    "requiresArgument": true,
                    "argumentHint": "target",
                    "stateChanging": true,
                    "icon": "wrench"
                }
            ]
        }
    """.trimIndent()

    @Test fun parseValidManifestReturnsEntries() {
        val entries = KlyroDevToolsBridge.parseManifest(validManifest)
        assertEquals(2, entries.size)
        assertEquals("dev-test", entries[0].id)
        assertEquals("Testing", entries[0].category)
        assertFalse(entries[0].stateChanging)
        assertEquals("dev-maintain-custom", entries[1].id)
        assertTrue(entries[1].requiresArgument)
        assertTrue(entries[1].stateChanging)
    }

    @Test(expected = Exception::class)
    fun rejectWrongSchema() {
        KlyroDevToolsBridge.parseManifest("""{"schema":"wrong","commands":[]}""")
    }

    @Test(expected = Exception::class)
    fun rejectMissingCommandsArray() {
        KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1"}""")
    }

    @Test(expected = Exception::class)
    fun rejectEmptyCommands() {
        KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[]}""")
    }

    @Test fun skipInvalidEntriesWithoutFailing() {
        val json = """
            {
                "schema": "klyro-devtools-v1",
                "commands": [
                    {"id": "valid-cmd", "label": "Valid", "template": "valid-cmd", "description": "OK", "category": "Test"},
                    {"id": "", "label": "No ID", "template": "x", "description": "skip"},
                    {"id": "bad-template", "label": "Bad", "template": "ls\nrm", "description": "skip"},
                    {"id": "control-char", "label": "Bad\u0000Label", "template": "ok", "description": "skip"}
                ]
            }
        """.trimIndent()
        val entries = KlyroDevToolsBridge.parseManifest(json)
        assertEquals(1, entries.size)
        assertEquals("valid-cmd", entries[0].id)
    }

    @Test fun deduplicateByIdKeepsFirst() {
        val json = """
            {
                "schema": "klyro-devtools-v1",
                "commands": [
                    {"id": "dup-cmd", "label": "First", "template": "dup-cmd", "description": "first"},
                    {"id": "dup-cmd", "label": "Second", "template": "dup-cmd-2", "description": "second"}
                ]
            }
        """.trimIndent()
        val entries = KlyroDevToolsBridge.parseManifest(json)
        assertEquals(1, entries.size)
        assertEquals("First", entries[0].label)
    }

    @Test(expected = Exception::class)
    fun rejectOversizedManifest() {
        val tooMany = (1..65).map { i ->
            """{"id":"cmd-$i","label":"Cmd $i","template":"cmd$i","description":"desc"}"""
        }.joinToString(",")
        KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[$tooMany]}""")
    }

    @Test fun toPluginRecordConvertsCorrectly() {
        val entries = KlyroDevToolsBridge.parseManifest(validManifest)
        val record = KlyroDevToolsBridge.toPluginRecord(entries, "test.pack")
        assertEquals("test.pack", record.id)
        assertEquals("Developer Tools", record.name)
        assertEquals(2, record.commands.size)
        assertEquals("Test command", record.commands[0].label)
        assertEquals("dev-test", record.commands[0].insert)
        assertTrue(record.enabled)
        assertEquals("local", record.source)
    }

    @Test fun toPluginRecordSanitizesInvalidPackId() {
        val entries = KlyroDevToolsBridge.parseManifest(validManifest)
        val record = KlyroDevToolsBridge.toPluginRecord(entries, "INVALID ID!")
        assertEquals("devtools.imported", record.id)
    }

    @Test fun exportManifestRoundTrips() {
        val entries = KlyroDevToolsBridge.parseManifest(validManifest)
        val exported = KlyroDevToolsBridge.exportManifest(entries)
        assertTrue(exported.contains("klyro-devtools-v1"))
        assertTrue(exported.contains("dev-test"))
        assertTrue(exported.contains("dev-maintain-custom"))

        val reimported = KlyroDevToolsBridge.parseManifest(exported)
        assertEquals(entries.size, reimported.size)
        assertEquals(entries.map { it.id }, reimported.map { it.id })
    }

    @Test fun exportManifestRespectsLimit() {
        val many = (1..70).map { i ->
            KlyroDevToolEntry("cmd-$i", "Cmd $i", "cmd$i", "desc", "Test")
        }
        val exported = KlyroDevToolsBridge.exportManifest(many)
        val reimported = KlyroDevToolsBridge.parseManifest(
            """{"schema":"klyro-devtools-v1","commands":${
                exported.substringAfter("\"commands\":").substringBeforeLast("}")
            }}"""
        )
        assertTrue(reimported.size <= KlyroDevToolsBridge.MAX_EXPORT_ENTRIES)
    }

    @Test fun detectAvailableFiltersByPrefixes() {
        val root = java.nio.file.Files.createTempDirectory("klyro-bridge-test").toFile()
        val binDir = java.io.File(root, "bin").apply { mkdirs() }
        try {
            val binary = java.io.File(binDir, "dev-help")
            binary.createNewFile()
            binary.setExecutable(true)

            val available = KlyroDevToolsBridge.detectAvailable(listOf(root))
            assertTrue(available.any { it.id == "dev-help" })
            assertFalse(available.any { it.id == "dev-maintain" })
        } finally {
            binDir.deleteRecursively()
            root.deleteRecursively()
        }
    }

    @Test fun pluginRecordTemplatesPassDevToolsSafetyCheck() {
        val entries = KlyroDevToolsBridge.parseManifest(validManifest)
        for (entry in entries) {
            assertTrue("Template failed isSafeTemplate: ${entry.template}",
                KlyroDevToolsCatalog.isSafeTemplate(entry.template))
        }
    }
}
