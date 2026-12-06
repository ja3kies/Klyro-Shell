package com.oryn.terminal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroMascotPaletteTest {
    @Test fun everyExpressionHasFourPointFiveContrastAgainstTheLightestPanelFill() {
        for (color in listOf(
            Color.Black, Color.White, Color(0xFF000019), Color(0xFFBDCC64),
            Color(0xFF00F0FF), Color(0xFFF57C41), Color(0xFFCA5DEC),
            Color(0xFF8D0826), Color(0xFFEBEF7E), Color(0xFFDB0A71)
        )) {
            val normal = KlyroMascotPalette(color)
            val error = KlyroMascotPalette(color, hasError = true)
            for ((palette, ink) in listOf(normal to normal.rest, normal to normal.greeting, error to error.error)) {
                val contrast = (ink.luminance() + .05f) / (palette.promptPanel.luminance() + .05f)
                assertTrue("Prompt contrast $contrast for $color", contrast >= 4.5f)
            }
        }
    }

    @Test fun changingAccentUpdatesTheNormalBodyAndBothErrorPalettesAreCoral() {
        val cyan = KlyroMascotPalette(Color(0xFF00F0FF))
        val orchid = KlyroMascotPalette(Color(0xFFCA5DEC))
        assertNotEquals(cyan.promptPanel, orchid.promptPanel)
        assertTrue(cyan.promptPanel.blue > cyan.promptPanel.red)
        assertTrue(orchid.promptPanel.red > orchid.promptPanel.green)
        assertTrue(cyan.greeting.luminance() > cyan.rest.luminance())
        val cyanError = KlyroMascotPalette(Color(0xFF00F0FF), hasError = true)
        val orchidError = KlyroMascotPalette(Color(0xFFCA5DEC), hasError = true)
        assertEquals(cyanError.error, orchidError.error)
        assertEquals(cyanError.promptPanel, orchidError.promptPanel)
        assertTrue(cyanError.bodyMatrix().values.contentEquals(orchidError.bodyMatrix().values))
        assertTrue(cyanError.promptPanel.red > cyanError.promptPanel.blue)
        assertTrue(cyanError.error.red > cyanError.error.blue)
        assertNotEquals(cyan.promptPanel, cyanError.promptPanel)
    }
}
