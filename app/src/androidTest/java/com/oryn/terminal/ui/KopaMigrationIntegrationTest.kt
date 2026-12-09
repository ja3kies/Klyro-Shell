package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.workspace.KlyroWorkspaceStore
import com.oryn.terminal.workspace.KopaTransfer
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KopaMigrationIntegrationTest {
    @Test fun importKeepsExistingRowsActiveWorkspaceAndPreferences() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val namespace = "kopa_test_" + UUID.randomUUID()
        val workspaceFile = namespace + "_workspaces"
        val appearanceFile = namespace + "_appearance"
        try {
            val store = KlyroWorkspaceStore(context.getSharedPreferences(workspaceFile, Context.MODE_PRIVATE))
            val prefs = context.getSharedPreferences(appearanceFile, Context.MODE_PRIVATE)
            assertTrue(prefs.edit().putString("theme_mode", "dark").commit())
            val before = store.create("Local")
            assertNotNull(before)

            val access = KopaMigrationAccess(store, prefs)
            val snapshot = KopaTransfer.Snapshot(listOf("LOCAL", "projects/Démo"), "light", "cyan")
            val result = checkNotNull(access.apply(snapshot))
            assertEquals(KopaMigrationAccess.Result(1, 1, false), result)
            assertEquals(before, store.activeId)
            assertEquals(listOf("General", "Local", "projects/Démo"), store.entries.map { it.name })
            assertEquals("dark", prefs.getString("theme_mode", null))
            assertEquals("cyan", prefs.getString("accent_id", null))
            assertEquals(KopaMigrationAccess.Result(0, 0, false), access.apply(snapshot))
        } finally {
            context.deleteSharedPreferences(workspaceFile)
            context.deleteSharedPreferences(appearanceFile)
        }
    }

    @Test fun failedAppearanceCommitRollsBackNewKeysAndCanBeRetried() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val namespace = "kopa_test_" + UUID.randomUUID()
        val workspaceFile = namespace + "_workspaces"
        val appearanceFile = namespace + "_appearance"
        try {
            val store = KlyroWorkspaceStore(context.getSharedPreferences(workspaceFile, Context.MODE_PRIVATE))
            val prefs = context.getSharedPreferences(appearanceFile, Context.MODE_PRIVATE)
            assertTrue(prefs.edit().putString("theme_mode", "dark").commit())
            val before = checkNotNull(store.create("Local"))
            var failNextCommit = true
            val flakyPrefs = object : SharedPreferences by prefs {
                override fun edit(): SharedPreferences.Editor {
                    val realEditor = prefs.edit()
                    return object : SharedPreferences.Editor by realEditor {
                        override fun commit(): Boolean {
                            val saved = realEditor.commit()
                            if (!failNextCommit) return saved
                            failNextCommit = false
                            // Simulate the in-memory visibility of Android's failed disk commit.
                            return false
                        }
                    }
                }
            }

            val access = KopaMigrationAccess(store, flakyPrefs)
            val snapshot = KopaTransfer.Snapshot(listOf("LOCAL", "Démo"), "light", "cyan")
            assertEquals(KopaMigrationAccess.Result(1, 0, true), access.apply(snapshot))
            assertEquals("dark", prefs.getString("theme_mode", null))
            assertTrue(!prefs.contains("accent_id"))
            assertEquals(listOf("General", "Local", "Démo"), store.entries.map { it.name })
            assertEquals(before, store.activeId)

            assertEquals(KopaMigrationAccess.Result(0, 1, false), access.apply(snapshot))
            assertEquals("cyan", prefs.getString("accent_id", null))
            assertEquals("dark", prefs.getString("theme_mode", null))
            assertEquals(listOf("General", "Local", "Démo"), store.entries.map { it.name })
            assertEquals(before, store.activeId)
        } finally {
            context.deleteSharedPreferences(workspaceFile)
            context.deleteSharedPreferences(appearanceFile)
        }
    }
}
