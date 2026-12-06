package com.oryn.terminal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
            val palette = KlyroMascotPalette(color)
            for (ink in listOf(palette.rest, palette.greeting, palette.error)) {
                val contrast = (ink.luminance() + .05f) / (palette.promptPanel.luminance() + .05f)
                assertTrue("Prompt contrast $contrast for $color", contrast >= 4.5f)
            }
        }
    }

    @Test fun changingAccentUpdatesTheBodyAndDoesNotReplaceTheErrorWithAnAccentHue() {
        val cyan = KlyroMascotPalette(Color(0xFF00F0FF))
        val orchid = KlyroMascotPalette(Color(0xFFCA5DEC))
        assertNotEquals(cyan.promptPanel, orchid.promptPanel)
        assertTrue(cyan.promptPanel.blue > cyan.promptPanel.red)
        assertTrue(orchid.promptPanel.red > orchid.promptPanel.green)
        assertTrue(cyan.greeting.luminance() > cyan.rest.luminance())
        assertTrue(cyan.error.red > cyan.error.blue)
    }
}
