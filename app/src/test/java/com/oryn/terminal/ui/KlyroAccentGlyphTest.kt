package com.oryn.terminal.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class KlyroAccentGlyphTest {
    private fun contrast(a: Color, b: Color): Float {
        val first = a.luminance()
        val second = b.luminance()
        return (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
    }

    @Test fun jiggleUsesOppositePhasesAndNothingMovesWhenDisabled() {
        assertEquals(0f, accentEditTilt(null, false), 0f)
        assertEquals(0f, accentEditTilt(null, true), 0f)
        assertEquals(4.5f, accentEditTilt(.05f, false), .001f)
        assertEquals(-4.5f, accentEditTilt(.05f, true), .001f)
    }

    @Test fun selectionOutlineUsesOneNeutralInkPerThemeAndContrastsWithItsGap() {
        for (dark in listOf(false, true)) {
            val expected = if (dark) Color.White else Color.Black
            for (id in KlyroColors.accents + listOf("custom:#FF000000", "custom:#FFFFFFFF", "custom:#80FFBCD9")) {
                val theme = KlyroColors.create(dark, id)
                val stroke = accentSelectionBorder(theme.dark)
                assertEquals(expected, stroke)
                assertTrue(contrast(stroke, theme.sheet) >= 3f)
            }
        }
    }
}
