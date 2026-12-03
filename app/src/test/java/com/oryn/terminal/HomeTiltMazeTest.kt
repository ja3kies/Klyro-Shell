package com.oryn.terminal

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class HomeTiltMazeTest {
    @Test fun consecutiveBoardsHaveReachableAndDifferentExits() {
        val game = HomeTiltMaze(Random(54))
        repeat(150) {
            val board = game.board
            val path = route(board)
            assertTrue(path.size > 2)
            for ((x, y) in path.drop(1)) game.moveToward(x + .5f, y + .5f)
            assertNotEquals(board.exit, game.board.exit)
            assertNotEquals(board, game.board)
            assertEquals(1.5f, game.x)
            assertEquals(1.5f, game.y)
        }
    }

    @Test fun wallStopsBallAndStationaryTiltDoesNotMoveIt() {
        val game = HomeTiltMaze(Random(14))
        repeat(40) { game.advance(0f, 0f, .04f) }
        assertEquals(1.5f, game.x)
        assertEquals(1.5f, game.y)
        repeat(40) { game.advance(-1f, 0f, .04f) }
        assertEquals(1f + HomeTiltMaze.RADIUS, game.x, .08f)
        assertEquals(1.5f, game.y)
        repeat(40) { game.advance(0f, -1f, .04f) }
        assertTrue(game.y >= 1f + HomeTiltMaze.RADIUS)
    }

    @Test fun saveAndRestoreKeepsTheBoardAndBallAcrossRotation() {
        val game = HomeTiltMaze(Random(8))
        val next = route(game.board)[1]
        game.moveToward(next.first + .5f, next.second + .5f)
        val restored = HomeTiltMaze.restore(game.save())!!
        assertEquals(game.board, restored.board)
        assertEquals(game.x, restored.x)
        assertEquals(game.y, restored.y)
        assertNull(HomeTiltMaze.restore(floatArrayOf(.5f)))
    }

    @Test fun gravityAxesFollowAllFourScreenOrientations() {
        assertEquals(-2f to 3f, homeMazeScreenTilt(2f, 3f, 0))
        assertEquals(-3f to -2f, homeMazeScreenTilt(2f, 3f, 1))
        assertEquals(2f to -3f, homeMazeScreenTilt(2f, 3f, 2))
        assertEquals(3f to 2f, homeMazeScreenTilt(2f, 3f, 3))
    }

    @Test fun invalidInputsDoNotCorruptGame() {
        val game = HomeTiltMaze(Random(1))
        game.advance(Float.NaN, 1f, .04f)
        game.advance(1f, Float.POSITIVE_INFINITY, .04f)
        game.advance(1f, 1f, -1f)
        assertEquals(1.5f, game.x)
        assertEquals(1.5f, game.y)
    }

    private fun route(board: HomeTiltMaze.Board): List<Pair<Int, Int>> {
        val start = 1 to 1
        val from = mutableMapOf<Pair<Int, Int>, Pair<Int, Int>?>(start to null)
        val pending = ArrayDeque(listOf(start))
        while (pending.isNotEmpty()) {
            val pos = pending.removeFirst()
            if (pos == board.exit) return generateSequence(pos) { from[it] }.toList().reversed()
            val (x, y) = pos
            for (p in listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1)) {
                if (p !in from && board.isOpen(p.first, p.second)) {
                    from[p] = pos
                    pending.addLast(p)
                }
            }
        }
        error("Unreachable exit")
    }

    private fun HomeTiltMaze.moveToward(targetX: Float, targetY: Float) {
        val startingBoard = board
        repeat(12) {
            if (board !== startingBoard) return
            advance((targetX - x) * 2f, (targetY - y) * 2f, .04f)
        }
    }
}
