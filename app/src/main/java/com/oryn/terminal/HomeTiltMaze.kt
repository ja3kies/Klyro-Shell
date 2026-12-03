package com.oryn.terminal

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt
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
        if (!horizontal.isFinite() || !vertical.isFinite()) return
        advanceTilt(horizontal.coerceIn(-1f, 1f) * 5f, vertical.coerceIn(-1f, 1f) * 5f, seconds)
    }

    /** Velocities are in maze cells per second, independent of screen size and sensor cadence. */
    fun advanceTilt(horizontal: Float, vertical: Float, seconds: Float) {
        if (!horizontal.isFinite() || !vertical.isFinite() || !seconds.isFinite() || seconds <= 0f) return
        val dt = seconds.coerceAtMost(.10f)
        val vx = horizontal.coerceIn(-HOME_MAZE_MAX_SPEED, HOME_MAZE_MAX_SPEED)
        val vy = vertical.coerceIn(-HOME_MAZE_MAX_SPEED, HOME_MAZE_MAX_SPEED)
        val diagonalLimit = HOME_MAZE_MAX_SPEED / max(HOME_MAZE_MAX_SPEED, sqrt(vx * vx + vy * vy))
        val dx = vx * dt * diagonalLimit
        val dy = vy * dt * diagonalLimit
        val steps = ceil(max(abs(dx), abs(dy)) / (RADIUS * .6f)).toInt().coerceAtLeast(1)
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
            (floor(y - RADIUS).toInt()..floor(y + RADIUS).toInt()).all { row ->
                if (board.isOpen(column, row)) true else {
                    val dx = x - x.coerceIn(column.toFloat(), column + 1f)
                    val dy = y - y.coerceIn(row.toFloat(), row + 1f)
                    dx * dx + dy * dy >= RADIUS * RADIUS
                }
            }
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


private const val HOME_MAZE_MAX_SPEED = 10f

/** Dead zone rejects rest noise; the first part responds early and progressively opens into the fast range. */
internal fun homeMazeTiltSpeed(gravity: Float): Float {
    val tilt = ((abs(gravity) - .12f) / 2.48f).coerceIn(0f, 1f)
    val speed = HOME_MAZE_MAX_SPEED * (.50f * sqrt(tilt) + .50f * tilt * tilt)
    return if (gravity < 0f) -speed else speed
}

internal class HomeTiltDrive {
    private var lastTime: Long? = null
    private var x = 0f
    private var y = 0f

    fun sample(now: Long, rawX: Float, rawY: Float, advance: (Float, Float, Float) -> Unit) {
        if (!rawX.isFinite() || !rawY.isFinite()) return
        val before = lastTime
        val dt = if (before == null) 0f else (now - before) / 1_000_000_000f
        if (before == null || dt > .25f) {
            lastTime = now
            x = 0f
            y = 0f
            return
        }
        if (dt < .016f) return
        lastTime = now
        val blend = 1f - exp(-dt / .050f)
        x += (rawX - x) * blend
        y += (rawY - y) * blend
        val vx = homeMazeTiltSpeed(x)
        val vy = homeMazeTiltSpeed(y)
        if (vx != 0f || vy != 0f) advance(vx, vy, dt)
    }
}
