package com.oryn.terminal

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

private val homeTiltMazeSaver = Saver<HomeTiltMaze, FloatArray>(
    save = { it.save() },
    restore = { HomeTiltMaze.restore(it) }
)

@Composable
internal fun rememberHomeTiltMaze(): HomeTiltMaze = rememberSaveable(saver = homeTiltMazeSaver) { HomeTiltMaze() }

@Composable
internal fun KlyroHomeTiltMaze(
    game: HomeTiltMaze,
    background: Color,
    accent: Color,
    foreground: Color,
    active: Boolean
) {
    val context = LocalContext.current
    val view = LocalView.current
    var ball by remember(game) { mutableStateOf(Offset(game.x, game.y)) }
    var board by remember(game) { mutableStateOf(game.board) }
    fun advance(horizontal: Float, vertical: Float, dt: Float) {
        game.advance(horizontal, vertical, dt)
        ball = Offset(game.x, game.y)
        if (board !== game.board) board = game.board
    }

    DisposableEffect(context, view, active, game) {
        val manager = if (active) context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager else null
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var last = 0L
            private var tilt = Offset.Zero
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                val now = event.timestamp
                val elapsed = (now - last) / 1_000_000_000f
                if (last == 0L || elapsed > .25f) {
                    tilt = Offset.Zero
                    last = now
                    return
                }
                if (elapsed < .032f) return
                last = now
                val (x, y) = homeMazeScreenTilt(event.values[0], event.values[1], view.display?.rotation ?: Surface.ROTATION_0)
                tilt += (Offset(x, y) - tilt) * .32f
                fun axis(value: Float): Float = if (abs(value) < .24f) 0f else value / 4f
                val horizontal = axis(tilt.x)
                val vertical = axis(tilt.y)
                if (horizontal != 0f || vertical != 0f) advance(horizontal, vertical, elapsed)
            }
        }
        if (sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { if (sensor != null) manager?.unregisterListener(listener) }
    }

    val description = stringResource(R.string.home_tilt_maze_description)
    val left = stringResource(R.string.home_tilt_maze_left)
    val right = stringResource(R.string.home_tilt_maze_right)
    val up = stringResource(R.string.home_tilt_maze_up)
    val down = stringResource(R.string.home_tilt_maze_down)
    fun nudge(x: Float, y: Float): Boolean {
        if (!active) return false
        val before = game.board
        repeat(4) {
            if (game.board !== before) return true
            advance(x, y, .05f)
        }
        return true
    }
    val track = remember(background, accent) { lerp(background, accent, .07f) }
    val wall = remember(track, foreground) { homeMazeWall(track, foreground) }
    Canvas(Modifier.fillMaxSize().then(if (active) Modifier.semantics {
        contentDescription = description
        customActions = listOf(
            CustomAccessibilityAction(left) { nudge(-1f, 0f) },
            CustomAccessibilityAction(right) { nudge(1f, 0f) },
            CustomAccessibilityAction(up) { nudge(0f, -1f) },
            CustomAccessibilityAction(down) { nudge(0f, 1f) }
        )
    } else Modifier)) {
        drawRect(background)
        val cell = min((size.width - 32.dp.toPx()).coerceAtLeast(0f) / HomeTiltMaze.WIDTH,
            size.height * .52f / HomeTiltMaze.HEIGHT)
        if (cell <= 0f) return@Canvas
        val width = cell * HomeTiltMaze.WIDTH
        val height = cell * HomeTiltMaze.HEIGHT
        val origin = Offset((size.width - width) / 2f, (size.height - height) * .54f)
        val round = CornerRadius(cell * .18f)
        drawRoundRect(wall, origin, Size(width, height), round)
        for (row in 0 until HomeTiltMaze.HEIGHT) {
            var col = 0
            while (col < HomeTiltMaze.WIDTH) {
                if (!board.isOpen(col, row)) { col++; continue }
                val start = col++
                while (col < HomeTiltMaze.WIDTH && board.isOpen(col, row)) col++
                drawRect(track, origin + Offset(start * cell, row * cell), Size((col - start) * cell, cell))
            }
        }
        val goal = origin + Offset((board.exit.first + .5f) * cell, (board.exit.second + .5f) * cell)
        drawCircle(foreground, cell * .32f, goal, style = Stroke(cell * .10f))
        val center = origin + ball * cell
        drawCircle(foreground, cell * .27f, center)
        drawCircle(accent, cell * .17f, center)
    }
}


/** Wall boundaries remain legible even when the selected accent is close to the track. */
private fun homeMazeWall(track: Color, foreground: Color): Color {
    val backgroundLight = track.luminance() + .05f
    fun contrast(color: Color): Float {
        val light = color.luminance() + .05f
        return maxOf(light, backgroundLight) / minOf(light, backgroundLight)
    }

    val ink = if (contrast(foreground) >= 3f) foreground else
        if (contrast(Color.Black) > contrast(Color.White)) Color.Black else Color.White
    for (step in 2..12) {
        val wall = lerp(track, ink, step / 12f)
        if (contrast(wall) >= 3f) return wall
    }
    return ink
}
