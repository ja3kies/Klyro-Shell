package com.oryn.terminal.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.HomeWorkspaceSessionCounts
import com.oryn.terminal.R

/** Navigation stays near the session and is available without a PTY. */
@Composable
internal fun KlyroHomeDestinations(
    workspaceName: String,
    onWorkspaces: () -> Unit,
    onPlugins: () -> Unit,
    onSettings: () -> Unit,
    workspaceSessions: HomeWorkspaceSessionCounts = HomeWorkspaceSessionCounts(0, 0),
    onLearn: (() -> Unit)? = null
) {
    val ui = LocalKlyroColors.current
    val inProgress = workspaceSessions.open.takeIf { it > 0 }?.let {
        pluralStringResource(R.plurals.home_workspace_open, it, it)
    }
    val retained = workspaceSessions.retained.takeIf { it > 0 }?.let {
        pluralStringResource(R.plurals.home_workspace_retained, it, it)
    }
    val sessions = listOfNotNull(inProgress, retained).joinToString(" · ").ifEmpty { null }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
        color = ui.sheet,
        contentColor = ui.foreground
    ) {
        Column {
            HomeDestination(
                title = "Workspaces",
                subtitle = workspaceName,
                detail = sessions,
                icon = R.drawable.hugeicons_folder_01,
                onClickLabel = "Open workspaces",
                onClick = onWorkspaces,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = KlyroUiMetrics.spaceMd),
                color = ui.key
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Let labels wrap onto their own row before accessibility font
                // sizes or split-screen widths can make the controls unreadable.
                if (KlyroHomeLayoutPolicy.stackDestinations(
                        maxWidth.value, LocalConfiguration.current.screenHeightDp, LocalDensity.current.fontScale
                    ) || (onLearn != null && maxWidth < 420.dp)) {
                    Column {
                        HomeDestination("Plugins", R.drawable.hugeicons_puzzle,
                            "Open Klyro plugins", onPlugins, Modifier.fillMaxWidth())
                        if (onLearn != null) HomeDestination(
                            stringResource(R.string.learn_title), R.drawable.hugeicons_clipboard_list,
                            stringResource(R.string.learn_open), onLearn, Modifier.fillMaxWidth()
                        )
                        HomeDestination("Settings", R.drawable.hugeicons_settings_01,
                            "Open Klyro settings", onSettings, Modifier.fillMaxWidth())
                    }
                } else {
                    Row {
                        HomeDestination("Plugins", R.drawable.hugeicons_puzzle,
                            "Open Klyro plugins", onPlugins, Modifier.weight(1f))
                        if (onLearn != null) HomeDestination(
                            stringResource(R.string.learn_title), R.drawable.hugeicons_clipboard_list,
                            stringResource(R.string.learn_open), onLearn, Modifier.weight(1f)
                        )
                        HomeDestination("Settings", R.drawable.hugeicons_settings_01,
                            "Open Klyro settings", onSettings, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDestination(
    title: String,
    icon: Int,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null
) {
    val ui = LocalKlyroColors.current
    Row(
        modifier = modifier
            .heightIn(min = if (subtitle == null) KlyroUiMetrics.minTouch else KlyroUiMetrics.workspaceRow)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = KlyroUiMetrics.spaceMd, vertical = KlyroUiMetrics.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), null, modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ui.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = ui.muted)
            }
        }
        if (subtitle != null) {
            Icon(
                painterResource(R.drawable.hugeicons_chevron_right), null,
                tint = ui.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
            )
        }
    }
}
