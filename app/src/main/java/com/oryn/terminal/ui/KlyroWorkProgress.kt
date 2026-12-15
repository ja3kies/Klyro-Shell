package com.oryn.terminal.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oryn.terminal.rememberHomeMotionEnabled
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos

/** Local feedback for a running operation. Null means the work has no measurable total. */
@Composable
internal fun KlyroWorkProgress(
    phase: String,
    fraction: Float? = null,
    detail: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalKlyroColors.current
    val known = fraction?.takeIf { it.isFinite() && it in 0f..1f }
    val motion = rememberHomeMotionEnabled()
    val showActivity = remember { mutableStateOf(false) }
    val phaseAlpha = remember { Animatable(1f) }
    val previousPhase = remember { mutableStateOf(phase) }
    LaunchedEffect(phase, motion) {
        val changed = previousPhase.value != phase
        previousPhase.value = phase
        if (motion && changed) {
            phaseAlpha.snapTo(.76f)
            phaseAlpha.animateTo(1f, tween(150))
        } else {
            phaseAlpha.snapTo(1f)
        }
    }
    // Changing the phase or fraction does not restart this delay.
    LaunchedEffect(Unit) {
        delay(1_000)
        showActivity.value = true
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
        ) {
            // Animate paint only: keep one label, its layout and its live region.
            Text(phase, Modifier.weight(1f, fill = false).graphicsLayer {
                alpha = if (motion) phaseAlpha.value else 1f
            }.semantics {
                liveRegion = LiveRegionMode.Polite
                if (known == null) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }, style = MaterialTheme.typography.titleSmall, color = colors.foreground)
            // Reserve the footprint from the start to keep wrapped titles and actions still.
            Box(Modifier.size(width = 20.dp, height = 12.dp)) {
                if (showActivity.value) WorkActivityDots(colors.muted, motion)
            }
        }
        if (known != null) {
            LinearProgressIndicator(progress = { known }, modifier = Modifier.fillMaxWidth(),
                color = colors.accent, trackColor = colors.tile)
        }
        detail?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = colors.muted
            )
        }
    }
}

@Composable
private fun WorkActivityDots(ink: Color, animate: Boolean) {
    val cycle = if (animate) {
        rememberInfiniteTransition(label = "Work activity").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1_800, easing = LinearEasing)),
            label = "Activity dot pulse"
        )
    } else null
    Canvas(Modifier.size(width = 20.dp, height = 12.dp).testTag("klyro_work_activity")) {
        for (index in 0..2) {
            // Read the animation state only in the draw phase; never remeasure the sheet.
            val strength = cycle?.value?.let { frame ->
                (0.5 + 0.5 * cos(2 * PI * (frame - index * 0.19))).toFloat()
            } ?: .6f
            drawCircle(
                color = ink.copy(alpha = ink.alpha * (.48f + .42f * strength)),
                radius = (1.45f + .35f * strength).dp.toPx(),
                center = Offset(size.width * (.2f + .3f * index), size.height * .5f)
            )
        }
    }
}
