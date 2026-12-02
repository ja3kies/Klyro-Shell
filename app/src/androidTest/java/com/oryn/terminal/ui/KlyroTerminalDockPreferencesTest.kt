package com.oryn.terminal.ui

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class KlyroTerminalDockPreferencesTest {
    @Test fun glassIsOffByDefaultAndPersistsAcrossInstances() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "dock-test-" + UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            instrumentation.runOnMainSync {
                val settings = KlyroTerminalDockPreferences(prefs)
                assertFalse(settings.glassEnabled)
                assertTrue(settings.compactEnabled)
                settings.setCompactEnabled(false)
                assertFalse(KlyroTerminalDockPreferences(prefs).compactEnabled)
                settings.setCompactEnabled(true)
                assertTrue(KlyroTerminalDockPreferences(prefs).compactEnabled)
                var changes = 0
                val unsubscribe = settings.observe { changes++ }
                try {
                    settings.setGlassEnabled(true)
                    assertTrue(KlyroTerminalDockPreferences(prefs).glassEnabled)
                    assertEquals(1, changes)
                    settings.setGlassEnabled(false)
                    assertFalse(KlyroTerminalDockPreferences(prefs).glassEnabled)
                    assertEquals(2, changes)
                } finally {
                    unsubscribe()
                }
                settings.setGlassEnabled(true)
                assertEquals(2, changes)
            }
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun adaptiveModesAreIndependentAndOptIn() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "layout-test-" + UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            instrumentation.runOnMainSync {
                val settings = KlyroTerminalDockPreferences(prefs)
                assertFalse(settings.adaptiveHeaderEnabled)
                assertFalse(settings.adaptiveToolbarEnabled)
                assertFalse(settings.sessionDrawerEnabled)
                settings.setAdaptiveHeaderEnabled(true)
                assertTrue(KlyroTerminalDockPreferences(prefs).adaptiveHeaderEnabled)
                assertFalse(settings.adaptiveToolbarEnabled)
                assertFalse(settings.sessionDrawerEnabled)
                settings.setAdaptiveToolbarEnabled(true)
                settings.setSessionDrawerEnabled(true)
                settings.setAdaptiveHeaderEnabled(false)
                assertFalse(settings.adaptiveHeaderEnabled)
                assertTrue(KlyroTerminalDockPreferences(prefs).adaptiveToolbarEnabled)
                assertTrue(KlyroTerminalDockPreferences(prefs).sessionDrawerEnabled)
            }
        } finally { context.deleteSharedPreferences(name) }
    }
}
