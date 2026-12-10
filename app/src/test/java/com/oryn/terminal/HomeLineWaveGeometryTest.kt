package com.oryn.terminal

import org.junit.Assert.*
import org.junit.Test

class HomeLineWaveGeometryTest {
    @Test fun crestCrossesTheBannerInsteadOfRockingInPlace() {
        for ((phase, position) in listOf(0f to .22f, 90f to .47f, 180f to .72f, 270f to .97f)) {
            assertEquals(.685f, homeLineWaveCenter(position, phase), .00001f)
            if (phase != 0f) assertTrue(homeLineWaveCenter(position, 0f) < .64f)
        }
    }

    @Test fun strandsBendCoherentlyAndStayAnchoredAtTheEdges() {
        assertEquals(0f, homeLineWaveBend(0f, 90f), .00001f)
        assertEquals(0f, homeLineWaveBend(1f, 90f), .00001f)
        assertEquals(0f, homeLineWaveBend(.47f, 90f), .00001f)
        assertEquals(-1f, homeLineWaveBend(.47f, 180f), .00001f)
        assertEquals(homeLineWaveBend(.62f, 0f), homeLineWaveBend(.62f, 360f), .00001f)
        assertTrue(kotlin.math.abs(homeLineWaveBend(.6f, 90f) - homeLineWaveBend(.61f, 90f)) < .07f)
    }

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
