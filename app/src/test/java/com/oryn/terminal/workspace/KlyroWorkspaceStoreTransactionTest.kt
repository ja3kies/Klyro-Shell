package com.oryn.terminal.workspace

import com.oryn.terminal.testing.MemoryPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroWorkspaceStoreTransactionTest {
    @Test fun traversalInPersistedFolderCannotReachTheWorkspaceSheetOrBeOverwritten() {
        val prefs = MemoryPreferences()
        val original = KlyroWorkspaceStore(prefs)
        val project = requireNotNull(original.create("Firmware"))
        prefs.edit().putString("directory:$project", "../another-workspace").commit()
        val before = prefs.all

        val reopened = KlyroWorkspaceStore(prefs)
        assertTrue(reopened.readFailed)
        assertTrue(reopened.entries.none { it.startDirectory == "../another-workspace" })
        assertFalse(reopened.setStartDirectory(project, ""))
        assertNull(reopened.create("Logs"))
        assertEquals(before, prefs.all)
    }

    @Test fun unrecognizedOrOversizedCatalogCannotBeOverwritten() {
        listOf("v2\nreserved-format", "v1\n" + "x".repeat(16 * 1024)).forEach { records ->
            val prefs = MemoryPreferences()
            prefs.edit().putString("records", records).putString("active", "future-id").commit()
            val store = KlyroWorkspaceStore(prefs)
            assertNull(store.create("New workspace"))
            assertTrue(store.readFailed)
            assertEquals(records, prefs.getString("records", null))
            assertEquals("future-id", prefs.getString("active", null))
        }
    }

    @Test fun staleWindowCannotEraseAnotherWorkspaceAndCanRetry() {
        val prefs = MemoryPreferences()
        val first = KlyroWorkspaceStore(prefs)
        val second = KlyroWorkspaceStore(prefs)
        val savedId = requireNotNull(first.create("Firmware"))
        assertNull(second.create("Logs"))
        assertEquals(savedId, second.activeId)
        assertTrue(second.writeFailed)
        assertTrue(second.create("Logs") != null)
        assertEquals(listOf("General", "Firmware", "Logs"), KlyroWorkspaceStore(prefs).entries.map { it.name })
    }

    @Test fun failedMutationsDoNotChangeVisibleWorkspaceSnapshot() {
        val prefs = MemoryPreferences()
        val emptyStore = KlyroWorkspaceStore(prefs)

        prefs.failCommit = true
        assertNull(emptyStore.create("Not saved"))
        assertEquals(listOf("General"), emptyStore.entries.map { it.name })
        assertEquals(KlyroWorkspaceCatalog.GENERAL, emptyStore.activeId)
        assertTrue(emptyStore.writeFailed)

        prefs.failCommit = false
        val seed = KlyroWorkspaceCatalog()
        val projectId = seed.create("Project")
        prefs.edit().putString("records", seed.encode()).putString("active", seed.activeId()).commit()
        prefs.failCommit = true
        val store = KlyroWorkspaceStore(prefs)
        val expectedNames = listOf("General", "Project")

        assertFalse(store.rename(projectId, "Renamed"))
        assertEquals(expectedNames, store.entries.map { it.name })
        assertEquals(projectId, store.activeId)
        assertEquals(seed.encode(), prefs.getString("records", null))
        assertEquals(seed.activeId(), prefs.getString("active", null))

        assertFalse(store.delete(projectId))
        assertEquals(expectedNames, store.entries.map { it.name })
        assertEquals(projectId, store.activeId)
        assertEquals(seed.encode(), prefs.getString("records", null))
        assertEquals(seed.activeId(), prefs.getString("active", null))

        assertFalse(store.select(KlyroWorkspaceCatalog.GENERAL))
        assertEquals(expectedNames, store.entries.map { it.name })
        assertEquals(projectId, store.activeId)
        assertEquals(seed.encode(), prefs.getString("records", null))
        assertEquals(seed.activeId(), prefs.getString("active", null))
    }
}
