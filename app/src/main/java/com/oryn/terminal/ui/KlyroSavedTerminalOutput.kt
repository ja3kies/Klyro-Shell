package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.session.SessionRecoverySnapshot
import com.oryn.terminal.session.SessionRecoveryStore
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** No input field, clipboard action, export, terminal bridge, or saved-instance transcript. */
@Composable
internal fun KlyroSavedTerminalOutput(
    workspaces: List<KlyroWorkspaceCatalog.Entry>,
    canReopen: Boolean,
    privateStore: SessionRecoveryStore? = null,
    onOpenNewShell: (String, String) -> Unit
) {
    val context = LocalContext.current
    val store = remember(context, privateStore) { privateStore ?: SessionRecoveryStore(context.noBackupFilesDir) }
    val scope = rememberCoroutineScope()
    var available by remember(store) { mutableStateOf<SessionRecoverySnapshot?>(null) }
    var viewing by remember { mutableStateOf(false) }
    var confirmForget by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var forgetFailed by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        available = withContext(Dispatchers.IO) { store.load() }
    }
    val snapshot = available ?: return
    KlyroModalQuietButton(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    try {
                        available = withContext(Dispatchers.IO) { store.load() }
                        viewing = available != null
                    } finally {
                        busy = false
                    }
                }
            }
        },
        enabled = !busy
    ) { Text(stringResource(R.string.session_recovery_view)) }
    if (!viewing) return

    val workspace = workspaces.firstOrNull { it.id == snapshot.workspaceId && it.name == snapshot.workspaceName }
    val colors = LocalKlyroColors.current
    KlyroSheet(onDismissRequest = {
        viewing = false
        confirmForget = false
    }, dismissEnabled = !busy, secure = true) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = KlyroUiMetrics.spaceLg),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            KlyroSheetTitle(stringResource(R.string.session_recovery_view))
            Text(stringResource(R.string.session_recovery_readonly), color = colors.muted)
            if (workspace == null) {
                Text(stringResource(R.string.session_recovery_workspace_missing), color = colors.muted)
            } else {
                Text(workspace.displayName, style = MaterialTheme.typography.titleSmall)
            }
            if (snapshot.truncated) {
                Text(stringResource(R.string.transcript_export_truncated),
                    style = MaterialTheme.typography.bodySmall, color = colors.warningInk)
            }
            Text(snapshot.text,
                modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp)
                    .verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            if (forgetFailed) Text(stringResource(R.string.session_recovery_forget_failed), color = colors.danger)
            if (workspace != null && !canReopen) {
                Text(stringResource(R.string.session_recovery_reopen_unavailable), color = colors.muted)
            }
            if (workspace != null) {
                KlyroModalPrimaryButton(
                    onClick = {
                        viewing = false
                        onOpenNewShell(workspace.id, workspace.name)
                    },
                    enabled = canReopen && !busy
                ) { Text(stringResource(R.string.session_recovery_reopen)) }
            }
            KlyroModalQuietButton(
                onClick = { confirmForget = true; forgetFailed = false },
                enabled = !busy
            ) { Text(stringResource(R.string.session_recovery_forget)) }
        }
    }
    if (confirmForget) {
        KlyroModalTheme {
            KlyroDialog(
                onDismissRequest = { if (!busy) confirmForget = false },
                containerColor = colors.sheet,
                title = { Text(stringResource(R.string.session_recovery_forget_title)) },
                text = { Text(stringResource(R.string.session_recovery_forget_details)) },
                confirmButton = {
                    KlyroModalDangerButton(enabled = !busy, onClick = {
                        busy = true
                        scope.launch {
                            try {
                                if (withContext(Dispatchers.IO) { store.forget(snapshot) }) {
                                    available = null
                                    viewing = false
                                } else {
                                    available = withContext(Dispatchers.IO) { store.load() }
                                    forgetFailed = available != null
                                }
                            } finally {
                                busy = false
                                confirmForget = false
                            }
                        }
                    }) { Text(stringResource(R.string.session_recovery_forget)) }
                },
                dismissButton = {
                    KlyroModalQuietButton(onClick = { confirmForget = false }, enabled = !busy) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            )
        }
    }
}
