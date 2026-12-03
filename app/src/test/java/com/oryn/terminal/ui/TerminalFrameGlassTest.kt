package com.oryn.terminal.ui

import org.junit.Assert.*
import org.junit.Test

class TerminalFrameGlassTest {
    @Test fun animationTilesUseLargeReadableSpacingWithoutGrowingDensityOnTablets() {
        for (motif in TerminalFrameMotif.entries.filterNot { it == TerminalFrameMotif.OFF }) {
            assertTrue(motif.pitchDp(360f) >= 92f)
            assertTrue(motif.pitchDp(1200f) >= 150f)
        }
    }

    @Test fun glassOnlyBlursTheActiveBackdropOnSupportedAndroid() {
        assertFalse(TerminalFrameMotif.SNOW.useDockBlur(glassEnabled = false, sdk = 35))
        assertFalse(TerminalFrameMotif.OFF.useDockBlur(glassEnabled = true, sdk = 35))
        assertFalse(TerminalFrameMotif.SNOW.useDockBlur(glassEnabled = true, sdk = 30))
        assertTrue(TerminalFrameMotif.SNOW.useDockBlur(glassEnabled = true, sdk = 31))
    }

    @Test fun dockSampleUsesSameWorldTileAtAnyViewportOffset() {
        val pitch = TerminalFrameMotif.MAZE.pitchDp(400f)
        val globalCoordinate = 571f
        val sceneValue = terminalFrameTile(globalCoordinate, pitch)
        assertEquals(sceneValue, terminalFrameTile(553f + 18f, pitch))
        assertEquals(0, terminalFrameTile(5f, pitch))
        assertEquals(-1, terminalFrameTile(-5f, pitch))
    }
}
