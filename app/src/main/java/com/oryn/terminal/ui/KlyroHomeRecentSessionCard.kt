package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.HomeRecentSession
import com.oryn.terminal.R

/** One Home resume action with the active tab's context in the same target. */
@Composable
internal fun KlyroHomeRecentSessionCard(
    recent: HomeRecentSession,
    directory: String?,
    onResume: () -> Unit
) {
    val colors = LocalKlyroColors.current
    Surface(
        modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Return to terminal", onClick = onResume)
            .testTag("home-current-session-summary"),
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Return to terminal", color = colors.accent,
                style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.hugeicons_terminal), null,
                    tint = colors.accent, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(recent.title, color = colors.foreground,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(recent.workspace, color = colors.muted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (directory != null) Text(directory, color = colors.muted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (recent.finished) Text("Output retained", color = colors.muted,
                        style = MaterialTheme.typography.labelSmall)
                }
                Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
                    tint = colors.accent, modifier = Modifier.size(20.dp))
            }
        }
    }
}
