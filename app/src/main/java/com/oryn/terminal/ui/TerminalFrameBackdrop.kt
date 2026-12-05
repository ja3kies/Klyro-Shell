package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.sin

private const val FRAME_MOTIF = "terminal_frame_motif"

@Composable
private fun rememberFramePrefs(): SharedPreferences {
    val context = LocalContext.current
    return remember(context) { context.getSharedPreferences("klyro_terminal_frame", Context.MODE_PRIVATE) }
}

@Composable
internal fun rememberTerminalFrameMotif(): State<TerminalFrameMotif> {
    val prefs = rememberFramePrefs()
    fun read() = TerminalFrameMotif.fromStorage(prefs.getString(FRAME_MOTIF, null))
    val motif = remember(prefs) { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == FRAME_MOTIF) motif.value = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        motif.value = read()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return motif
}

private fun TerminalFrameMotif.labelRes() = when (this) {
    TerminalFrameMotif.OFF -> R.string.terminal_frame_solid
    TerminalFrameMotif.CIRCLES -> R.string.terminal_frame_circles
    TerminalFrameMotif.SNOW -> R.string.terminal_frame_snow
    TerminalFrameMotif.ZIGZAGS -> R.string.terminal_frame_zigzags
    TerminalFrameMotif.MAZE -> R.string.terminal_frame_maze
}

@Composable
internal fun TerminalFrameMotifPicker() {
    val prefs = rememberFramePrefs()
    val motif by rememberTerminalFrameMotif()
    var expanded by remember { mutableStateOf(false) }
    val (menuFocus, restoreMenuFocus) = rememberKlyroMenuFocusReturn()
    val expandedStatus = stringResource(if (expanded) R.string.klyro_menu_expanded else R.string.klyro_menu_collapsed)
    fun dismissMenu() {
        expanded = false
        restoreMenuFocus()
    }
    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                .focusRequester(menuFocus).semantics { stateDescription = expandedStatus }
        ) {
            Text(stringResource(R.string.terminal_frame_current, stringResource(motif.labelRes())))
        }
        KlyroAnchoredMenu(
            title = stringResource(R.string.terminal_frame_menu_title),
            expanded = expanded,
            onDismissRequest = ::dismissMenu,
            singleChoice = true
        ) {
            TerminalFrameMotif.entries.forEach { option ->
                KlyroMenuChoice(
                    label = stringResource(option.labelRes()),
                    selected = option == motif,
                    onClick = {
                        prefs.edit().putString(FRAME_MOTIF, option.id).apply()
                        dismissMenu()
                    }
                )
            }
        }
    }
}

/** Draw reads phase directly; changes never recompose TerminalPane or invalidate its AndroidView. */
@Composable
internal fun rememberTerminalFramePhase(running: Boolean): FloatState {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        phase.floatValue = 0f
        if (!running) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            delay(40)
            withFrameNanos { now ->
                phase.floatValue = ((now - start) % 40_000_000_000L).toFloat() / 1_000_000_000f
            }
        }
    }
    return phase
}

/** Both render targets observe one layout anchor and one frame clock. No terminal content is sampled. */
internal class TerminalFrameScene(
    val motif: TerminalFrameMotif,
    val phase: FloatState,
    val ink: Color,
    val background: Color,
    private val anchor: MutableState<Rect?>
) {
    val bounds: Rect? get() = anchor.value

    fun onPositioned(coordinates: LayoutCoordinates) {
        val origin = coordinates.positionInRoot()
        anchor.value = Rect(origin, Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
    }
}

/**
 * Anchor the sharp scene at the dock and reserve a narrow continuation below it.
 * The opaque dock covers its part; the remaining band shows the same frame.
 */
internal fun Modifier.terminalDockBackdrop(scene: TerminalFrameScene?, glassEnabled: Boolean): Modifier {
    if (scene == null || scene.motif == TerminalFrameMotif.OFF) return this
    return then(if (scene.motif.useDockBlur(glassEnabled, android.os.Build.VERSION.SDK_INT)) {
        Modifier.onGloballyPositioned(scene::onPositioned)
    } else Modifier)
        .terminalFrameBackdrop(scene)
        .padding(bottom = 8.dp)
}

/** Draw the dock scene, or an exact crop of it for the dock's isolated blur target. */
internal fun Modifier.terminalFrameBackdrop(
    scene: TerminalFrameScene,
    sampleAt: State<Offset?>? = null
): Modifier {
    if (scene.motif == TerminalFrameMotif.OFF) return this
    return drawWithCache {
        val motif = scene.motif
        val sceneBounds = if (sampleAt == null) null else scene.bounds
        val sample = sampleAt?.value
        if (sampleAt != null && (sceneBounds == null || sample == null)) {
            return@drawWithCache onDrawBehind { }
        }
        val origin = if (sceneBounds != null && sample != null) sample - sceneBounds.topLeft else Offset.Zero
        val sceneWidth = sceneBounds?.width ?: size.width
        val pitch = motif.pitchDp(sceneWidth / density).dp.toPx()
        // Keep the scale and origins identical in the sharp and blurred layers.
        val tile = maxOf(pitch, sceneWidth / (sceneWidth / pitch).toInt().coerceAtLeast(1))
        val line = if (motif == TerminalFrameMotif.SNOW) 2.5.dp.toPx() else 3.2.dp.toPx()
        val pathStroke = Stroke(line)
        val tint = scene.ink.copy(alpha = .24f)
        val tilePath = when (motif) {
            TerminalFrameMotif.MAZE -> frameMazeTile(tile)
            TerminalFrameMotif.ZIGZAGS -> Path().apply {
                moveTo(0f, tile * .66f)
                lineTo(tile / 2f, tile * .34f)
                lineTo(tile, tile * .66f)
            }
            else -> null
        }
        val firstColumn = terminalFrameTile(origin.x, tile) - 1
        val lastColumn = terminalFrameTile(origin.x + size.width, tile) + 1
        val firstRow = terminalFrameTile(origin.y, tile) - 1
        val lastRow = terminalFrameTile(origin.y + size.height, tile) + 1
        onDrawBehind {
            // Replace the sharp copy behind this one when rendering an API 31+
            // glass sample. The foreground controls are not part of this layer.
            if (sampleAt != null) drawRect(scene.background)
            val time = scene.phase.floatValue / 40f
            clipRect {
                translate(left = -origin.x, top = -origin.y) {
                    for (col in firstColumn..lastColumn) {
                        val sign = if (col % 2 == 0) 1f else -1f
                        val travel = when (motif) {
                            TerminalFrameMotif.SNOW -> time * 10f
                            TerminalFrameMotif.CIRCLES -> time * 8f * sign
                            TerminalFrameMotif.MAZE -> time * 6f
                            else -> 0f
                        }
                        val whole = floor(travel).toInt()
                        for (row in firstRow..lastRow) {
                            val stagger = if (col % 2 == 0) .5f else 0f
                            val y = (row + travel - whole + stagger) * tile
                            val x = col * tile
                            when (motif) {
                                TerminalFrameMotif.CIRCLES, TerminalFrameMotif.SNOW -> {
                                    val sway = sin((time + (row - whole) * .5f + col * .23f) * 2f * Math.PI.toFloat())
                                    val cx = x + tile * sway * .22f
                                    val cy = y + tile / 2
                                    if (motif == TerminalFrameMotif.CIRCLES) {
                                        drawCircle(tint, tile * (.20f + .06f * sway), Offset(cx, cy))
                                    } else {
                                        drawFrameSnowflake(tint, cx, cy, tile * .24f, line)
                                    }
                                }
                                TerminalFrameMotif.ZIGZAGS -> {
                                    val shift = ((time * 9f + if (row % 2 == 0) 0f else .5f) % 1f) * tile
                                    translate(x + shift, row * tile) {
                                        tilePath?.let { drawPath(it, tint, style = pathStroke) }
                                    }
                                }
                                TerminalFrameMotif.MAZE -> translate(x, y - stagger * tile) {
                                    tilePath?.let { drawPath(it, tint, style = pathStroke) }
                                }
                                TerminalFrameMotif.OFF -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A seamless ornamental meander; the playable maze on Home is separate. */
private fun frameMazeTile(tile: Float) = Path().apply {
    val u = tile / 8f
    moveTo(0f, 4 * u)
    lineTo(2 * u, 4 * u)
    lineTo(2 * u, 2 * u)
    lineTo(6 * u, 2 * u)
    lineTo(6 * u, 6 * u)
    lineTo(4 * u, 6 * u)
    lineTo(4 * u, 4 * u)
    lineTo(tile, 4 * u)
    moveTo(0f, 7 * u)
    lineTo(3 * u, 7 * u)
    lineTo(3 * u, 8 * u)
    moveTo(3 * u, 0f)
    lineTo(3 * u, u)
}

private fun DrawScope.drawFrameSnowflake(color: Color, x: Float, y: Float, radius: Float, stroke: Float) {
    drawLine(color, Offset(x, y - radius), Offset(x, y + radius), stroke)
    val cross = radius * 0.87f
    drawLine(color, Offset(x - cross, y - radius / 2), Offset(x + cross, y + radius / 2), stroke)
    drawLine(color, Offset(x - cross, y + radius / 2), Offset(x + cross, y - radius / 2), stroke)
}
