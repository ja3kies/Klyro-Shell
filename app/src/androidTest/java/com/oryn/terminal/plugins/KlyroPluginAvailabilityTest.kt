package com.oryn.terminal.plugins

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class KlyroPluginAvailabilityTest {
    private fun withRegistry(test: (KlyroPluginManager, SharedPreferences) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "plugin-test-" + UUID.randomUUID()
        val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = preferences
        }
        try {
            test(KlyroPluginManager(isolated), preferences)
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun previouslyVisibleCommandCannotBeInsertedAfterDisableOrUninstall() = withRegistry { manager, _ ->
        manager.installBundled("app.klyro.git")
        val command = manager.activeCommands().first()
        assertTrue(manager.isActiveCommand(command))
        manager.setEnabled("app.klyro.git", false)
        assertFalse(manager.isActiveCommand(command))
        manager.setEnabled("app.klyro.git", true)
        assertTrue(manager.isActiveCommand(command))
        manager.uninstall("app.klyro.git")
        assertFalse(manager.isActiveCommand(command))
    }

    @Test fun duplicateCommandsFromDifferentPacksProduceOnePaletteEntry() = withRegistry { manager, _ ->
        val command = KlyroPluginCommand("Location", "pwd", "Current directory")
        manager.installPreview(KlyroPluginRecord("test.one", "One", "", "1", listOf(command)))
        manager.installPreview(KlyroPluginRecord("test.two", "Two", "", "1", listOf(command)))
        assertEquals(listOf(command), manager.activeCommands())
        manager.uninstall("test.one")
        assertTrue(manager.isActiveCommand(command))
    }

    @Test fun unreadableRegistryIsNotReportedAsAnEmptyRegistry() = withRegistry { manager, preferences ->
        manager.installBundled("app.klyro.git")
        val previous = manager.activeCommands().first()
        preferences.edit().putString("manifest", "not a JSON array").commit()
        assertTrue(runCatching { manager.activeCommands() }.isFailure)
        assertFalse(manager.isActiveCommand(previous))
    }
}
