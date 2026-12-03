package com.oryn.terminal.plugins

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale

class KlyroDevToolsProductionTest {

    @Test fun requiredCommandsArePresentCategorizedAndSafe() {
        val ids = KlyroDevToolsCatalog.all().map { it.id }.toSet()
        val required = listOf(
            "dev-maintain", "dev-update", "dev-doctor", "dev-backup", "dev-space", "dev-sync",
            "dev-projects", "dev-status", "dev-find", "pj", "dev", "dev-ai", "oc-project", "oc",
            "klyro", "noma", "oryn", "jdk", "gw", "gs", "gd", "gl", "dev-help"
        )
        assertTrue(required.toString(), required.all { it in ids })
        KlyroDevToolsCatalog.all().forEach { entry ->
            assertTrue(entry.id, entry.category.isNotBlank())
            assertTrue(entry.id, KlyroDevToolsCatalog.isSafeTemplate(entry.template))
            assertTrue(entry.id, entry.icon.isNotBlank())
            assertTrue(entry.id, entry.description.isNotBlank())
        }
    }

    @Test fun stateChangingOperationsRequireConfirmation() {
        listOf("dev-maintain", "dev-update", "dev-backup", "dev-sync", "jdk", "gw", "pj", "klyro").forEach { id ->
            val entry = KlyroDevToolsCatalog.all().first { it.id == id }
            assertTrue(id, entry.needsConfirmation)
        }
        assertFalse(KlyroDevToolsCatalog.all().first { it.id == "dev-doctor" }.needsConfirmation)
    }

    @Test fun interactiveFzfAndAiCommandsUseTerminalExecution() {
        listOf("dev-find", "pj", "oc-project", "dev-ai", "oc").forEach { id ->
            val entry = KlyroDevToolsCatalog.all().first { it.id == id }
            assertTrue(id, entry.execution == KlyroDevToolExecution.INTERACTIVE)
        }
    }

    @Test fun localizedDescriptionsAndFrenchFallbackWork() {
        val entry = KlyroDevToolsCatalog.all().first { it.id == "dev-doctor" }
        assertEquals(entry.description, entry.descriptionFor(Locale.ENGLISH))
        val french = entry.descriptionFor(Locale.FRENCH)
        assertNotNull(french)
        assertFalse(french == entry.description)
    }

    @Test fun argumentsAreRequiredValidatedAndShellQuoted() {
        val jdk = KlyroDevToolsCatalog.all().first { it.id == "jdk" }
        assertNull(jdk.buildCommand(null))
        assertNull(jdk.buildCommand(""))
        assertNull(jdk.buildCommand("21; rm -rf /"))
        assertNull(jdk.buildCommand("999"))
        assertEquals("jdk '17'", jdk.buildCommand("17"))
        assertEquals("jdk '21'", jdk.buildCommand("21"))

        val gw = KlyroDevToolsCatalog.all().first { it.id == "gw" }
        assertEquals("gw", gw.buildCommand(null))
        assertEquals("gw 'assembleDebug'", gw.buildCommand("assembleDebug"))
        assertEquals("gw ':app:testDebugUnitTest'", gw.buildCommand(":app:testDebugUnitTest"))
        assertNull(gw.buildCommand("task; rm -rf /"))

        val injected = KlyroDevToolEntry("x", "X", "custom", "x", "Custom",
            requiresArgument = true, argumentKind = KlyroDevToolArgumentKind.TEXT)
        assertEquals("custom 'a b'", injected.buildCommand("a b"))
        assertEquals("custom 'it'\\''s'", injected.buildCommand("it's"))
        assertNull(injected.buildCommand("x\nrm"))
        assertEquals("custom 'x; rm -rf /'", injected.buildCommand("x; rm -rf /"))
    }

    @Test fun nonArgumentCommandsIgnoreExtraArguments() {
        val maintain = KlyroDevToolsCatalog.all().first { it.id == "dev-maintain" }
        assertEquals("dev-maintain", maintain.buildCommand("ignored"))
        assertEquals("dev-maintain", maintain.buildInsertion("ignored"))
    }

    @Test fun unsafeTemplatesAreRejected() {
        listOf("", " ", "ls\nrm", "ls\r", "ls;rm -rf /", "ls | sh", "ls && x", "x\$()", "x\$(id)",
            "x`id`", "x > f", "x < f", "x &", "x (", "x)", "x{", "x}", "x'", "x\"", "x\\y",
            "a b;c", "pkg search p;id").forEach { assertFalse(it, KlyroDevToolsCatalog.isSafeTemplate(it)) }
        assertTrue(KlyroDevToolsCatalog.isSafeTemplate("git status"))
        assertTrue(KlyroDevToolsCatalog.isSafeTemplate("git diff --stat"))
        assertTrue(KlyroDevToolsCatalog.isSafeTemplate("pkg search test"))
    }

    @Test fun discoveryReadsOnlyKlyroOwnedRootsAndParsesLiteralProfiles() {
        val root = Files.createTempDirectory("klyro-devtools-discovery").toFile()
        val home = File(root, "home").apply { mkdirs() }
        val bin = File(home, "bin").apply { mkdirs() }
        val dev = File(home, ".config/dev").apply { mkdirs() }
        val outside = File(root, "outside").apply { mkdirs() }
        try {
            val localBin = File(home, ".local/bin").apply { mkdirs() }
            File(localBin, "project-cli").apply { writeText("echo ok"); setExecutable(true) }
            val nested = File(localBin, "nested").apply { mkdir() }
            File(nested, "hidden-cli").apply { writeText("echo no"); setExecutable(true) }
            val script = File(bin, "my-tool").apply {
                writeText("#!/bin/sh\necho ok\n", StandardCharsets.UTF_8); setExecutable(true)
            }
            File(dev, "aliases.zsh").writeText("alias myalias='echo hi'\nmyfunc() { echo hi; }\n", StandardCharsets.UTF_8)
            File(home, ".zshrc").writeText("alias myzsh='echo hi'\n", StandardCharsets.UTF_8)
            File(home, ".bashrc").writeText("alias mybash='echo hi'\nmybashfunc() { echo hi; }\n", StandardCharsets.UTF_8)
            File(outside, "escape").apply { writeText("x", StandardCharsets.UTF_8); setExecutable(true) }
            // Symlink escape must not be followed.
            Files.createSymbolicLink(File(bin, "escape-link").toPath(), outside.toPath())

            val result = KlyroDevToolsDiscovery.discoverKlyroPrivateHome(home, null)
            val names = result.commands.map { it.id }.toSet()
            assertTrue("project-cli" in result.availableCommandNames)
            assertFalse("hidden-cli" in names)
            val cli = result.commands.single { it.id == "project-cli" }
            assertEquals("project-cli", cli.buildCommand())
            assertEquals("project-cli 'My Project'", cli.buildCommand("My Project"))
            assertTrue("my-tool" in names)
            assertTrue("myalias" in names)
            assertTrue("myfunc" in names)
            assertTrue("myzsh" in names)
            assertTrue("mybash" in names)
            assertTrue("mybashfunc" in names)
            assertFalse("escape-link" in names)
            assertTrue("my-tool" in result.availableCommandNames)
            assertTrue(result.warnings.none { it.contains("Termux") })
            assertTrue(script.canExecute())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun discoveryPreservesExecutableAliasAndRejectsLinkedRoots() {
        val root = Files.createTempDirectory("klyro-devtools-boundary").toFile()
        try {
            val home = File(root, "home").apply { mkdirs() }
            val prefix = File(root, "prefix").apply { mkdirs() }
            val bin = File(prefix, "bin").apply { mkdirs() }
            val real = File(bin, "actual-tool").apply { writeText("test"); setExecutable(true) }
            Files.createSymbolicLink(File(bin, "tool-alias").toPath(), real.toPath())
            val outside = File(root, "outside").apply { mkdirs() }
            File(outside, "outside-tool").apply { writeText("test"); setExecutable(true) }
            Files.createSymbolicLink(File(home, "bin").toPath(), outside.toPath())
            val result = KlyroDevToolsDiscovery.discoverKlyroPrivateHome(home, prefix)
            assertTrue("tool-alias" in result.availableCommandNames)
            assertFalse("outside-tool" in result.availableCommandNames)
            assertFalse(result.commands.any { it.id == "outside-tool" })
        } finally {
            // Unlink before deleting the fixture tree.
            Files.deleteIfExists(File(root, "home/bin").toPath())
            root.deleteRecursively()
        }
    }

    @Test fun profileParserIsLiteralAndDoesNotExecute() {
        val text = """
            alias safe='echo ok'
            alias unsafe='rm -rf /'
            foo() { echo hi; }
            function bar { echo hi; }
            function baz() { echo hi; }
            alias 'quoted-name'='x'
        """.trimIndent()
        val names = KlyroDevToolsDiscovery.parseProfile(text)
        assertTrue("safe" in names); assertTrue("unsafe" in names)
        assertTrue("foo" in names); assertTrue("bar" in names); assertTrue("baz" in names)
        // Nothing is sourced; expansions are not evaluated.
        assertFalse(names.any { it.contains("rm") })
    }

    @Test fun availabilityChecksExecutableInsideOwnedRootOnly() {
        val root = Files.createTempDirectory("klyro-devtools-availability").toFile()
        val bin = File(root, "bin").apply { mkdirs() }
        try {
            val entry = KlyroDevToolsCatalog.all().first { it.id == "dev-help" }
            assertFalse(KlyroDevToolsCatalog.isAvailable(entry, listOf(root)))
            val file = File(bin, "dev-help").apply { writeText("#!/bin/sh\n", StandardCharsets.UTF_8); setExecutable(true) }
            assertTrue(KlyroDevToolsCatalog.isAvailable(entry, listOf(root)))
            file.setExecutable(false)
            assertFalse(KlyroDevToolsCatalog.isAvailable(entry, listOf(root)))
            assertTrue(KlyroDevToolsCatalog.isAvailable(entry, listOf(root), setOf("dev-help")))
        } finally { root.deleteRecursively() }
    }

    @Test fun customCollectionImportExportIsStrictAndRoundTrips() {
        val json = """
            {
              "schema":"klyro-devtools-v1",
              "commands":[
                {"id":"my-tool","label":"My tool","template":"my-tool","description":"Custom",
                 "category":"Custom","stateChanging":true,"execution":"CONFIRM_RUN",
                 "localizedDescriptions":{"fr":"Mon outil"}},
                {"id":"arg-tool","label":"Arg","template":"arg-tool","description":"x",
                 "category":"Custom","requiresArgument":true,"argumentKind":"CHOICE",
                 "argumentChoices":["a","b"],"argumentHint":"pick"}
              ]
            }
        """.trimIndent()
        val entries = KlyroDevToolsBridge.parseManifest(json)
        assertEquals(2, entries.size)
        assertEquals(KlyroDevToolExecution.CONFIRM_RUN, entries[0].execution)
        assertEquals("Mon outil", entries[0].descriptionFor(Locale.FRENCH))
        assertEquals(KlyroDevToolArgumentKind.CHOICE, entries[1].argumentKind)
        val exported = KlyroDevToolsBridge.exportManifest(entries)
        assertEquals(entries.map { it.id }, KlyroDevToolsBridge.parseManifest(exported).map { it.id })
    }

    @Test fun importRejectsInvalidDuplicatesAndUnsafeCommands() {
        assertFails { KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[]}""") }
        assertFails { KlyroDevToolsBridge.parseManifest("""{"schema":"nope","commands":[]}""") }
        assertFails { KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[{}]}""") }
        assertFails {
            KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[
                {"id":"x-cmd","label":"X","template":"x-cmd","description":""},
                {"id":"x-cmd","label":"X2","template":"x-cmd2","description":""}]}""")
        }
        assertFails {
            KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[
                {"id":"x-cmd","label":"X","template":"x; rm -rf /","description":""}]}""")
        }
    }

    @Test fun favoritesSupportGlobalAndWorkspaceScopes() {
        var favorites = KlyroDevToolFavorites()
        favorites = favorites.toggle("dev-maintain", KlyroDevToolFavoriteScope.GLOBAL, "ws")
        assertTrue(favorites.isFavorite("dev-maintain", "other"))
        favorites = favorites.toggle("dev-doctor", KlyroDevToolFavoriteScope.WORKSPACE, "ws")
        assertTrue(favorites.isWorkspace("dev-doctor", "ws"))
        assertFalse(favorites.isWorkspace("dev-doctor", "other"))
        assertEquals(setOf("dev-maintain", "dev-doctor"), favorites.visible("ws").toSet())
        assertEquals(setOf("dev-maintain"), favorites.visible("other").toSet())
        favorites = favorites.toggle("dev-doctor", KlyroDevToolFavoriteScope.WORKSPACE, "ws")
        assertFalse(favorites.isWorkspace("dev-doctor", "ws"))
    }

    @Test fun favoritesPersistenceRoundTripAndCorruptDataFailsClosed() {
        val favorites = KlyroDevToolFavorites(
            global = listOf("a", "b"),
            workspace = mapOf("ws" to listOf("c"), "other" to listOf("d"))
        )
        val encoded = KlyroDevToolFavoritesStore.encode(favorites)
        val decoded = KlyroDevToolFavoritesStore.decode(encoded)
        assertEquals(favorites, decoded)
        assertFails { KlyroDevToolFavoritesStore.decode("not json") }
        assertFails { KlyroDevToolFavoritesStore.decode("""{"global":[],"workspace":[]}""") }
    }

    private fun assertFails(block: () -> Unit) {
        try { block(); throw AssertionError("Expected failure") } catch (_: Exception) { /* expected */ }
    }
}
