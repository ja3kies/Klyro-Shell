package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
        KlyroSheet(onDismissRequest = onDismiss) {
            Column(Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.spaceMd)) {
                KlyroSheetTitle(stringResource(R.string.terminal_visible_links))
                if (links.isEmpty()) {
                    Text(
                        stringResource(R.string.terminal_visible_links_empty),
                        color = colors.muted,
                        modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceSm)
                    )
                } else {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        links.forEach { url ->
                            KlyroExternalLink(
                                label = url,
                                onClick = { onOpen(url) },
                                modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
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
                            )
                        }
                    }
                }
                KlyroModalQuietButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(stringResource(R.string.terminal_theme_close))
                }
            }
        }
    }
}
