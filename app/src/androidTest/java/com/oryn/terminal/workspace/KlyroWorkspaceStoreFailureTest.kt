package com.oryn.terminal.workspace

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KlyroWorkspaceStoreFailureTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun failedMutationsDoNotChangeVisibleWorkspaceSnapshot() {
        val backing = ui.activity.getSharedPreferences("workspace-write-failure", Context.MODE_PRIVATE)
        backing.edit().clear().commit()
        val failing = failCommits(backing)
        val emptyStore = KlyroWorkspaceStore(failing)

        assertNull(emptyStore.create("Not saved"))
        assertEquals(listOf("General"), emptyStore.entries.map { it.name })
        assertEquals(KlyroWorkspaceCatalog.GENERAL, emptyStore.activeId)
        assertTrue(emptyStore.writeFailed)

        val seed = KlyroWorkspaceCatalog()
        val projectId = seed.create("Project")
        assertTrue(backing.edit().putString("records", seed.encode())
            .putString("active", seed.activeId()).commit())
        val store = KlyroWorkspaceStore(failing)
        val expectedNames = listOf("General", "Project")

        assertFalse(store.rename(projectId, "Renamed"))
        assertEquals(expectedNames, store.entries.map { it.name })
        assertEquals(projectId, store.activeId)
        assertEquals(seed.encode(), backing.getString("records", null))
        assertEquals(seed.activeId(), backing.getString("active", null))

        assertFalse(store.delete(projectId))
        assertEquals(expectedNames, store.entries.map { it.name })
        assertEquals(projectId, store.activeId)
        assertEquals(seed.encode(), backing.getString("records", null))
        assertEquals(seed.activeId(), backing.getString("active", null))

        assertFalse(store.select(KlyroWorkspaceCatalog.GENERAL))
        assertEquals(expectedNames, store.entries.map { it.name })
        assertEquals(projectId, store.activeId)
    }

    private fun failCommits(delegate: SharedPreferences): SharedPreferences =
        object : SharedPreferences by delegate {
            override fun edit(): SharedPreferences.Editor {
                val editor = delegate.edit()
                return object : SharedPreferences.Editor by editor {
                    override fun commit(): Boolean {
                        editor.commit()
                        return false
                    }
                }
            }
        }
}
