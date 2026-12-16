package com.oryn.terminal.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties

/** Keeps the platform dialog, focus, and button overflow; shares only the visual hierarchy. */
@Composable
internal fun KlyroDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color = LocalKlyroColors.current.sheet,
    titleContentColor: Color = LocalKlyroColors.current.foreground,
    textContentColor: Color = LocalKlyroColors.current.muted,
    properties: DialogProperties = DialogProperties()
) {
    val colors = LocalKlyroColors.current
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.border(KlyroUiMetrics.modalOutlineWidth, colors.modalOutline,
            RoundedCornerShape(KlyroUiMetrics.modalCorner)),
        dismissButton = dismissButton,
        title = {
            Box(Modifier.semantics(mergeDescendants = true) { heading() }) {
                ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp,
                    lineBreak = androidx.compose.ui.text.style.LineBreak.Simple,
                    hyphens = androidx.compose.ui.text.style.Hyphens.None
                )) { title() }
            }
        },
        text = text,
        shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
        containerColor = containerColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = 0.dp,
        properties = properties
    )
}


/** Surface outline shared with the reference color picker and bottom sheets. */
internal val KlyroColors.modalOutline: Color
    get() = foreground.copy(alpha = if (dark) .24f else .12f)

@Composable
internal fun KlyroModalPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalKlyroColors.current
    Button(onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch), shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        content = content)
}

@Composable
internal fun KlyroModalDangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalKlyroColors.current
    Button(onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch), shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.dangerContainer, contentColor = colors.danger
        ),
        content = content)
}

@Composable
internal fun KlyroModalQuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    TextButton(onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch), shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalKlyroColors.current.muted),
        content = content)
}
