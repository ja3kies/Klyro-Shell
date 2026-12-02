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

    @Test fun combiningIndividuallyValidCommandsCannotPersistAnUnreadableCollection() {
        val prefs = MemoryPreferences()
        val store = KlyroDevToolsStore(prefs)
        val sample = KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[{"id":"custom","label":"Custom","template":"pwd"}]}""").single()
        assertTrue(store.replaceCustom(listOf(sample)))
        val large = (0 until 64).map { sample.copy(id = "item$it", localizedDescriptions = mapOf("fr" to "é".repeat(400), "en" to "x".repeat(400))) }
        assertFalse(store.replaceCustom(large))
        val reopened = KlyroDevToolsStore(prefs)
        assertFalse(reopened.readFailed)
        assertEquals(listOf("custom"), reopened.custom.map { it.id })
    }

    @Test fun stalePaletteCannotOverwriteAnotherWindowsEdits() {
        val prefs = MemoryPreferences()
        val first = KlyroDevToolFavoritesStore(prefs)
        val second = KlyroDevToolFavoritesStore(prefs)
        assertTrue(first.toggle("one", KlyroDevToolFavoriteScope.GLOBAL, null))
        assertFalse(second.toggle("two", KlyroDevToolFavoriteScope.GLOBAL, null))
        assertTrue(second.favorites.isGlobal("one"))
        assertTrue(second.toggle("two", KlyroDevToolFavoriteScope.GLOBAL, null))
        assertEquals(listOf("one","two"), KlyroDevToolFavoritesStore(prefs).favorites.global)

        val editor = KlyroDevToolsStore(prefs)
        val stale = KlyroDevToolsStore(prefs)
        val sample = KlyroDevToolsBridge.parseManifest("""{"schema":"klyro-devtools-v1","commands":[{"id":"custom","label":"Custom","template":"pwd"}]}""").single()
        assertTrue(editor.replaceCustom(listOf(sample)))
        assertFalse(stale.replaceCustom(emptyList()))
        assertEquals(listOf(sample), stale.custom)
        assertEquals(listOf(sample), KlyroDevToolsStore(prefs).custom)
    }

    @Test fun fullFavoritesNeverReportADroppedWriteAsSuccessful() {
        val prefs = MemoryPreferences()
        val store = KlyroDevToolFavoritesStore(prefs)
        repeat(KlyroDevToolFavorites.MAX_FAVORITES) { assertTrue(store.toggle("cmd$it", KlyroDevToolFavoriteScope.GLOBAL, null)) }
        val before = prefs.getString("favorites_v1", null)
        assertFalse(store.toggle("overflow", KlyroDevToolFavoriteScope.GLOBAL, null))
        assertEquals(before, prefs.getString("favorites_v1", null))
        assertTrue(store.toggle("cmd0", KlyroDevToolFavoriteScope.GLOBAL, null))
        assertTrue(store.toggle("overflow", KlyroDevToolFavoriteScope.GLOBAL, null))
    }
}
