package com.oryn.terminal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroTerminalLayoutPolicyTest {
    @Test fun firstTwoStayInTheHeaderWhenAThirdSessionOpens() {
        val standard = KlyroTerminalLayoutPolicy.resolve(320, 420f, 1f)
        fun inline(tabs: Int, width: Float = 393f, scale: Float = 1f,
                   layout: KlyroTerminalLayout = standard) =
            KlyroTerminalLayoutPolicy.inlineSessionCount(tabs, width, scale, layout)

        assertEquals(0, inline(0))
        assertEquals(1, inline(1))
        assertEquals(2, inline(2))
        assertEquals(2, inline(3))
        assertEquals(2, inline(8))
        assertEquals(0, inline(2, width = 359f))
        assertEquals(0, inline(2, scale = 1.3f))
        assertEquals(0, inline(2, layout = standard.copy(sessionDrawerEnabled = true)))
        assertEquals(0, inline(2, layout = standard.copy(compactHeader = true)))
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
