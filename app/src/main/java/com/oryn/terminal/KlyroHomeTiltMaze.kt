package com.oryn.terminal

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
    fun refreshBall() {
        ball = Offset(game.x, game.y)
        if (board !== game.board) board = game.board
    }

    DisposableEffect(context, view, active, game) {
        val manager = if (active) context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager else null
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private val drive = HomeTiltDrive()
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y) = homeMazeScreenTilt(event.values[0], event.values[1], view.display?.rotation ?: Surface.ROTATION_0)
                drive.sample(event.timestamp, x, y) { vx, vy, dt ->
                    game.advanceTilt(vx, vy, dt)
                    refreshBall()
                }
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
            game.advance(x, y, .05f)
            refreshBall()
        }
        return true
    }
    val corridor = remember(background, foreground) { lerp(background, foreground, .045f) }
    val wall = remember(background, corridor, foreground) { homeMazeWall(background, corridor, foreground) }
    Box(Modifier.fillMaxSize().then(if (active) Modifier.semantics {
        contentDescription = description
        customActions = listOf(
            CustomAccessibilityAction(left) { nudge(-1f, 0f) },
            CustomAccessibilityAction(right) { nudge(1f, 0f) },
            CustomAccessibilityAction(up) { nudge(0f, -1f) },
            CustomAccessibilityAction(down) { nudge(0f, 1f) }
        )
    } else Modifier).drawWithCache {
        val cell = min((size.width - 32.dp.toPx()).coerceAtLeast(0f) / HomeTiltMaze.WIDTH,
            size.height * .56f / HomeTiltMaze.HEIGHT)
        val width = cell * HomeTiltMaze.WIDTH
        val height = cell * HomeTiltMaze.HEIGHT
        val origin = Offset((size.width - width) / 2f, (size.height - height) * .54f)
        val wallStroke = Stroke((cell * .075f).coerceIn(.9.dp.toPx(), 1.65.dp.toPx()), cap = StrokeCap.Square)
        val lines = Path()
        val open = Path()
        val layout = board
        for (row in 0 until HomeTiltMaze.HEIGHT) {
            for (col in 0 until HomeTiltMaze.WIDTH) {
                if (!layout.isOpen(col, row)) continue
                val x0 = origin.x + col * cell
                val y0 = origin.y + row * cell
                val x1 = x0 + cell
                val y1 = y0 + cell
                open.addRect(Rect(x0, y0, x1, y1))
                if (!layout.isOpen(col, row - 1)) {
                    lines.moveTo(x0, y0)
                    lines.lineTo(x1, y0)
                }
                if (!layout.isOpen(col, row + 1)) {
                    lines.moveTo(x0, y1)
                    lines.lineTo(x1, y1)
                }
                if (!layout.isOpen(col - 1, row)) {
                    lines.moveTo(x0, y0)
                    lines.lineTo(x0, y1)
                }
                if (col < HomeTiltMaze.WIDTH - 1 && !layout.isOpen(col + 1, row)) {
                    lines.moveTo(x1, y0)
                    lines.lineTo(x1, y1)
                }
            }
        }
        val goal = origin + Offset((layout.exit.first + .5f) * cell, (layout.exit.second + .5f) * cell)
        onDrawBehind {
            drawRect(background)
            if (cell <= 0f) return@onDrawBehind
            // The maze is drawn on the cover itself, with no solid panel behind the walls.
            drawPath(open, corridor)
            drawPath(lines, wall, style = wallStroke)
            drawCircle(wall, cell * .28f, goal, style = Stroke(wallStroke.width))
            val center = origin + ball * cell
            drawCircle(wall, cell * .26f, center)
            drawCircle(accent, cell * .17f, center)
        }
    })
}

/** Wall boundaries remain legible even when the selected accent is close to the track. */
private fun homeMazeWall(background: Color, track: Color, foreground: Color): Color {
    val surface = background.luminance() + .05f
    val corridor = track.luminance() + .05f
    fun contrast(color: Color): Float {
        val light = color.luminance() + .05f
        return minOf(maxOf(light, surface) / minOf(light, surface),
            maxOf(light, corridor) / minOf(light, corridor))
    }

    val ink = if (contrast(foreground) >= 3f) foreground else
        if (contrast(Color.Black) > contrast(Color.White)) Color.Black else Color.White
    for (step in 2..12) {
        val wall = lerp(track, ink, step / 12f)
        if (contrast(wall) >= 3f) return wall
    }
    return ink
}
