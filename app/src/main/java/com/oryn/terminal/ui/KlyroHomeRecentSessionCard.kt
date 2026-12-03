package com.oryn.terminal.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.oryn.terminal.HomeRecentSession
import com.oryn.terminal.R

/** One Home resume action with the active tab's context in the same target. */
@Composable
internal fun KlyroHomeRecentSessionCard(
    recent: HomeRecentSession,
    directory: String?,
    selectedWorkspace: String? = null,
    onResume: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val action = stringResource(if (recent.finished) R.string.home_view_saved_output else R.string.home_resume_session)
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onResume)
            .testTag("home-current-session-summary"),
        color = colors.accent,
        contentColor = colors.onAccent,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = KlyroUiMetrics.spaceLg, vertical = KlyroUiMetrics.spaceMd),
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.hugeicons_terminal), null,
                modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                Text(recent.title, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(action, style = MaterialTheme.typography.labelLarge)
                if (recent.workspace != selectedWorkspace) Text(recent.workspace,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (directory != null && directory != "/") Text(directory,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        }
    }
}
