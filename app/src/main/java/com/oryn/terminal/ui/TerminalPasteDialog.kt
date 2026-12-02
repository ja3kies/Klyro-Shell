package com.oryn.terminal.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
internal fun TerminalPasteDialog(review: TerminalPasteReview, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var expanded by remember(review) { mutableStateOf(false) }
    KlyroModalTheme {
        AlertDialog(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = LocalKlyroColors.current.sheet,
            onDismissRequest = onDismiss,
            title = { Text("Review terminal paste") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pasting multiple lines may execute commands in the terminal.")
                    Text("${review.lineCount} lines • ${review.utf8ByteCount} UTF-8 bytes",
                        style = MaterialTheme.typography.labelMedium)
                    Text(
                        if (expanded) review.text else review.preview,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (review.isPreviewTruncated && !expanded) {
                        Text(
                            "Only the first ${review.preview.length} of ${review.text.length} characters are shown. The entire script will be pasted.",
                            style = MaterialTheme.typography.labelSmall
                        )
                        TextButton(onClick = { expanded = true }) { Text("Show complete text") }
                    } else {
                        Text("Complete clipboard text shown above.",
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !review.isPreviewTruncated || expanded, onClick = onConfirm, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Paste all ${review.lineCount} lines") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
            }
        )
    }
}
