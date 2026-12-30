package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroHealthReport

@Composable
internal fun KlyroFolderAccessSummary(count: Int) {
    val colors = LocalKlyroColors.current
    val connected = count > 0
    val failed = count < -1
    val label = when {
        count == -1 -> "Checking connected folders…"
        failed -> "Folders unavailable; reconnect and retry"
        count == 0 -> "No folder connected"
        count == 1 -> "1 folder connected"
        else -> "$count folders connected"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceXs),
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(R.drawable.hugeicons_folder_01), contentDescription = null,
            tint = if (failed) colors.danger else if (connected) colors.readyInk else colors.muted,
            modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
        Text(label, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            fontWeight = FontWeight.SemiBold, color = colors.foreground)
    }
}

@Composable
internal fun settingsSectionTitle(section: String, updateHistory: Boolean): String = stringResource(when (section) {
    "appearance" -> R.string.settings_route_appearance
    "launcher-icons" -> R.string.launcher_icon_page
    "keyboard" -> R.string.settings_route_keyboard
    "files" -> R.string.settings_route_files
    "diagnostics" -> R.string.settings_route_diagnostics
    "freeze" -> R.string.settings_route_freeze
    "about" -> R.string.settings_route_about
    "updates" -> if (updateHistory) R.string.updates_history else R.string.updates_title
    else -> R.string.settings_route_home
})

@Composable
internal fun KlyroEnvironmentVerdict(
    phase: KlyroHealthReport.Phase,
    lastCheck: KlyroHealthReport.Check?
) {
    val colors = LocalKlyroColors.current
    val title = when (phase) {
        KlyroHealthReport.Phase.MISSING -> R.string.health_setup_missing
        KlyroHealthReport.Phase.INSPECTION_FAILED -> R.string.health_inspection_failed
        KlyroHealthReport.Phase.INSTALLING -> R.string.health_installing
        KlyroHealthReport.Phase.CHECKING -> R.string.health_checking
        KlyroHealthReport.Phase.UNCHECKED -> R.string.health_unchecked
        KlyroHealthReport.Phase.PROBE_FAILED -> R.string.health_probe_failed
        KlyroHealthReport.Phase.READY_WITH_WARNINGS -> R.string.health_warning
        KlyroHealthReport.Phase.READY -> R.string.health_ready
    }
    val details = when (phase) {
        KlyroHealthReport.Phase.MISSING -> R.string.health_setup_missing_help
        KlyroHealthReport.Phase.INSPECTION_FAILED -> R.string.health_inspection_failed_help
        KlyroHealthReport.Phase.INSTALLING -> R.string.health_installing_help
        KlyroHealthReport.Phase.CHECKING -> R.string.health_checking_help
        else -> R.string.health_scope
    }
    val locale = LocalConfiguration.current.locales[0]
    val checkedAt = remember(lastCheck, locale) {
        lastCheck?.let {
            java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT, java.text.DateFormat.SHORT, locale
            ).format(java.util.Date(it.completedAtMillis))
        }
    }
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium,
            color = if (phase == KlyroHealthReport.Phase.READY) colors.readyInk else colors.foreground)
        Text(stringResource(details), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        if (checkedAt != null) {
            Text(stringResource(R.string.health_last_check, checkedAt),
                style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}

@Composable
internal fun SettingsRowLink(
    title: String,
    subtitle: String,
    icon: Int,
    expanded: Boolean? = null,
    onClick: () -> Unit
) {
    KlyroActionRow(label = title, subtitle = subtitle, icon = icon, onClick = onClick,
        trailing = true, iconWell = false, expanded = expanded)
}

@Composable
internal fun SettingsListDivider() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(start = 48.dp),
        color = LocalKlyroColors.current.muted.copy(alpha = .16f)
    )
}

@Composable
internal fun klyroSegmentColors() = SegmentedButtonDefaults.colors(
    activeContainerColor = LocalKlyroColors.current.sheet,
    activeContentColor = LocalKlyroColors.current.foreground,
    activeBorderColor = LocalKlyroColors.current.accent,
    inactiveContainerColor = LocalKlyroColors.current.tile,
    inactiveContentColor = LocalKlyroColors.current.muted,
    inactiveBorderColor = LocalKlyroColors.current.muted.copy(alpha = .35f)
)
