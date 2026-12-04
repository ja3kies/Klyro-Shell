package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import com.oryn.terminal.R
import com.oryn.terminal.rememberHomeMotionEnabled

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
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
        Text(phase, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleSmall, color = colors.foreground)
        if (known != null) {
            LinearProgressIndicator(progress = { known }, modifier = Modifier.fillMaxWidth(),
                color = colors.accent, trackColor = colors.tile)
        } else if (motion) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent, trackColor = colors.tile)
        } else {
            // With animations disabled, the visible phase remains useful without a looping bar.
            Text(stringResource(R.string.work_progress_active),
                Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
                style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted) }
    }
}
