package com.oryn.terminal

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.random.Random

/** Compact perfect mazes and a circle constrained to their open corridors, in cell units. */
internal class HomeTiltMaze(private val random: Random = Random.Default) {
    data class Board(private val cells: List<Boolean>, val exit: Pair<Int, Int>) {
        fun isOpen(x: Int, y: Int): Boolean =
            x in 0 until WIDTH && y in 0 until HEIGHT && cells[y * WIDTH + x]
    }

    var board: Board = generate(null)
        private set
    var x: Float = START
        private set
    var y: Float = START
        private set

    fun save(): FloatArray = FloatArray(HEIGHT + 3).also { state ->
        state[0] = x
        state[1] = y
        state[2] = board.exit.second.toFloat()
        for (row in 0 until HEIGHT) {
            var bits = 0
            for (col in 0 until WIDTH) if (board.isOpen(col, row)) bits = bits or (1 shl col)
            state[row + 3] = bits.toFloat()
        }
    }

    fun advance(horizontal: Float, vertical: Float, seconds: Float) {
        if (!horizontal.isFinite() || !vertical.isFinite() || !seconds.isFinite() || seconds <= 0f) return
        val dt = seconds.coerceAtMost(.05f)
        val dx = horizontal.coerceIn(-1f, 1f) * dt * 5f
        val dy = vertical.coerceIn(-1f, 1f) * dt * 5f
        val steps = ceil(max(kotlin.math.abs(dx), kotlin.math.abs(dy)) / RADIUS).toInt().coerceAtLeast(1)
        repeat(steps) {
            val nextX = x + dx / steps
            if (fits(nextX, y)) x = nextX
            val nextY = y + dy / steps
            if (fits(x, nextY)) y = nextY
            if (floor(x).toInt() == board.exit.first && floor(y).toInt() == board.exit.second) {
                board = generate(board)
                x = START
                y = START
                return
            }
        }
    }

    private fun fits(x: Float, y: Float): Boolean =
        (floor(x - RADIUS).toInt()..floor(x + RADIUS).toInt()).all { column ->
            (floor(y - RADIUS).toInt()..floor(y + RADIUS).toInt()).all { row -> board.isOpen(column, row) }
        }

    private fun generate(previous: Board?): Board {
        val exit = (1 until HEIGHT - 1 step 2).filter { it != previous?.exit?.second }.random(random)
        var cells: List<Boolean>
        do {
            val open = BooleanArray(WIDTH * HEIGHT)
            val stack = ArrayDeque<Int>()
            val start = WIDTH + 1
            open[start] = true
            stack.addLast(start)
            while (stack.isNotEmpty()) {
                val current = stack.last()
                val cx = current % WIDTH
                val cy = current / WIDTH
                val options = DIRECTIONS.map { (dx, dy) -> cx + dx to cy + dy }
                    .filter { (x, y) -> x in 1 until WIDTH - 1 && y in 1 until HEIGHT - 1 && !open[y * WIDTH + x] }
                if (options.isEmpty()) {
                    stack.removeLast()
                    continue
                }
                val (nx, ny) = options.random(random)
                val neighbor = ny * WIDTH + nx
                open[(current + neighbor) / 2] = true
                open[neighbor] = true
                stack.addLast(neighbor)
            }
            open[exit * WIDTH + WIDTH - 1] = true
            cells = open.toList()
        } while (previous != null && (1 until HEIGHT - 1).all { y ->
            (1 until WIDTH - 1).all { x -> cells[y * WIDTH + x] == previous.isOpen(x, y) }
        })
        return Board(cells, WIDTH - 1 to exit)
    }

    companion object {
        const val WIDTH = 17
        const val HEIGHT = 7
        const val RADIUS = .19f
        fun restore(state: FloatArray): HomeTiltMaze? {
            if (state.size != HEIGHT + 3 || state.any { !it.isFinite() }) return null
            val exit = state[2].toInt()
            if (exit !in 1 until HEIGHT - 1 || exit % 2 == 0) return null
            val cells = List(WIDTH * HEIGHT) { i ->
                state[i / WIDTH + 3].toInt() and (1 shl (i % WIDTH)) != 0
            }
            return HomeTiltMaze().apply {
                board = Board(cells, WIDTH - 1 to exit)
                x = state[0]
                y = state[1]
            }.takeIf { it.fits(it.x, it.y) }
        }

        private const val START = 1.5f
        private val DIRECTIONS = listOf(2 to 0, -2 to 0, 0 to 2, 0 to -2)
    }
}

/** Screen quarter turns follow Android Surface.ROTATION_0 through ROTATION_270. */
internal fun homeMazeScreenTilt(x: Float, y: Float, rotation: Int): Pair<Float, Float> =
    when (rotation) {
        1 -> -y to -x
        2 -> x to -y
        3 -> y to x
        else -> -x to y
    }
