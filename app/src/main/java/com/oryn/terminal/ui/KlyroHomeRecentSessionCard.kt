package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.HomeRecentSession
import com.oryn.terminal.R

/** Context for the Home resume action; this card describes the same active tab. */
@Composable
internal fun KlyroHomeRecentSessionCard(recent: HomeRecentSession, directory: String?) {
    val colors = LocalKlyroColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("home-current-session-summary"),
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Current session", color = colors.muted,
                style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.hugeicons_terminal), null,
                    tint = colors.accent, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(recent.title, color = colors.foreground,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(directory ?: recent.workspace, color = colors.muted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (recent.finished) Text("Output retained", color = colors.muted,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
