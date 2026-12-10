package com.oryn.terminal.ui

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.oryn.terminal.R

@Composable
internal fun KlyroSettingsControl(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    @DrawableRes indicator: Int? = null,
    expanded: Boolean? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val state = expanded?.let {
        stringResource(if (it) R.string.appearance_expanded else R.string.appearance_collapsed)
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
            .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (state != null) stateDescription = state }
            .padding(horizontal = KlyroUiMetrics.spaceSm, vertical = KlyroUiMetrics.spaceSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
    ) {
        icon?.let {
            Icon(painterResource(it), null, tint = colors.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
            Text(title, color = if (enabled) colors.foreground else colors.muted,
                style = MaterialTheme.typography.titleSmall)
            summary?.let { Text(it, color = colors.muted, style = MaterialTheme.typography.bodySmall) }
        }
        val trailing = indicator ?: when (expanded) {
            true -> R.drawable.hugeicons_arrow_up_02
            false -> R.drawable.hugeicons_arrow_down_02
            null -> null
        }
        trailing?.let {
            Icon(painterResource(it), null, tint = colors.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        }
    }
}
