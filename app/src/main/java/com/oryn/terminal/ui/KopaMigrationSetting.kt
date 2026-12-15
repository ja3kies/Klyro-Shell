package com.oryn.terminal.ui

import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.oryn.terminal.R
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.oryn.terminal.workspace.KlyroWorkspaceStore
import com.oryn.terminal.workspace.KopaTransfer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class KopaMigrationAccess(val workspaces: KlyroWorkspaceStore, val theme: SharedPreferences) {
    fun export(): KopaTransfer.Snapshot {
        check(!workspaces.readFailed)
        return KopaTransfer.Snapshot(
            workspaces.entries.filter { it.id != KlyroWorkspaceCatalog.GENERAL }.map { it.name },
            KlyroColors.normalizedThemeMode(theme.getString("theme_mode", null)),
            KlyroColors.normalizedAccent(theme.getString("accent_id", null))
        )
    }

    /** Existing settings win. A separate commit failure is reported rather than hiding partial success. */
    fun apply(snapshot: KopaTransfer.Snapshot): Result? {
        val added = workspaces.importMissing(snapshot) ?: return null
        val newlySet = mutableListOf<String>()
        val saved = try {
            val edit = theme.edit()
            if (!theme.contains("theme_mode")) {
                edit.putString("theme_mode", snapshot.theme)
                newlySet += "theme_mode"
            }
            if (!theme.contains("accent_id")) {
                edit.putString("accent_id", snapshot.accent)
                newlySet += "accent_id"
            }
            newlySet.isEmpty() || edit.commit()
        } catch (_: Exception) { false }
        if (!saved) runCatching {
            // SharedPreferences can update memory before reporting a disk error.
            // Roll back only entries which were absent when this import began.
            val undo = theme.edit()
            newlySet.forEach { undo.remove(it) }
            undo.commit()
        }
        return Result(added, if (saved) newlySet.size else 0, !saved)
    }

    data class Result(val workspacesAdded: Int, val settingsAdded: Int, val settingsFailed: Boolean)
}

internal val LocalKopaMigration = staticCompositionLocalOf<KopaMigrationAccess?> { null }

@Composable
internal fun KopaMigrationSetting(access: KopaMigrationAccess) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<KopaTransfer.Snapshot?>(null) }
    var exportData by remember { mutableStateOf<ByteArray?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    fun fileTask(uri: Uri, action: suspend (Uri) -> Unit) {
        scope.launch {
            try {
                action(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status = context.getString(R.string.kopa_transfer_failed)
            } finally {
                busy = false
            }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) busy = false else fileTask(uri) { source ->
            preview = withContext(Dispatchers.IO) {
                val input = context.contentResolver.openInputStream(source)
                    ?: error("No migration document stream")
                input.use(KopaTransfer::read)
            }
        }
    }
    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = exportData
        exportData = null
        if (uri == null || bytes == null) busy = false else fileTask(uri) { target ->
            withContext(Dispatchers.IO) {
                val output = context.contentResolver.openOutputStream(target, "wt")
                    ?: error("No migration document stream")
                output.use { it.write(bytes) }
            }
            status = context.getString(R.string.kopa_transfer_exported)
        }
    }

    val colors = LocalKlyroColors.current
    KlyroAppearanceGroup(stringResource(R.string.kopa_transfer_title)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
            Text(stringResource(R.string.kopa_transfer_scope), color = colors.muted,
                style = MaterialTheme.typography.bodySmall)
            val snapshot = preview
            if (snapshot == null) {
                KlyroSecondaryButton(enabled = !busy, onClick = {
                    if (!busy) {
                        busy = true
                        status = null
                        try {
                            exportData = KopaTransfer.encode(access.export())
                            create.launch("kopa-transfer.kopa")
                        } catch (_: Exception) {
                            exportData = null
                            busy = false
                            status = context.getString(R.string.kopa_transfer_failed)
                        }
                    }
                }) { Text(stringResource(R.string.kopa_transfer_export)) }
                KlyroSecondaryButton(enabled = !busy, onClick = {
                    if (!busy) {
                        busy = true
                        status = null
                        try {
                            open.launch(arrayOf("application/octet-stream", "text/plain"))
                        } catch (_: Exception) {
                            busy = false
                            status = context.getString(R.string.kopa_transfer_failed)
                        }
                    }
                }) { Text(stringResource(R.string.kopa_transfer_select)) }
            } else {
                Text(stringResource(R.string.kopa_transfer_review, snapshot.workspaceNames.size),
                    color = colors.foreground, style = MaterialTheme.typography.titleSmall)
                for (name in snapshot.workspaceNames) {
                    Text(name, color = colors.foreground, style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.kopa_transfer_appearance, snapshot.theme,
                    KlyroColors.selectedOption(snapshot.accent)?.label
                        ?: snapshot.accent.removePrefix("custom:")), color = colors.foreground,
                    style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.kopa_transfer_preserve), color = colors.muted,
                    style = MaterialTheme.typography.bodySmall)
                KlyroPrimaryButton(onClick = {
                    if (preview !== snapshot) return@KlyroPrimaryButton
                    preview = null
                    val result = access.apply(snapshot)
                    status = when {
                        result == null -> context.getString(R.string.kopa_transfer_failed)
                        result.settingsFailed -> context.getString(
                            R.string.kopa_transfer_partial, result.workspacesAdded)
                        else -> context.getString(
                            R.string.kopa_transfer_applied, result.workspacesAdded, result.settingsAdded)
                    }
                }) { Text(stringResource(R.string.kopa_transfer_apply)) }
                TextButton(onClick = { preview = null }) { Text(stringResource(android.R.string.cancel)) }
            }
            if (busy) Text(stringResource(R.string.kopa_transfer_wait), color = colors.muted)
            status?.let {
                Text(it, color = colors.foreground,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}
