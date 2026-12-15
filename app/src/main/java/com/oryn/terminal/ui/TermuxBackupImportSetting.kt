package com.oryn.terminal.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import com.oryn.terminal.TermuxMigration
import com.oryn.terminal.core.OrynPaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
internal fun TermuxBackupImportSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (busy) return@rememberLauncherForActivityResult
        busy = true
        status = "Importing…"
        scope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    val paths = OrynPaths(
                        context.filesDir,
                        File(context.applicationInfo.nativeLibraryDir)
                    )
                    paths.prepareLayout()
                    var name = "termux-backup.tar.gz"
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) name = c.getString(0) ?: name
                    }
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        TermuxMigration.importArchive(input, name, paths.home) {}
                    } ?: throw IOException("Cannot open selected archive")
                }
                status = "Imported ${report.importedFiles} files, ${report.importedDirs} folders" +
                    (if (report.skipped > 0) ", ${report.skipped} skipped" else "")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                status = "Import failed: ${e.message ?: "unknown error"}"
            } finally {
                busy = false
            }
        }
    }

    SettingsRowLink(
        "Import Termux backup",
        if (busy) "Importing…" else (status ?: "Restore a .tar.gz / .zip backup into Kopa home."),
        R.drawable.hugeicons_download_01
    ) {
        if (!busy) {
            try {
                launcher.launch(arrayOf(
                    "application/gzip", "application/x-gzip", "application/x-gtar",
                    "application/x-compressed-tar", "application/x-tar", "application/zip",
                    "application/octet-stream", "*/*"
                ))
            } catch (_: Exception) {
                status = "Could not open file picker."
            }
        }
    }
}
