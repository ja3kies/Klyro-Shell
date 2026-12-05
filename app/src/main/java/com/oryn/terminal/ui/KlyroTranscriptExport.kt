package com.oryn.terminal.ui

import android.widget.TextView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.oryn.terminal.R
import com.termux.terminal.TerminalBuffer
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class KlyroTranscriptExportState {
    var draft by mutableStateOf<TerminalBuffer.TranscriptText?>(null)
        private set
    var choosing by mutableStateOf(false)
    var writing by mutableStateOf(false)

    val active: Boolean get() = draft != null || choosing || writing

    fun offer(snapshot: TerminalBuffer.TranscriptText?): Boolean {
        if (active || snapshot == null || !KlyroTranscriptExportPolicy.canExport(snapshot.text)) return false
        draft = snapshot
        return true
    }

    fun clear() { draft = null }
}

@Composable
internal fun KlyroTranscriptExportDialog(state: KlyroTranscriptExportState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalKlyroColors.current
    fun feedback(message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val approved = state.choosing
        val snapshot = state.draft
        state.choosing = false
        if (uri != null) {
            if (!approved || snapshot == null || uri.scheme != "content") {
                // Reviewed text is deliberately not saved in the Activity's state.
                feedback(R.string.transcript_export_interrupted)
            } else {
                state.writing = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val stream = context.contentResolver.openOutputStream(uri, "wt")
                                ?: throw IOException("Unable to open the selected document")
                            KlyroTranscriptExportPolicy.writeUtf8(stream, snapshot.text)
                        }
                        feedback(R.string.transcript_export_saved)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        feedback(R.string.transcript_export_failed)
                    } finally {
                        state.writing = false
                        state.clear()
                    }
                }
            }
        }
    }

    val snapshot = state.draft ?: return
    val pages = remember(snapshot) { TerminalActionPolicy.selectionPages(snapshot.text) }
    var pageIndex by remember(snapshot) { mutableStateOf(0) }
    val pageText = remember(snapshot, pageIndex) {
        pages[pageIndex].let { snapshot.text.substring(it.start, it.end) }
    }
    val busy = state.choosing || state.writing
    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = { if (!busy) state.clear() },
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = colors.sheet,
            title = { Text(stringResource(R.string.transcript_export_title), color = colors.foreground) },
            text = {
                Column(
                    Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    if (state.writing) {
                        KlyroWorkProgress(stringResource(R.string.transcript_export_writing))
                    } else {
                        Text(stringResource(R.string.transcript_export_review),
                            style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        if (snapshot.truncated) {
                            Text(stringResource(R.string.transcript_export_truncated),
                                style = MaterialTheme.typography.bodySmall, color = colors.warningInk)
                        }
                        if (pages.size > 1) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { pageIndex++ }, enabled = !busy && pageIndex < pages.lastIndex,
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(stringResource(R.string.transcript_export_older))
                                }
                                Text(stringResource(R.string.transcript_export_page, pageIndex + 1, pages.size),
                                    Modifier.weight(1f), color = colors.muted,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                TextButton(onClick = { pageIndex-- }, enabled = !busy && pageIndex > 0,
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(stringResource(R.string.transcript_export_newer))
                                }
                            }
                        }
                        key(pageIndex) {
                            AndroidView(
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                                factory = { viewContext ->
                                    KlyroSelectionPreview(viewContext).apply {
                                        textView.setText(pageText, TextView.BufferType.NORMAL)
                                        textView.typeface = android.graphics.Typeface.MONOSPACE
                                        textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                                        textView.setTextIsSelectable(false)
                                        textView.movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
                                    }
                                },
                                update = { view ->
                                    view.setInk(colors.terminalInk.toArgb())
                                    view.textView.setBackgroundColor(colors.terminal.toArgb())
                                }
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = state::clear, enabled = !busy,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.foreground)) {
                    Text(stringResource(R.string.transcript_export_cancel))
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        if (!state.choosing && !state.writing && state.draft === snapshot) {
                            state.choosing = true
                            try {
                                createDocument.launch("klyro-terminal.txt")
                            } catch (_: IllegalStateException) {
                                state.choosing = false
                                feedback(R.string.transcript_export_picker_failed)
                            } catch (_: android.content.ActivityNotFoundException) {
                                state.choosing = false
                                feedback(R.string.transcript_export_picker_failed)
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text(stringResource(R.string.transcript_export_choose)) }
            }
        )
    }
}
