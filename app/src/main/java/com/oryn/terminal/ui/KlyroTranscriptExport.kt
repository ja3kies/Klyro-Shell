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
import androidx.compose.foundation.verticalScroll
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
import com.oryn.terminal.session.SessionRecoveryStore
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

    data class RecoveryTarget(val workspaceId: String, val workspaceName: String)
    var recoveryTarget by mutableStateOf<RecoveryTarget?>(null)
        private set

    fun offerRecovery(snapshot: TerminalBuffer.TranscriptText?, target: RecoveryTarget): Boolean {
        if (snapshot == null || SessionRecoveryStore.plainText(snapshot.text).isBlank() || !offer(snapshot)) return false
        recoveryTarget = target
        return true
    }

    fun clear() {
        draft = null
        recoveryTarget = null
    }
}

@Composable
internal fun KlyroTranscriptExportDialog(state: KlyroTranscriptExportState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalKlyroColors.current
    fun feedback(message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val approved = state.choosing && state.recoveryTarget == null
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
    val recoveryTarget = state.recoveryTarget
    val isRecovery = recoveryTarget != null
    val reviewedText = remember(snapshot, isRecovery) {
        if (isRecovery) SessionRecoveryStore.plainText(snapshot.text) else snapshot.text
    }
    val pages = remember(reviewedText) { TerminalActionPolicy.selectionPages(reviewedText) }
    var pageIndex by remember(snapshot) { mutableStateOf(0) }
    val pageText = remember(snapshot, pageIndex) {
        pages[pageIndex].let { reviewedText.substring(it.start, it.end) }
    }
    val busy = state.choosing || state.writing
    KlyroModalTheme {
        KlyroDialog(
            onDismissRequest = { if (!busy) state.clear() },
            properties = androidx.compose.ui.window.DialogProperties(
                securePolicy = if (isRecovery) androidx.compose.ui.window.SecureFlagPolicy.SecureOn
                else androidx.compose.ui.window.SecureFlagPolicy.Inherit
            ),
            containerColor = colors.sheet,
            title = { Text(stringResource(if (isRecovery) R.string.session_recovery_action else R.string.transcript_export_title), color = colors.foreground) },
            text = {
                Column(
                    Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    if (state.writing) {
                        KlyroWorkProgress(stringResource(if (isRecovery) R.string.session_recovery_writing else R.string.transcript_export_writing))
                    } else {
                        Text(stringResource(if (isRecovery) R.string.session_recovery_warning else R.string.transcript_export_review),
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
                KlyroModalQuietButton(onClick = state::clear, enabled = !busy) {
                    Text(stringResource(R.string.transcript_export_cancel))
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(
                    enabled = !busy,
                    onClick = {
                        if (!state.choosing && !state.writing && state.draft === snapshot && recoveryTarget != null) {
                            state.writing = true
                            scope.launch {
                                try {
                                    val saved = withContext(Dispatchers.IO) {
                                        SessionRecoveryStore(context.noBackupFilesDir)
                                            .save(recoveryTarget.workspaceId, recoveryTarget.workspaceName, reviewedText, snapshot.truncated)
                                    }
                                    feedback(if (saved) R.string.session_recovery_saved else R.string.session_recovery_save_failed)
                                } finally {
                                    state.writing = false
                                    state.clear()
                                }
                            }
                        } else if (!state.choosing && !state.writing && state.draft === snapshot) {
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
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(if (isRecovery) R.string.session_recovery_keep else R.string.transcript_export_choose)) }
            }
        )
    }
}
