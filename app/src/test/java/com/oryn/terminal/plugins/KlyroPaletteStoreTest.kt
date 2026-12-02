package com.oryn.terminal.plugins

import com.oryn.terminal.testing.MemoryPreferences
import org.junit.Assert.*
import org.junit.Test

class KlyroPaletteStoreTest {
    @Test fun paletteLoadsOnFirstUse() {
        val store = KlyroDevToolsStore(MemoryPreferences())
        assertFalse(store.readFailed)
        assertTrue(store.allEntries().isNotEmpty())
    }

    @Test fun paletteLoadsPreviouslySavedFavorites() {
        val prefs = MemoryPreferences()
        prefs.edit().putString("favorites_v1", """{"global":["inspect"],"workspace":{}}""").commit()
        val favorites = KlyroDevToolFavoritesStore(prefs)
        assertFalse(favorites.readFailed)
        assertTrue(favorites.favorites.isGlobal("inspect"))
    }

    @Test fun damagedCustomCommandsArePreservedUntilRecovery() {
        val prefs = MemoryPreferences()
        prefs.edit().putString("commands", "{").commit()
        val store = KlyroDevToolsStore(prefs)
        assertTrue(store.readFailed)
        assertFalse(store.replaceCustom(emptyList()))
        assertEquals("{", prefs.getString("commands", null))
        prefs.edit().remove("commands").commit()
        store.reload()
        assertFalse(store.readFailed)
        assertNull(store.lastError)
    }
}
