package com.oryn.terminal.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import androidx.compose.ui.text.font.FontWeight

/** One consistent, honest session-close confirmation across every session surface. */
@Composable
internal fun KlyroCloseSessionDialog(
    sessionName: String,
    sessionRunning: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val consequence = if (sessionRunning)
        "Stops the shell and its running commands. Other sessions stay open."
    else "Clears this session’s retained output. Other sessions stay open."
    KlyroModalTheme {
        KlyroDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.sheet,
            title = { Text(stringResource(R.string.session_close_title, sessionName.ifBlank { stringResource(R.string.session_default_name) })) },
            text = {
                Text(
                    consequence,
                    color = colors.foreground
                )
            },
            confirmButton = {
                KlyroDestructiveConfirmation(onClick = onConfirm) {
                    Text(stringResource(R.string.session_close_action), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                KlyroModalQuietButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.session_keep)) }
            }
        )
    }
}
