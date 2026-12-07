package com.oryn.terminal.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
            title = { Text("Close ${sessionName.ifBlank { "session" }}?") },
            text = {
                Text(
                    consequence,
                    color = colors.foreground
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.dangerContainer, contentColor = colors.danger
                    )
                ) { Text("Close session", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text("Keep session") }
            }
        )
    }
}
