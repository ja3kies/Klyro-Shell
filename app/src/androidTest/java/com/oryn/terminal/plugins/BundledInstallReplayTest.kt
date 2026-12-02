package com.oryn.terminal.plugins

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.UUID

class BundledInstallReplayTest {
    @Test
    fun replayPreservesDisabledPackAndOrder() {
        val base = InstrumentationRegistry.getInstrumentation().context
        val store = "replay-" + UUID.randomUUID()
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                base.getSharedPreferences(store, mode)
        }
        try {
            val first = KlyroPluginManager(isolated)
            val second = KlyroPluginManager(isolated)
            first.installBundled("app.klyro.git")
            first.installBundled("app.klyro.files")
            first.setEnabled("app.klyro.git", false)
            val expected = first.installed()

            second.installBundled("app.klyro.git")

            assertEquals(expected, second.installed())
        } finally {
            base.deleteSharedPreferences(store)
        }
    }
}
