package com.oryn.terminal

import org.junit.Assert.*
import org.junit.Test

class HomeLineWaveGeometryTest {
    @Test fun staticFrameKeepsTheLeftValleyAndRightCrest() {
        assertTrue(homeLineWaveCenter(.22f, 0f) - homeLineWaveCenter(.72f, 0f) > .34f)
    }

    @Test fun bandEndsStayWithinTheCoverAcrossWaveAndCycle() {
        for (x in 0..100) {
            for (degree in 0..360 step 5) {
                val center = homeLineWaveCenter(x / 100f, degree.toFloat())
                assertTrue(center - HOME_LINE_WAVE_HALF_SPAN >= 0f)
                assertTrue(center + HOME_LINE_WAVE_HALF_SPAN <= 1f)
            }
        }
    }

    @Test fun motionUndulatesButLoopsWithoutAJump() {
        for (x in 0..100) {
            val position = x / 100f
            assertEquals(homeLineWaveCenter(position, 0f), homeLineWaveCenter(position, 360f), .00001f)
            assertEquals(homeLineWaveCenter(position, -.01f), homeLineWaveCenter(position, 359.99f), .00001f)
        }
        assertTrue(kotlin.math.abs(homeLineWaveCenter(.05f, 90f) - homeLineWaveCenter(.05f, 0f)) > .04f)
    }

    @Test fun lineCountAdaptsToNarrowWideAndDegenerateCovers() {
        assertEquals(0, homeLineWaveLineCount(0f, 6.5f))
        assertEquals(1, homeLineWaveLineCount(1f, 6.5f))
        assertEquals(41, homeLineWaveLineCount(260f, 6.5f))
        assertEquals(140, homeLineWaveLineCount(2_000f, 6.5f))
    }
}
