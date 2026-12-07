package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Box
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
    textContentColor: Color = LocalKlyroColors.current.foreground,
    properties: DialogProperties = DialogProperties()
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = {
            Box(Modifier.semantics(mergeDescendants = true) { heading() }) {
                ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp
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
