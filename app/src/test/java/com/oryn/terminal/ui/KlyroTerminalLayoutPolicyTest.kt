package com.oryn.terminal.ui

import org.junit.Assert.*
import org.junit.Test

class KlyroTerminalLayoutPolicyTest {
    @Test fun allKeysAppearExactlyOnceAndPinsAreLast() {
        for (capacity in 1..7) {
            val pages = KlyroTerminalLayoutPolicy.pageCount(capacity)
            assertEquals((0 until 18).toList(),
                (0 until pages - 1).flatMap { KlyroTerminalLayoutPolicy.keyRange(it, capacity).toList() })
            assertTrue(KlyroTerminalLayoutPolicy.keyRange(pages - 1, capacity).isEmpty())
        }
    }

    @Test fun capacityRespectsWidthAndAccessibilityFontScale() {
        for (width in listOf(320f, 360f, 393f, 412f, 800f)) {
            for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
                val count = KlyroTerminalLayoutPolicy.adaptiveKeyCount(width, scale)
                if (count >= 4) {
                    val keyWidth = 48f * maxOf(1f, scale / 1.15f)
                    assertTrue(count * keyWidth + (count - 1) * 3f + 112f <= width)
                }
            }
        }
        assertEquals(5, KlyroTerminalLayoutPolicy.adaptiveKeyCount(393f, 1f))
    }

    @Test fun singleRowRequiresOptInImeAndSufficientWidth() {
        assertFalse(KlyroTerminalLayoutPolicy.adaptiveToolbar(false, true, 5))
        assertFalse(KlyroTerminalLayoutPolicy.adaptiveToolbar(true, false, 5))
        assertFalse(KlyroTerminalLayoutPolicy.adaptiveToolbar(true, true, 3))
        assertTrue(KlyroTerminalLayoutPolicy.adaptiveToolbar(true, true, 4))
    }
}
