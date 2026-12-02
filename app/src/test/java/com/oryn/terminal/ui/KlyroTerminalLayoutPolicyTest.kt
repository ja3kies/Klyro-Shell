package com.oryn.terminal.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroTerminalLayoutPolicyTest {
    @Test fun defaultsPreserveCurrentLayout() {
        val layout = KlyroTerminalLayoutPolicy.resolve(0, 800f, 1f)
        assertFalse(layout.compactHeader)
        assertFalse(layout.compactToolbar)
        assertFalse(layout.sessionDrawerEnabled)
    }

    @Test fun keyboardDoesNotEnableAdaptiveModesByDefault() {
        val layout = KlyroTerminalLayoutPolicy.resolve(500, 500f, 1f)
        assertTrue(layout.keyboardOpen)
        assertFalse(layout.compactHeader)
        assertFalse(layout.compactToolbar)
    }

    @Test fun adaptiveToolbarRespondsToKeyboardWithoutHidingHeader() {
        val layout = KlyroTerminalLayoutPolicy.resolve(500, 500f, 1f, adaptiveToolbar = true)
        assertFalse(layout.compactHeader)
        assertTrue(layout.compactToolbar)
    }

    @Test fun adaptiveOptionsAreExplicitAndBounded() {
        val layout = KlyroTerminalLayoutPolicy.resolve(500, 500f, 1.4f,
            adaptiveHeader = true, adaptiveToolbar = true,
            sessionDrawerEnabled = true)
        assertTrue(layout.compactHeader)
        assertTrue(layout.compactToolbar)
        assertTrue(layout.sessionDrawerEnabled)
    }
}
