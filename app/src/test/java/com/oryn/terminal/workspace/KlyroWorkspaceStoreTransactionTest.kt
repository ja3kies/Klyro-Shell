package com.oryn.terminal.workspace

import com.oryn.terminal.testing.MemoryPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroWorkspaceStoreTransactionTest {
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
