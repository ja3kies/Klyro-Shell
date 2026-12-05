package com.oryn.terminal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroRainlineWaveTest {
    @Test fun phaseWrapIsContinuousInPositionAndVelocity() {
        val dt = .0001f
        repeat(KlyroRainlineWave.barCount) { bar ->
            fun h(phase: Float) = KlyroRainlineWave.runningHeight(phase, bar)
            assertEquals(h(0f), h(1f), .00001f)
            assertEquals((h(dt) - h(0f)) / dt, (h(1f) - h(1f - dt)) / dt, .15f)
        }
    }

    @Test fun barsStayBoundedAndReducedMotionUsesASymmetricStaticGlyph() {
        repeat(KlyroRainlineWave.barCount) { bar ->
            for (step in 0..120) {
                assertTrue(KlyroRainlineWave.runningHeight(step / 120f, bar) in 3.4f..12f)
            }
            assertEquals(KlyroRainlineWave.staticRunningHeight(bar),
                KlyroRainlineWave.staticRunningHeight(KlyroRainlineWave.barCount - 1 - bar), 0f)
        }
        assertTrue(KlyroRainlineWave.staticRunningHeight(2) > KlyroRainlineWave.staticRunningHeight(0))
    }
}
