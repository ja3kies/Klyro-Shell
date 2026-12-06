package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

/** Focusable buttons expose the same destinations to touch, TalkBack and keyboards. */
@Composable
internal fun KlyroTerminalLinksDialog(
    links: List<String>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit
) {
    val colors = LocalKlyroColors.current
    KlyroModalTheme(colors) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.sheet,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            title = { Text(stringResource(R.string.terminal_visible_links)) },
            text = {
                if (links.isEmpty()) {
                    Text(stringResource(R.string.terminal_visible_links_empty))
                } else {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        links.forEach { url ->
                            TextButton(
                                onClick = { onOpen(url) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = KlyroUiMetrics.minTouch)
                                    .onPreviewKeyEvent { event ->
                                        when (event.key) {
                                            Key.Enter, Key.NumPadEnter -> {
                                                if (event.type == KeyEventType.KeyUp &&
                                                    !event.nativeKeyEvent.isCanceled
                                                ) onOpen(url)
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                            ) { Text(url) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}
