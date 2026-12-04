package com.oryn.terminal.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import androidx.compose.ui.graphics.lerp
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
        assertEquals(3f, accentEditTilt(.05f, false), .001f)
        assertEquals(-3f, accentEditTilt(.05f, true), .001f)
    }

    @Test fun selectionBorderStaysDistinguishableOnPresetsAndDarkCustomColors() {
        val samples = listOf(Color.Black, Color.White, Color(0xFF757575), Color(0xFFFFBCD9)) +
            (KlyroColors.primary + KlyroColors.extended).map { KlyroColors.create(true, it.id).accent }
        for (sample in samples) {
            val stroke = accentSelectionBorder(sample)
            val solidRatio = contrast(stroke, sample)
            val highlightedRatio = contrast(stroke, lerp(sample, Color.White, .08f))
            assertTrue("solid=$solidRatio, gradient=$highlightedRatio", minOf(solidRatio, highlightedRatio) >= 3f)
        }
    }
}
