package com.oryn.terminal.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroAppearancePaletteTest {
    @Test fun changingAccentDoesNotTintAppearanceChrome() {
        for (dark in listOf(false, true)) {
            val first = KlyroColors.create(dark, "cyan")
            val second = KlyroColors.create(dark, "berry")
            val left = first.neutralAppearance()
            val right = second.neutralAppearance()
            val chrome = listOf(left.background, left.chrome, left.sheet, left.tile, left.key,
                left.foreground, left.muted)
            assertEquals(chrome, listOf(right.background, right.chrome, right.sheet, right.tile,
                right.key, right.foreground, right.muted))
            assertTrue(chrome.all { isGray(it) })
            assertEquals(first.accent, left.accent)
            assertEquals(second.accent, right.accent)
        }
    }

    @Test fun monochromeModeRemainsExact() {
        for (mode in listOf("mono-paper", "mono-black", "mono-contrast")) {
            val colors = KlyroColors.monochrome(mode)
            assertEquals(colors, colors.neutralAppearance())
        }
    }

    private fun isGray(color: Color) = color.red == color.green && color.green == color.blue
}
