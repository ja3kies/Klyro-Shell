package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.oryn.terminal.R

/**
 * Always-visible way to reach the pinned-command page. The previous page
 * indicator was a non-interactive dot row and the only switch lived in the
 * overflow menu, so most users never found their pinned commands.
 *
 * The switch lives in the terminal tab strip, which is already present in
 * every layout. That keeps the terminal viewport height unchanged while the
 * label and selected state make both keyboard pages discoverable.
 */
@Composable
internal fun KlyroKeyboardModeSwitch(
    pinnedVisible: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
val colors = LocalKlyroColors.current
    val actionLabel = if (pinnedVisible) "Show terminal keys" else "Show pinned commands"
    val visibleLabel = if (pinnedVisible) "Keys" else "Pinned"
    Surface(
        modifier = modifier
            .heightIn(min = KlyroUiMetrics.minTouch)
            .testTag("terminal-keyboard-mode-switch")
            .clickable(
                role = Role.Tab,
                onClickLabel = actionLabel,
                onClick = onToggle
            )
            .semantics {
                contentDescription = actionLabel
                stateDescription = if (pinnedVisible) "Pinned commands shown"
                else "Terminal keys shown"
            },
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        color = if (pinnedVisible) lerp(colors.key, colors.accent, .16f) else colors.key,
        contentColor = if (pinnedVisible) colors.accent else colors.muted
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(
                    if (pinnedVisible) R.drawable.ic_klyro_keyboard_keys
                    else R.drawable.ic_klyro_pin
                ),
                contentDescription = null,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
            )
            Text(
                visibleLabel,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
