package com.oryn.terminal.workspace

import org.junit.Assert.*
import org.junit.Test

class WorkspaceSessionBatchTest {
    private val current = linkedMapOf(1L to "general", 2L to "work",
        3L to "general", 4L to "work", 5L to "general")

    @Test fun reorderChangesOnlyWorkspaceSlots() {
        assertEquals(listOf(5L, 2L, 1L, 4L, 3L),
            WorkspaceSessionBatch.order(current, "general", listOf(5L, 1L, 3L)))
    }

    @Test fun reorderRejectsDuplicatesMovedTabsAndStaleMembership() {
        for (request in listOf(listOf(1L, 1L, 5L), listOf(1L, 3L, 2L), listOf(1L, 3L), emptyList())) {
            assertNull(WorkspaceSessionBatch.order(current, "general", request))
        }
        assertNull(WorkspaceSessionBatch.order(current + (6L to "general"), "general", listOf(1L, 3L, 5L)))
    }

    @Test fun closeAcceptsSubsetButNeverExpandsOrSwitchesWorkspaces() {
        assertTrue(WorkspaceSessionBatch.canClose(current + (6L to "general"), "general", listOf(1L, 3L, 5L)))
        assertFalse(WorkspaceSessionBatch.canClose(current + (3L to "work"), "general", listOf(1L, 3L)))
        assertFalse(WorkspaceSessionBatch.canClose(current - 3L, "general", listOf(1L, 3L)))
        assertFalse(WorkspaceSessionBatch.canClose(current, "general", listOf(1L, 1L)))
        assertFalse(WorkspaceSessionBatch.canClose(current, "general", emptyList()))
    }

    @Test fun fallbackSkipsAllSelectedTabsAndKeepsCurrentIfNotClosingIt() {
        val ids = current.keys.toList()
        assertEquals(4L, WorkspaceSessionBatch.replacement(ids, 3L, setOf(1L, 3L, 5L)))
        assertEquals(4L, WorkspaceSessionBatch.replacement(ids, 5L, setOf(1L, 3L, 5L)))
        assertEquals(2L, WorkspaceSessionBatch.replacement(ids, 2L, setOf(1L, 3L, 5L)))
        assertNull(WorkspaceSessionBatch.replacement(ids, 3L, ids.toSet()))
    }
}
