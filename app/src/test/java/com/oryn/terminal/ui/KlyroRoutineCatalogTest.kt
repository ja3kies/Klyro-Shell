package com.oryn.terminal.ui

import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class KlyroRoutineCatalogTest {
    @Test fun savedCommandsRoundTripAndCanBeEditedUnderTheirOriginalId() {
        val created = requireNotNull(KlyroRoutineCatalog.save(
            emptyList(), null, " Vérifier ", " git diff -- 'écran.kt'  "
        ))
        val original = created.single()
        assertEquals("Vérifier", original.name)
        assertEquals(" git diff -- 'écran.kt'  ", original.command)
        assertEquals(created, KlyroRoutineCatalog.decode(KlyroRoutineCatalog.encode(created)))

        val edited = requireNotNull(KlyroRoutineCatalog.save(created, original.id, "Review", "git status"))
        assertEquals(original.id, edited.single().id)
        assertEquals("git status", edited.single().command)
    }

    @Test fun routineInsertionCannotCarryControlCharactersOrAnotherLine() {
        listOf("pwd\nls", "pwd\rls", "pwd\t ", "pwd\u001b[31m", "pwd\u2028ls",
            "pwd\u202e", "x".repeat(KlyroRoutineCatalog.MAX_COMMAND + 1)).forEach { invalid ->
            assertNull(KlyroRoutineCatalog.save(emptyList(), null, "Test", invalid))
        }
        assertTrue(KlyroRoutineCatalog.examples.all { KlyroRoutineCatalog.validCommand(it.command) })
    }

    @Test fun duplicateNamesAndStaleEditsDoNotOverwriteSavedRoutines() {
        val saved = requireNotNull(KlyroRoutineCatalog.save(emptyList(), null, "Build", "./gradlew assembleDebug"))
        assertNull(KlyroRoutineCatalog.save(saved, null, " build ", "pwd"))
        assertNull(KlyroRoutineCatalog.save(saved, "deleted", "Other", "pwd"))
        assertEquals("./gradlew assembleDebug", saved.single().command)
    }

    @Test fun corruptOrDuplicateSavedRowsDoNotHideAValidRoutine() {
        val saved = requireNotNull(KlyroRoutineCatalog.save(emptyList(), null, "Review", "git diff --check"))
        val row = KlyroRoutineCatalog.encode(saved).removePrefix("v1\n")
        val invalidUtf8 = Base64.getUrlEncoder().encodeToString(byteArrayOf(0xc3.toByte()))
        val invalid = row.substringBeforeLast('\t') + "\t" + invalidUtf8
        assertEquals(saved, KlyroRoutineCatalog.decode("v1\n$invalid\nmalformed\n$row\n$row"))
        assertTrue(KlyroRoutineCatalog.decode("v2\n$row").isEmpty())
    }

    @Test fun quotaBlocksNewRoutinesButAllowsEditingExistingOnes() {
        var saved = emptyList<KlyroRoutineCatalog.Routine>()
        repeat(KlyroRoutineCatalog.MAX_SAVED) {
            saved = requireNotNull(KlyroRoutineCatalog.save(saved, null, "Routine $it", "pwd"))
        }
        assertNull(KlyroRoutineCatalog.save(saved, null, "Extra", "pwd"))
        assertNotNull(KlyroRoutineCatalog.save(saved, saved.first().id, "Edited", "ls"))
        assertEquals(saved, KlyroRoutineCatalog.decode(KlyroRoutineCatalog.encode(saved)))
    }

    @Test fun workspaceScopeRoundTripsAndSearchDoesNotExposeOtherProjects() {
        val alpha = "51e919e2-4391-49dd-b99b-6ba8f1992cf1"
        val beta = "45f45346-ae24-4795-b8dd-e647c7635d61"
        val shared = requireNotNull(KlyroRoutineCatalog.save(emptyList(), null, "Shared tool", "echo needle"))
        val first = requireNotNull(KlyroRoutineCatalog.save(shared, null, "Alpha tool", "echo needle", alpha))
        val all = requireNotNull(KlyroRoutineCatalog.save(first, null, "Beta tool", "echo needle", beta))
        val decoded = KlyroRoutineCatalog.decode(KlyroRoutineCatalog.encode(all))
        assertEquals(all, decoded)
        assertEquals(listOf("Shared tool", "Alpha tool"),
            KlyroRoutineCatalog.visible(decoded, alpha, false, "NEEDLE").map { it.name })
        assertEquals(shared, KlyroRoutineCatalog.visible(decoded, null, false, "needle"))
        assertEquals(all, KlyroRoutineCatalog.visible(decoded, alpha, true, "needle"))
    }

    @Test fun quotedArgumentsStaySingleShellWords() {
        val argument = "dir's name; \$HOME & **"
        assertEquals("'dir'\"'\"'s name; \$HOME & **'", KlyroRoutineCatalog.quote(argument))
        assertEquals("bash -c 'printf %s \"\$1\"' klyro " + KlyroRoutineCatalog.quote(argument),
            KlyroRoutineCatalog.withArgument("printf %s \"\$1\"", argument))
        assertNull(KlyroRoutineCatalog.withArgument("pwd", "two\nlines"))
    }
}
