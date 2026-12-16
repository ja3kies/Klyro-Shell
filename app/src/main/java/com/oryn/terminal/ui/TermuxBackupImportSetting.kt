package com.oryn.terminal.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oryn.terminal.R
import com.oryn.terminal.TermuxMigration
import com.oryn.terminal.core.OrynPaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

@Composable
internal fun TermuxBackupImportSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progressNote by remember { mutableStateOf("Preparing import…") }
    var result by remember { mutableStateOf<TermuxMigration.Report?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var detectedBackup by remember { mutableStateOf<File?>(null) }

    var importJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun startImport(
        name: String,
        declaredSize: Long,
        open: () -> InputStream?,
        categories: Set<TermuxMigration.Category>? = null
    ) {
        if (busy) return
        busy = true
        error = null
        result = null
        progressNote = "Reading archive…"
        importJob = scope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    val paths = OrynPaths(
                        context.filesDir,
                        File(context.applicationInfo.nativeLibraryDir)
                    )
                    paths.prepareLayout()
                    val lowerName = name.lowercase()
                    val supportedName = lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz") ||
                        lowerName.endsWith(".tar") || lowerName.endsWith(".zip")
                    if (!supportedName) {
                        throw IOException("Unsupported archive ($name). Choose a Termux backup (.tar.gz, .tar or .zip).")
                    }
                    val freeBytes = runCatching {
                        android.os.StatFs(paths.home.absolutePath).availableBytes
                    }.getOrDefault(Long.MAX_VALUE)
                    if (declaredSize > 0 && freeBytes < declaredSize) {
                        throw IOException(
                            "Not enough free space in Kopa home: backup needs about " +
                                "${declaredSize / 1_000_000} MB, only ${freeBytes / 1_000_000} MB free."
                        )
                    }
                    open()?.use { input ->
                        TermuxMigration.importArchive(
                            input, name, paths.home, categories,
                            isCancelled = { importJob?.isCancelled == true }
                        ) { msg ->
                            progressNote = msg
                        }
                    } ?: throw IOException("Cannot open selected archive")
                }
                result = report
                status = "Imported ${report.importedFiles} files, ${report.importedDirs} folders"
                context.getSharedPreferences("klyro_storage", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("termux_backup_imported", true).apply()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = e.message ?: "unknown error"
                status = "Import failed"
            } finally {
                busy = false
            }
        }
    }

    var pendingCategories by remember { mutableStateOf<Map<TermuxMigration.Category, Pair<Int, Long>>?>(null) }
    var pendingName by remember { mutableStateOf("") }
    var pendingSize by remember { mutableStateOf(-1L) }
    var pendingOpen by remember { mutableStateOf<(() -> InputStream?)?>(null) }

    fun beginImport(name: String, declaredSize: Long, open: () -> InputStream?) {
        if (busy) return
        busy = true
        error = null
        result = null
        progressNote = "Listing backup…"
        scope.launch {
            try {
                val counts = withContext(Dispatchers.IO) {
                    open()?.use { TermuxMigration.listCategories(it, name) }
                        ?: throw IOException("Cannot open selected archive")
                }
                busy = false
                if (counts.size <= 1) {
                    startImport(name, declaredSize, open)
                } else {
                    pendingName = name
                    pendingSize = declaredSize
                    pendingOpen = open
                    pendingCategories = counts
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = e.message ?: "unknown error"
                status = "Import failed"
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        detectedBackup = withContext(Dispatchers.IO) {
            val paths = runCatching {
                OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir))
            }.getOrNull()
            val dirs = listOfNotNull(
                paths?.let { File(it.home, "storage/downloads") },
                runCatching {
                    // DIRECTORY_DOWNLOAD was removed from the SDK 36 stub; the value is "Download".
                    android.os.Environment.getExternalStoragePublicDirectory("Download")
                }.getOrNull()
            ).mapNotNull { runCatching { it.canonicalFile }.getOrNull() }.distinct()
            dirs.asSequence()
                .flatMap { dir ->
                    dir.listFiles()?.asSequence()?.filter { file ->
                        val n = file.name.lowercase()
                        file.isFile && n.contains("termux") &&
                            (n.endsWith(".tar.gz") || n.endsWith(".tgz") ||
                                n.endsWith(".tar") || n.endsWith(".zip"))
                    } ?: emptySequence()
                }
                .maxByOrNull { it.lastModified() }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null || busy) return@rememberLauncherForActivityResult
        var name = "termux-backup.tar.gz"
        var declaredSize = -1L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null, null, null
        )?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0) ?: name
                declaredSize = if (c.columnCount > 1 && !c.isNull(1)) c.getLong(1) else -1L
            }
        }
        beginImport(name, declaredSize) { context.contentResolver.openInputStream(uri) }
    }

    if (busy) {
        ImportLoadingDialog(
            title = "Importing Termux backup",
            message = progressNote,
            onCancel = {
                status = "Import cancelled"
                importJob?.cancel()
            }
        )
    }

    pendingCategories?.let { counts ->
        ImportCategoriesDialog(
            counts = counts,
            onDismiss = {
                pendingCategories = null
                pendingOpen = null
            },
            onConfirm = { selected ->
                val open = pendingOpen
                val importName = pendingName
                val importSize = pendingSize
                pendingCategories = null
                pendingOpen = null
                if (open != null) startImport(importName, importSize, open, selected)
            }
        )
    }

    result?.let { report ->
        ImportResultDialog(report = report, onDismiss = { result = null })
    }
    error?.let { msg ->
        ImportErrorDialog(message = msg, onDismiss = { error = null })
    }

    detectedBackup?.let { backup ->
        val backupSizeMb = backup.length() / 1_000_000
        SettingsRowLink(
            "Import detected backup",
            "${backup.name} · ${backupSizeMb} MB in Download",
            R.drawable.hugeicons_download_01
        ) {
            if (!busy) beginImport(backup.name, backup.length()) { backup.inputStream() }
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
                error = "Could not open file picker."
            }
        }
    }
}

@Composable
private fun ImportCategoriesDialog(
    counts: Map<TermuxMigration.Category, Pair<Int, Long>>,
    onDismiss: () -> Unit,
    onConfirm: (Set<TermuxMigration.Category>) -> Unit
) {
    val colors = LocalKlyroColors.current
    var selected by remember(counts) { mutableStateOf(counts.keys.toSet()) }
    val labels = mapOf(
        TermuxMigration.Category.SCRIPTS to "Scripts & tools",
        TermuxMigration.Category.DOTFILES to "Dotfiles & config",
        TermuxMigration.Category.PROJECTS to "Projects",
        TermuxMigration.Category.OTHER to "Everything else"
    )
    KlyroDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.sheet,
        title = { Text(stringResource(R.string.import_choose_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                TermuxMigration.Category.entries.forEach { category ->
                    val (count, bytes) = counts[category] ?: (0 to 0L)
                    if (count > 0) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = category in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + category else selected - category
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(labels[category] ?: category.name,
                                    style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                                Text(stringResource(R.string.import_files_size, count, bytes / 1_000_000),
                                    style = MaterialTheme.typography.bodySmall, color = colors.muted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            KlyroModalPrimaryButton(
                enabled = selected.isNotEmpty(),
                onClick = { onConfirm(selected) },
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
            ) { Text(stringResource(R.string.action_import_selected)) }
        },
        dismissButton = {
            KlyroModalQuietButton(onClick = onDismiss,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ImportLoadingDialog(title: String, message: String, onCancel: () -> Unit = {}) {
    val colors = LocalKlyroColors.current
    Dialog(
        onDismissRequest = { /* block dismiss while importing */ },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.sheet, RoundedCornerShape(KlyroUiMetrics.modalCorner))
                .padding(KlyroUiMetrics.spaceXl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            PixelLoadingAnimation(
                accent = colors.accent,
                track = colors.muted.copy(alpha = 0.25f),
                modifier = Modifier.size(96.dp)
            )
            Spacer(Modifier.height(KlyroUiMetrics.spaceXs))
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.foreground)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
            Text(
                "Keep Kopa open. Large backups can take a few minutes.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                Text(stringResource(R.string.import_cancel))
            }
        }
    }
}

@Composable
private fun ImportResultDialog(report: TermuxMigration.Report, onDismiss: () -> Unit) {
    val colors = LocalKlyroColors.current
    val hasSkipped = report.skipped > 0
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.sheet, RoundedCornerShape(KlyroUiMetrics.modalCorner))
                .padding(KlyroUiMetrics.spaceXl),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
        ) {
            Text(
                if (hasSkipped) "Import finished with skipped items" else "Import complete",
                style = MaterialTheme.typography.titleMedium,
                color = colors.foreground
            )
            Text(
                "${report.importedFiles} files and ${report.importedDirs} folders imported into Kopa home.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.foreground
            )
            if (report.byCategory.size > 1) {
                val labels = mapOf(
                    TermuxMigration.Category.SCRIPTS to "Scripts",
                    TermuxMigration.Category.DOTFILES to "Dotfiles",
                    TermuxMigration.Category.PROJECTS to "Projects",
                    TermuxMigration.Category.OTHER to "Other"
                )
                Text(
                    TermuxMigration.Category.entries.mapNotNull { category ->
                        report.byCategory[category]?.let { n -> "${labels[category]}: $n files" }
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }
            if (hasSkipped) {
                Text(
                    "${report.skipped} items skipped",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.warningInk
                )
                Text(
                    "Why this can happen:\n• A file already exists in Kopa (kept to avoid overwriting).\n• The item is a symlink/hardlink (skipped for safety).\n• The path is unsafe or unsupported by the archive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
                Text(
                    "What to do:\n• To replace an existing file, delete it in Kopa, then import again.\n• Recreate needed symlinks manually after import.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            } else {
                Text(stringResource(R.string.import_all_done), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            if (report.warnings.isNotEmpty()) {
                Text(stringResource(R.string.import_notes, report.warnings.joinToString(" ")), style = MaterialTheme.typography.bodySmall, color = colors.warningInk)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_ok)) }
        }
    }
}

@Composable
private fun ImportErrorDialog(message: String, onDismiss: () -> Unit) {
    val colors = LocalKlyroColors.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.sheet, RoundedCornerShape(KlyroUiMetrics.modalCorner))
                .padding(KlyroUiMetrics.spaceXl),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
        ) {
            Text(stringResource(R.string.import_failed_title), style = MaterialTheme.typography.titleMedium, color = colors.danger)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
            Text(
                "Check that the file is a valid Termux backup (.tar.gz/.tar/.zip) and that Kopa has enough free storage, then try again.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_close)) }
        }
    }
}

/**
 * Pixel-grid loading animation (retro pixel wave), no external dependency.
 */
@Composable
private fun PixelLoadingAnimation(
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "kopa-import-pixels")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "phase"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Canvas(modifier = modifier) {
        val cols = 7
        val rows = 7
        val gap = size.minDimension * 0.07f
        val cell = (size.minDimension - gap * (cols - 1)) / cols
        val totalW = cols * cell + (cols - 1) * gap
        val totalH = rows * cell + (rows - 1) * gap
        val ox = (size.width - totalW) / 2f
        val oy = (size.height - totalH) / 2f
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val d = (c + r).toFloat() / ((cols - 1) + (rows - 1)).toFloat()
                val t = (phase - d + 1f) % 1f
                val wave = when {
                    t < 0.16f -> t / 0.16f
                    t < 0.32f -> 1f - ((t - 0.16f) / 0.16f)
                    else -> 0f
                }
                val base = 0.12f
                val a = (base + wave * 0.88f).coerceIn(0f, 1f)
                val isCenter = (r in 2..4 && c in 2..4)
                val color = when {
                    a > 0.75f -> accent
                    a > 0.35f -> accent.copy(alpha = 0.45f + a * 0.35f)
                    isCenter -> track.copy(alpha = 0.20f + pulse * 0.10f)
                    else -> track.copy(alpha = 0.10f + a * 0.15f)
                }
                val x = ox + c * (cell + gap)
                val y = oy + r * (cell + gap)
                val inset = if (a > 0.6f) 0f else cell * 0.08f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x + inset, y + inset),
                    size = androidx.compose.ui.geometry.Size(cell - inset * 2, cell - inset * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * 0.22f, cell * 0.22f)
                )
            }
        }
    }
}

@Composable
internal fun EraseLocalDataSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    if (confirm) {
        val colors = LocalKlyroColors.current
        KlyroDialog(
            onDismissRequest = { if (!busy) confirm = false },
            containerColor = colors.sheet,
            title = { Text(stringResource(R.string.import_erase_title)) },
            text = {
                Text(
                    "This permanently deletes files in Kopa’s home folder (imports, projects, scripts, configs). App settings are not removed. This can’t be undone.",
                    style = MaterialTheme.typography.bodySmall, color = colors.muted
                )
            },
            confirmButton = {
                KlyroModalDangerButton(enabled = !busy, onClick = {
                    if (busy) return@KlyroModalDangerButton
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                val home = OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir)).home
                                if (home.exists()) {
                                    home.listFiles()?.forEach { child -> child.deleteRecursively() }
                                }
                            }
                            status = "Local data erased."
                        } catch (_: Exception) {
                            status = "Could not erase some data. Check available storage/permissions and try again."
                        } finally {
                            busy = false
                            confirm = false
                        }
                    }
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(if (busy) "Erasing…" else "Erase data")
                }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { if (!busy) confirm = false }, enabled = !busy,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    KlyroActionRow(
        label = "Erase local data",
        subtitle = status ?: "Delete files in Kopa home.",
        icon = R.drawable.hugeicons_trash,
        destructive = true,
        trailing = true,
        onClick = { if (!busy) confirm = true }
    )
}
