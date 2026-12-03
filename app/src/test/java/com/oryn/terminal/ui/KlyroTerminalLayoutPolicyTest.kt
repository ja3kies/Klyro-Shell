package com.oryn.terminal.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroTerminalLayoutPolicyTest {
    @Test fun singleSessionSharesHeaderOnlyWhenItFitsComfortably() {
        val standard = KlyroTerminalLayoutPolicy.resolve(320, 420f, 1f)
        fun inline(tabs: Int, width: Float, scale: Float, layout: KlyroTerminalLayout = standard) =
            KlyroTerminalLayoutPolicy.inlineSingleSession(tabs, width, scale, layout)

        assertTrue(inline(1, 393f, 1f))
        assertFalse(inline(1, 359f, 1f))
        assertFalse(inline(1, 393f, 1.3f))
        assertFalse(inline(0, 393f, 1f))
        assertFalse(inline(2, 393f, 1f))
        assertFalse(inline(1, 393f, 1f, standard.copy(sessionDrawerEnabled = true)))
        assertFalse(inline(1, 393f, 1f, standard.copy(compactHeader = true)))
    }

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
