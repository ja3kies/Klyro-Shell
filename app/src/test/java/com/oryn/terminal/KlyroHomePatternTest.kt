package com.oryn.terminal

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroHomePatternTest {
    @Test fun cssConicLayersRepeatAtTheCorrectScale() {
        for (row in 0 until 32) {
            for (column in 0 until 32) {
                assertEquals(homePatternColoredCell(column, row),
                    homePatternColoredCell(column + 16, row + 16))
            }
        }
        for (row in 0 until 8) {
            for (column in 0 until 8) {
                assertFalse(homePatternColoredCell(column, row))
                assertTrue(homePatternColoredCell(column + 8, row + 8))
                assertEquals((column % 2) != (row % 2),
                    homePatternColoredCell(column + 8, row))
                assertEquals((column % 2) != (row % 2),
                    homePatternColoredCell(column, row + 8))
            }
        }
    }

    @Test fun motionRepeatsWithoutJumpingAndMovesWithinOneSecond() {
        assertEquals(0f, homePatternOffsetCells(0f), .001f)
        assertEquals(3.2f, homePatternOffsetCells(18f), .001f)
        assertEquals(8f, homePatternOffsetCells(45f), .001f)
        assertEquals(0f, homePatternOffsetCells(90f), .001f)
        assertEquals(0f, homePatternOffsetCells(360f), .001f)
        for (angle in 0..360) {
            assertTrue(homePatternOffsetCells(angle.toFloat()) in 0f..<16f)
        }
    }

    @Test fun squareRotationCompletesFourFullTurnsPerPulse() {
        assertEquals(0f, homePatternRotation(0f), .001f)
        assertEquals(72f, homePatternRotation(18f), .001f)
        assertEquals(180f, homePatternRotation(45f), .001f)
        assertEquals(0f, homePatternRotation(90f), .001f)
        assertEquals(0f, homePatternRotation(360f), .001f)
        for (degrees in 0..360) {
            assertEquals(homePatternRotation(degrees.toFloat()),
                homePatternRotation(degrees.toFloat() + 90f), .001f)
        }
    }

    @Test fun themePulsePreservesHueAndLoopsWithoutDiscontinuity() {
        val accents = listOf(Color(0xFFBDCC64), Color(0xFF00F0FF),
            Color(0xFFF57C41), Color(0xFFCA5DEC), Color.White)
        for (accent in accents) {
            for (canvas in listOf(Color(0xFF101316), Color(0xFFF9FAF7))) {
                val start = homePatternTint(accent, 0f, canvas)
                val middle = homePatternTint(accent, 180f, canvas)
                val end = homePatternTint(accent, 360f, canvas)
                assertEquals(start, end)
                assertTrue(start != middle)
                assertEquals(1f, middle.alpha, .001f)
                assertTrue(kotlin.math.abs(middle.red - canvas.red) <=
                    kotlin.math.abs(start.red - canvas.red))
                assertTrue(kotlin.math.abs(middle.green - canvas.green) <=
                    kotlin.math.abs(start.green - canvas.green))
                assertTrue(kotlin.math.abs(middle.blue - canvas.blue) <=
                    kotlin.math.abs(start.blue - canvas.blue))
            }
        }
        assertEquals(20_000, HOME_PATTERN_PERIOD_MS)
    }
}
