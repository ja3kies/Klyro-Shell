package com.oryn.terminal.ui

import org.junit.Assert.*
import org.junit.Test

class TerminalFrameMotionTest {
    @Test fun noAnimationWhenOffHiddenStoppedOrReduced() {
        for (motif in TerminalFrameMotif.entries) {
            assertFalse(motif.shouldAnimate(started = false, paneVisible = true, motionEnabled = true))
            assertFalse(motif.shouldAnimate(started = true, paneVisible = false, motionEnabled = true))
            assertFalse(motif.shouldAnimate(started = true, paneVisible = true, motionEnabled = false))
            assertEquals(
                motif != TerminalFrameMotif.OFF,
                motif.shouldAnimate(started = true, paneVisible = true, motionEnabled = true)
            )
        }
    }

    @Test fun persistedIdsAreStableAndUnknownValuesAreOff() {
        assertEquals(listOf("off", "circles", "snow", "zigzags", "maze"), TerminalFrameMotif.entries.map { it.id })
        for (motif in TerminalFrameMotif.entries) assertSame(motif, TerminalFrameMotif.fromStorage(motif.id))
        assertSame(TerminalFrameMotif.OFF, TerminalFrameMotif.fromStorage(null))
        assertSame(TerminalFrameMotif.OFF, TerminalFrameMotif.fromStorage("unknown"))
    }
}
