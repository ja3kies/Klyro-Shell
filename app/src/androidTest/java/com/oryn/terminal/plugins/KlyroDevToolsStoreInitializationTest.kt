package com.oryn.terminal.plugins

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

/** Exercise actual Compose delegates and Android SharedPreferences, not source mocks. */
class KlyroDevToolsStoreInitializationTest {
    private fun withIsolatedPreferences(block: (Context) -> Unit) {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "palette_test_" + UUID.randomUUID().toString() + "_"
        val names = mutableSetOf<String>()
        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                names.add(name)
                return base.getSharedPreferences(prefix + name, mode)
            }
        }
        try {
            block(context)
        } finally {
            names.forEach { base.deleteSharedPreferences(prefix + it) }
        }
    }

    @Test fun freshConstructionLoadsBothStoresAndBuiltInCommands() = withIsolatedPreferences { context ->
        val custom = KlyroDevToolsStore(context)
        val favorites = KlyroDevToolFavoritesStore(context)
        assertFalse(custom.readFailed)
        assertNull(custom.lastError)
        assertTrue(custom.custom.isEmpty())
        assertTrue(custom.allEntries().isNotEmpty())
        assertFalse(favorites.readFailed)
        assertTrue(favorites.favorites.global.isEmpty())
    }

    @Test fun malformedStoredDataDoesNotCrashOrOverwriteUserData() = withIsolatedPreferences { context ->
        val commands = context.getSharedPreferences("klyro_devtools_custom_v1", Context.MODE_PRIVATE)
        val pins = context.getSharedPreferences("klyro_devtools_favorites_v1", Context.MODE_PRIVATE)
        val malformed = "{broken"
        assertTrue(commands.edit().putString("commands", malformed).commit())
        assertTrue(pins.edit().putString("favorites_v1", malformed).commit())
        val custom = KlyroDevToolsStore(context)
        val favorites = KlyroDevToolFavoritesStore(context)
        assertTrue(custom.readFailed)
        assertNotNull(custom.lastError)
        assertTrue(custom.allEntries().isNotEmpty())
        assertTrue(favorites.readFailed)
        assertFalse(custom.removeCustom("fixture"))
        assertFalse(favorites.toggle("dev-doctor", KlyroDevToolFavoriteScope.GLOBAL, null))
        assertEquals(malformed, commands.getString("commands", null))
        assertEquals(malformed, pins.getString("favorites_v1", null))
        assertTrue(commands.edit().remove("commands").commit())
        assertTrue(pins.edit().remove("favorites_v1").commit())
        custom.reload()
        favorites.reload()
        assertFalse(custom.readFailed)
        assertNull(custom.lastError)
        assertFalse(favorites.readFailed)
    }

    @Test fun validFavoritesSurviveReconstruction() = withIsolatedPreferences { context ->
        val first = KlyroDevToolFavoritesStore(context)
        assertTrue(first.toggle("dev-doctor", KlyroDevToolFavoriteScope.GLOBAL, null))
        val second = KlyroDevToolFavoritesStore(context)
        assertFalse(second.readFailed)
        assertTrue(second.favorites.isGlobal("dev-doctor"))
    }
}
