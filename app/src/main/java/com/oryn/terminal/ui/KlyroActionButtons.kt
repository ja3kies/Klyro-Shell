package com.oryn.terminal.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.oryn.terminal.R

/** One leading action per decision surface; navigation and selection use their own controls. */
@Composable
internal fun KlyroPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalKlyroColors.current
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch),
        enabled = enabled,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        content = content
    )
}

/** Use only at the final confirmation, not to open a destructive review. */
@Composable
internal fun KlyroDestructiveConfirmation(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalKlyroColors.current
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch),
        enabled = enabled,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.dangerContainer, contentColor = colors.danger
        ),
        content = content
    )
}

/** The label remains visible and the arrow signals that the app will hand off to another surface. */
@Composable
internal fun KlyroExternalLink(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKlyroColors.current
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch),
        colors = ButtonDefaults.textButtonColors(contentColor = colors.foreground)
    ) {
        Text(label, Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(KlyroUiMetrics.spaceXs))
        Icon(painterResource(R.drawable.hugeicons_arrow_up_right_01), null,
            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
    }
}
