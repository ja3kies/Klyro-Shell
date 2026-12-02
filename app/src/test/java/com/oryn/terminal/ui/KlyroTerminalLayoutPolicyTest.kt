package com.oryn.terminal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroTerminalLayoutPolicyTest {
    @Test fun defaultsPreserveCurrentLayout() {
        val layout = KlyroTerminalLayoutPolicy.resolve(0, 800f, 1f)
        assertFalse(layout.compactHeader)
        assertFalse(layout.compactToolbar)
        assertFalse(layout.hideDecorativeHeaderWhenKeyboardOpen)
        assertEquals(KlyroTerminalShortcutLayout.CURRENT, layout.shortcutLayout)
        assertFalse(layout.sessionDrawerEnabled)
    }

    @Test fun keyboardDoesNotEnableAdaptiveModesByDefault() {
        val layout = KlyroTerminalLayoutPolicy.resolve(500, 500f, 1f)
        assertTrue(layout.keyboardOpen)
        assertFalse(layout.compactHeader)
        assertFalse(layout.compactToolbar)
    }

    @Test fun adaptiveOptionsAreExplicitAndBounded() {
        val layout = KlyroTerminalLayoutPolicy.resolve(500, 500f, 1.4f,
            adaptiveHeader = true, adaptiveToolbar = true,
            shortcutLayout = KlyroTerminalShortcutLayout.SCROLLABLE,
            sessionDrawerEnabled = true)
        assertTrue(layout.compactHeader)
        assertTrue(layout.compactToolbar)
        assertTrue(layout.hideDecorativeHeaderWhenKeyboardOpen)
        assertEquals(KlyroTerminalShortcutLayout.SCROLLABLE, layout.shortcutLayout)
        assertTrue(layout.sessionDrawerEnabled)
        assertTrue(KlyroTerminalLayoutPolicy.viewportFraction(layout) < 1f)
    }

    @Test fun shortcutStorageFailsClosedToCurrent() {
        assertEquals(KlyroTerminalShortcutLayout.CURRENT, KlyroTerminalShortcutLayout.fromStored("bogus"))
        assertEquals(KlyroTerminalShortcutLayout.CURRENT, KlyroTerminalShortcutLayout.fromStored(null))
        assertEquals(KlyroTerminalShortcutLayout.COMPACT, KlyroTerminalShortcutLayout.fromStored("compact"))
    }
}
