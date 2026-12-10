package com.oryn.terminal.ui

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class KlyroPinnedCommandStoreTest {
    private fun withStore(test: (android.content.SharedPreferences) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "pin-test-" + UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try { test(prefs) } finally { context.deleteSharedPreferences(name) }
    }

    @Test fun malformedRegistryCannotBeOverwritten() = withStore { prefs ->
        val raw = """[{"id":"a","label":"A","command":"pwd"},{"id":"a","label":"B","command":"pwd"}]"""
        prefs.edit().putString("commands", raw).commit()
        val store = KlyroPinnedCommandStore(prefs)
        assertTrue(store.readFailed)
        assertFalse(store.save(emptyList()))
        store.removeMissingWorkspaces(emptySet())
        assertEquals(raw, prefs.getString("commands", null))
    }

    @Test fun oldPinsDefaultToInsertAndPersistExplicitRunMode() = withStore { prefs ->
        prefs.edit().putString("commands", """[{"id":"a","label":"A","command":"pwd","workspace":""}]""").commit()
        val store = KlyroPinnedCommandStore(prefs)
        assertFalse(store.readFailed)
        assertFalse(store.commands.single().runImmediately)
        assertTrue(store.save(listOf(store.commands.single().copy(runImmediately = true))))
        assertTrue(KlyroPinnedCommandStore(prefs).commands.single().runImmediately)
    }

    @Test fun staleStoreCannotOverwriteNewerPreferences() = withStore { prefs ->
        val first = KlyroPinnedCommandStore(prefs)
        val second = KlyroPinnedCommandStore(prefs)
        val pin = KlyroPinnedCommand("a", "A", "pwd", null)
        assertTrue(first.save(listOf(pin)))
        assertFalse(second.save(listOf(pin.copy(label = "Stale"))))
        assertEquals(listOf(pin), second.commands)
        assertEquals(listOf(pin), KlyroPinnedCommandStore(prefs).commands)
    }

    @Test fun malformedExecutionModeIsNeverCoercedToTrue() = withStore { prefs ->
        prefs.edit().putString("commands", """[{"id":"a","label":"A","command":"pwd","runImmediately":"true"}]""").commit()
        assertTrue(KlyroPinnedCommandStore(prefs).readFailed)
    }
}
