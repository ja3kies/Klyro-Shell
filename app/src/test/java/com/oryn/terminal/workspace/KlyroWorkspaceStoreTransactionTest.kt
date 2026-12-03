package com.oryn.terminal.workspace

import android.content.SharedPreferences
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

    @Test fun delayedLaunchFallsBackWhenItsOriginalWorkspaceWasDeleted() {
        val store = KlyroWorkspaceStore(MemoryPreferences())
        val original = requireNotNull(store.create("Original"))
        val other = requireNotNull(store.create("Other"))
        assertEquals(other, store.activeId)
        assertEquals(original, store.existingOrGeneral(original))

        assertTrue(store.delete(original))
        assertFalse(store.contains(original))
        assertEquals(KlyroWorkspaceCatalog.GENERAL, store.existingOrGeneral(original))
        assertEquals(other, store.existingOrGeneral(other))
    }

    private class MemoryPreferences : SharedPreferences {
        private val values = mutableMapOf<String, Any?>()
        var failCommit = false

        override fun getAll() = values.toMap()
        override fun getString(key: String, defValue: String?) = values[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: MutableSet<String>?) =
            (values[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String, defValue: Int) = values[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long) = values[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float) = values[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean) = values[key] as? Boolean ?: defValue
        override fun contains(key: String) = values.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun edit(): SharedPreferences.Editor = MemoryEditor()

        private inner class MemoryEditor : SharedPreferences.Editor {
            private val updates = mutableMapOf<String, Any?>()
            private var clear = false
            override fun putString(key: String, value: String?) = apply { updates[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { updates[key] = values?.toSet() }
            override fun putInt(key: String, value: Int) = apply { updates[key] = value }
            override fun putLong(key: String, value: Long) = apply { updates[key] = value }
            override fun putFloat(key: String, value: Float) = apply { updates[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { updates[key] = value }
            override fun remove(key: String) = apply { updates[key] = null }
            override fun clear() = apply { clear = true }
            override fun commit(): Boolean {
                if (clear) values.clear()
                updates.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
                return !failCommit
            }
            override fun apply() { commit() }
        }
    }
}
