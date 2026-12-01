package com.oryn.terminal.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
    onConfirm: () -> Unit,
    retainedOutputWillBeRemoved: Boolean = true,
    otherSessionsRemainOpen: Boolean = true,
    additionalWarning: String? = null
) {
    val colors = LocalKlyroColors.current
    val others = if (otherSessionsRemainOpen) " Other sessions remain open." else ""
    val consequence = if (sessionRunning)
        "This stops its shell and any running child commands." + others
    else if (retainedOutputWillBeRemoved)
        "The shell has already exited. Closing removes retained output." + others
    else "The shell has already exited. Closing closes this tab." + others
    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = colors.sheet,
            title = { Text("Close ${sessionName.ifBlank { "session" }}?") },
            text = {
                Text(
                    consequence + additionalWarning.orEmpty(),
                    color = colors.foreground
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirm,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text("Close session", color = colors.danger, fontWeight = FontWeight.SemiBold) }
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
