package com.oryn.terminal.ui
import org.junit.Assert.*
import org.junit.Test

class KlyroPinnedCommandPolicyTest {
    private fun pin(id: String, scope: String?) = KlyroPinnedCommand(id, id, "pwd", scope)
    @Test fun onlyMatchingWorkspaceAndGlobalCommandsAppear() {
        val commands = listOf(pin("g", null), pin("a", "a"), pin("b", "b"))
        assertEquals(listOf("g", "a"), KlyroPinnedCommandPolicy.visible(commands, "a").map { it.id })
        assertEquals(listOf("g"), KlyroPinnedCommandPolicy.visible(commands, "c").map { it.id })
    }
    @Test fun fourVisibleSlotsCannotOverflowThroughGlobalScope() {
        val scoped = (1..4).map { pin("a$it", "a") }
        assertTrue(KlyroPinnedCommandPolicy.fits(scoped + pin("b", "b")))
        assertFalse(KlyroPinnedCommandPolicy.fits(scoped + pin("g", null)))
    }
    @Test fun compoundAndMultilineShellCommandsAreAcceptedButControlsAreNot() {
        assertTrue(KlyroPinnedCommandPolicy.valid("Build", "cd project && ./build.sh\nprintf 'done'"))
        assertFalse(KlyroPinnedCommandPolicy.valid("Bad", "pwd\u001b"))
    }
    @Test fun reorderingPreservesOtherWorkspaceCommands() {
        val commands = listOf(pin("g", null), pin("b", "b"), pin("a", "a"))
        assertEquals(listOf("a", "b", "g"), KlyroPinnedCommandPolicy.move(commands, "a", "a", -1).map { it.id })
    }

    @Test fun duplicateIdsAreRejectedEvenAcrossWorkspaces() {
        assertFalse(KlyroPinnedCommandPolicy.fits(listOf(pin("same", "a"), pin("same", "b"))))
    }
    @Test fun blankIdsAndBlankWorkspaceIdentifiersAreRejected() {
        assertFalse(KlyroPinnedCommandPolicy.fits(listOf(pin("", null))))
        assertFalse(KlyroPinnedCommandPolicy.fits(listOf(pin("a", " "))))
    }
    @Test fun labelsCannotContainControlCharacters() {
        assertFalse(KlyroPinnedCommandPolicy.valid("Build\nNow", "pwd"))
        assertFalse(KlyroPinnedCommandPolicy.valid("Build\u001b", "pwd"))
    }
    @Test fun commandBudgetIsMeasuredInUtf8BytesNotUtf16Units() {
        assertTrue(KlyroPinnedCommandPolicy.valid("Build", "é".repeat(4096)))
        assertFalse(KlyroPinnedCommandPolicy.valid("Build", "é".repeat(4097)))
    }

    @Test fun existingAndNewPinsDefaultToInsertion() {
        val command = pin("a", null)
        assertFalse(command.runImmediately)
        assertTrue(command.copy(runImmediately = true).runImmediately)
        assertFalse(KlyroPinnedCommandPolicy.move(listOf(command), "general", "a", 1).single().runImmediately)
    }

    @Test fun staleEditorCannotOverwriteChangedOrDeletedPin() {
        val original = pin("a", null)
        val edited = original.copy(label = "Edited")
        assertNull(KlyroPinnedCommandPolicy.replace(emptyList(), original, edited))
        assertNull(KlyroPinnedCommandPolicy.replace(listOf(original.copy(runImmediately = true)), original, edited))
        assertEquals(listOf(edited), KlyroPinnedCommandPolicy.replace(listOf(original), original, edited))
    }

    @Test fun replacementMustKeepIdentityAndRespectScopeCapacity() {
        val original = pin("a", "a")
        assertNull(KlyroPinnedCommandPolicy.replace(listOf(original), original, original.copy(id = "b")))
        val full = (1..4).map { pin("b$it", "b") }
        assertNull(KlyroPinnedCommandPolicy.replace(full + original, original, original.copy(workspaceId = null)))
    }

    @Test fun newPinRejectsDuplicateIdentityAndInvalidContent() {
        val original = pin("a", null)
        assertNull(KlyroPinnedCommandPolicy.replace(listOf(original), null, original))
        assertNull(KlyroPinnedCommandPolicy.replace(emptyList(), null, original.copy(command = "")))
        assertEquals(listOf(original), KlyroPinnedCommandPolicy.replace(emptyList(), null, original))
    }

    @Test fun labelLimitCountsUnicodeCodePoints() {
        assertTrue(KlyroPinnedCommandPolicy.valid("😀".repeat(40), "pwd"))
        assertFalse(KlyroPinnedCommandPolicy.valid("😀".repeat(41), "pwd"))
    }

    @Test fun malformedUnicodeCannotSilentlyChangeCommandBytes() {
        assertFalse(KlyroPinnedCommandPolicy.valid("A", "echo \uD800"))
        assertFalse(KlyroPinnedCommandPolicy.valid("\uDFFF", "pwd"))
        assertTrue(KlyroPinnedCommandPolicy.valid("😀".repeat(40), "echo 😀"))
    }

    @Test fun runImmediatelyRejectsMultilineTabbedAndUnsafeUnicode() {
        assertTrue(KlyroPinnedCommandPolicy.canRunImmediately("pwd"))
        assertFalse(KlyroPinnedCommandPolicy.canRunImmediately("echo one\necho two"))
        assertFalse(KlyroPinnedCommandPolicy.canRunImmediately("echo one\recho two"))
        assertFalse(KlyroPinnedCommandPolicy.canRunImmediately("echo a\tb"))
        assertFalse(KlyroPinnedCommandPolicy.canRunImmediately(" pwd"))
        assertFalse(KlyroPinnedCommandPolicy.canRunImmediately("pwd "))
        assertFalse(KlyroPinnedCommandPolicy.canRunImmediately("echo \u202E"))
        assertNull(KlyroPinnedCommandPolicy.replace(emptyList(), null,
            pin("a", null).copy(command = "echo a\necho b", runImmediately = true)))
    }
}
