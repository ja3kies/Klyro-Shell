package com.oryn.terminal.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import com.oryn.terminal.R
import androidx.compose.ui.semantics.semantics

/** Quiet grouped settings: one surface per subject, rather than per control. */
@Composable
internal fun KlyroAppearanceGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalKlyroColors.current
    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
        Text(title, color = colors.foreground, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = KlyroUiMetrics.spaceXs).semantics { heading() })
        Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                content = content
            )
        }
    }
}


/** Appearance chrome is independent of the selected accent; previews keep their own true palettes. */
internal fun KlyroColors.neutralAppearance(): KlyroColors {
    if (accentId.startsWith("mono-")) return this
    return if (dark) copy(
        background = Color(0xFF101010), chrome = Color(0xFF151515), sheet = Color(0xFF171717),
        tile = Color(0xFF222222), key = Color(0xFF303030),
        foreground = Color(0xFFF6F6F6), muted = Color(0xFFB8B8B8)
    ) else copy(
        background = Color(0xFFF4F4F4), chrome = Color.White, sheet = Color.White,
        tile = Color(0xFFF3F3F3), key = Color(0xFFE7E7E7),
        foreground = Color(0xFF151515), muted = Color(0xFF565656)
    )
}

@Composable
internal fun KlyroAppearanceDisclosure(
    expanded: Boolean, fromHome: Boolean, motionEnabled: Boolean, onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val rotation by animateFloatAsState(
        if (expanded) 90f else 0f, if (motionEnabled) tween(180) else snap(),
        label = "appearance-advanced-disclosure"
    )
    val state = stringResource(if (expanded) R.string.appearance_expanded else R.string.appearance_collapsed)
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state },
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner)
    ) {
        Row(
            Modifier.padding(KlyroUiMetrics.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                Text(stringResource(R.string.appearance_advanced), color = colors.foreground,
                    style = MaterialTheme.typography.titleSmall)
                Text(stringResource(if (fromHome) R.string.appearance_advanced_home_summary
                    else R.string.appearance_advanced_summary), color = colors.muted,
                    style = MaterialTheme.typography.bodySmall)
            }
            Icon(painterResource(R.drawable.hugeicons_chevron_right), null, tint = colors.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall).rotate(rotation))
        }
    }
}
