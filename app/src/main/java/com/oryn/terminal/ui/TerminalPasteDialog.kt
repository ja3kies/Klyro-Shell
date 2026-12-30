package com.oryn.terminal.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
internal fun TerminalPasteDialog(review: TerminalPasteReview, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var expanded by remember(review) { mutableStateOf(false) }
    KlyroModalTheme {
        KlyroDialog(
            containerColor = LocalKlyroColors.current.sheet,
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.paste_review_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.paste_review_body))
                    Text(stringResource(R.string.paste_review_meta, review.lineCount, review.utf8ByteCount),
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
                        TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.paste_show_complete)) }
                    } else {
                        Text(stringResource(R.string.paste_complete_shown),
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(enabled = !review.isPreviewTruncated || expanded, onClick = onConfirm,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.paste_all, review.lineCount)) }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = onDismiss,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
