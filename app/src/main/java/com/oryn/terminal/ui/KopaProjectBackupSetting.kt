package com.oryn.terminal.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.oryn.terminal.KlyroFileSafety
import com.oryn.terminal.R
import com.oryn.terminal.core.OrynPaths
import com.oryn.terminal.workspace.KopaProjectBackup
import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import androidx.annotation.StringRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

/** All roots come from the app Context, never from a picker or text input. */
internal class KopaProjectBackupAccess(private val context: Context) {
    private val cache get() = privateDirectory(context.cacheDir, "kopa-project-backup")
    private val restores get() = privateDirectory(context.noBackupFilesDir, "kopa-project-restores")
    private val home get() = OrynPaths(
        context.filesDir, File(context.applicationInfo.nativeLibraryDir)
    ).home.toPath()

    fun projects(): List<String> {
        val root = home.resolve("projects")
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        if (root.toRealPath() != root) throw IOException("Untrusted project directory")
        return Files.newDirectoryStream(root).use { entries ->
            entries.asSequence().take(500)
                .filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) }
                .map { it.fileName.toString() }
                .filter { name ->
                    !name.startsWith('.') && name.length <= 80 && name == name.trim() &&
                        name.codePoints().noneMatch { point ->
                            Character.isISOControl(point) || Character.getType(point) in setOf(
                                Character.FORMAT.toInt(), Character.LINE_SEPARATOR.toInt(),
                                Character.PARAGRAPH_SEPARATOR.toInt()
                            )
                        }
                }.sorted().toList()
        }
    }

    /** Caller owns a disposable private archive path before the worker starts. */
    fun newExport(): Path = Files.createTempFile(cache, ".kopa-draft-", ".bin")

    fun prepare(project: String, archive: Path): KopaProjectBackup.Preview =
        Files.newOutputStream(archive, LinkOption.NOFOLLOW_LINKS).use {
            KopaProjectBackup.exportProject(home, project, cache, it)
        }

    fun save(archive: Path, uri: Uri) {
        Files.newInputStream(archive, LinkOption.NOFOLLOW_LINKS).use { input ->
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Backup destination unavailable")
            output.use {
                val buffer = ByteArray(8192)
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read == 0) throw IOException("Backup file unavailable")
                    it.write(buffer, 0, read)
                }
            }
        }
    }

    fun review(uri: Uri): KopaProjectBackup.Preview = read(uri, KopaProjectBackup::preview)

    fun restore(uri: Uri, reviewed: KopaProjectBackup.Preview, name: String): String =
        read(uri) { KopaProjectBackup.restore(it, reviewed, cache, restores, name).fileName.toString() }

    private fun <T> read(uri: Uri, action: (java.io.InputStream) -> T): T {
        require(uri.scheme == "content") { "Use the Android document picker" }
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Backup file unavailable")
        return stream.use(action)
    }

    private fun privateDirectory(parent: File, child: String): Path {
        val canonicalParent = parent.canonicalFile
        val directory = File(canonicalParent, child)
        KlyroFileSafety.verifyDestination(directory)
        if (directory.canonicalFile != directory) throw IOException("Untrusted backup location")
        return directory.toPath()
    }
}

private data class ProjectArchiveReview(val file: Path, val preview: KopaProjectBackup.Preview)
private data class ProjectRestoreReview(val uri: Uri, val preview: KopaProjectBackup.Preview)

private class ProjectDraft {
    @Volatile private var closed = false
    private var file: Path? = null

    /** Sequential draft ownership, including cancellation during worker handoff. */
    @Synchronized fun track(path: Path) {
        if (closed) {
            Files.deleteIfExists(path)
            throw IOException("Backup draft closed")
        }
        file = path
    }

    @Synchronized fun discard() {
        file?.let { runCatching { Files.deleteIfExists(it) } }
        file = null
    }

    @Synchronized fun close() {
        closed = true
        discard()
    }
}

@Composable
internal fun KopaProjectBackupSetting() {
    val context = LocalContext.current
    val access = remember(context) { KopaProjectBackupAccess(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val draft = remember { ProjectDraft() }
    DisposableEffect(draft) { onDispose { draft.close() } }
    var projects by remember { mutableStateOf<List<String>?>(null) }
    var revision by remember { mutableStateOf(0) }
    var listFailed by remember { mutableStateOf(false) }
    var choice by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var exportReview by remember { mutableStateOf<ProjectArchiveReview?>(null) }
    var restoreReview by remember { mutableStateOf<ProjectRestoreReview?>(null) }
    var destination by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(access, revision) {
        projects = null
        listFailed = false
        try {
            projects = runInterruptible(Dispatchers.IO) { access.projects() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            listFailed = true
        }
    }

    fun fail(@StringRes message: Int) { status = context.getString(message) }
    fun worker(onFailure: (Exception) -> Unit = { fail(R.string.kopa_project_failed) }, action: suspend () -> Unit) {
        busy = true
        status = null
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                onFailure(failure)
            } finally {
                busy = false
            }
        }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) busy = false else worker {
            val result = runInterruptible(Dispatchers.IO) { access.review(uri) }
            destination = result.suggestedProjectName
            restoreReview = ProjectRestoreReview(uri, result)
        }
    }
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val reviewed = exportReview
        if (uri == null || reviewed == null) busy = false else worker {
            runInterruptible(Dispatchers.IO) {
                require(uri.scheme == "content") { "Use the Android document picker" }
                access.save(reviewed.file, uri)
                draft.discard()
            }
            exportReview = null
            fail(R.string.kopa_project_saved)
        }
    }

    val colors = LocalKlyroColors.current
    KlyroAppearanceGroup(stringResource(R.string.kopa_project_title)) {
        Column(Modifier.fillMaxWidth().testTag("kopa-project-backup"),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
            val exporting = exportReview
            val restoring = restoreReview
            when {
                exporting != null -> {
                    KopaProjectManifest(exporting.preview)
                    Text(stringResource(R.string.kopa_project_local_note), color = colors.muted)
                    KlyroPrimaryButton(enabled = !busy, onClick = {
                        if (!busy) {
                            busy = true
                            status = null
                            try {
                                exportPicker.launch("kopa-project.kopabackup")
                            } catch (_: Exception) {
                                busy = false
                                fail(R.string.kopa_project_failed)
                            }
                        }
                    }) { Text(stringResource(R.string.kopa_project_save_file)) }
                    TextButton(enabled = !busy, onClick = {
                        exportReview = null
                        worker { runInterruptible(Dispatchers.IO) { draft.discard() } }
                    }) { Text(stringResource(android.R.string.cancel)) }
                }
                restoring != null -> {
                    KopaProjectManifest(restoring.preview)
                    Text(stringResource(R.string.kopa_project_restore_note), color = colors.muted)
                    OutlinedTextField(
                        value = destination, onValueChange = { destination = it.take(80) },
                        label = { Text(stringResource(R.string.kopa_project_restore_name)) },
                        shape = KlyroUiMetrics.inputFieldShape, singleLine = true,
                        enabled = !busy, modifier = Modifier.fillMaxWidth()
                    )
                    KlyroPrimaryButton(enabled = !busy && destination.isNotBlank(), onClick = {
                        if (!busy && restoreReview === restoring) {
                            val name = destination
                            worker(onFailure = {
                                fail(if (it is FileAlreadyExistsException) R.string.kopa_project_name_exists
                                    else R.string.kopa_project_failed)
                            }) {
                                val restored = runInterruptible(Dispatchers.IO) {
                                    access.restore(restoring.uri, restoring.preview, name)
                                }
                                restoreReview = null
                                status = context.getString(R.string.kopa_project_restored, restored)
                            }
                        }
                    }) { Text(stringResource(R.string.kopa_project_confirm_restore)) }
                    TextButton(enabled = !busy, onClick = { restoreReview = null; status = null }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
                else -> {
                    Text(stringResource(R.string.kopa_project_scope), color = colors.muted,
                        style = MaterialTheme.typography.bodySmall)
                    val available = projects.orEmpty()
                    if (available.isNotEmpty()) Box {
                        KlyroSecondaryButton(enabled = !busy, onClick = { menu = true }) {
                            Text(choice?.takeIf { it in available }
                                ?: stringResource(R.string.kopa_project_choose))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            for (project in available) DropdownMenuItem(
                                text = { Text(project) },
                                onClick = { choice = project; menu = false }
                            )
                        }
                    }
                    if (projects?.isEmpty() == true || listFailed) {
                        Text(stringResource(if (listFailed) R.string.kopa_project_failed else R.string.kopa_project_no_projects),
                            color = colors.muted)
                        TextButton(enabled = !busy, onClick = { revision++ }) {
                            Text(stringResource(R.string.kopa_project_refresh))
                        }
                    }
                    val selected = choice?.takeIf { it in available }
                    KlyroSecondaryButton(enabled = selected != null && !busy, onClick = {
                        if (selected != null && !busy) worker {
                            exportReview = runInterruptible(Dispatchers.IO) {
                                val archive = access.newExport()
                                draft.track(archive)
                                try {
                                    ProjectArchiveReview(archive, access.prepare(selected, archive))
                                } catch (failure: Exception) {
                                    draft.discard()
                                    throw failure
                                }
                            }
                        }
                    }) { Text(stringResource(R.string.kopa_project_preview_export)) }
                    KlyroSecondaryButton(enabled = !busy, onClick = {
                        if (!busy) {
                            busy = true
                            status = null
                            try {
                                importPicker.launch(arrayOf("*/*"))
                            } catch (_: Exception) {
                                busy = false
                                fail(R.string.kopa_project_failed)
                            }
                        }
                    }) { Text(stringResource(R.string.kopa_project_choose_archive)) }
                }
            }
            if (busy || (projects == null && !listFailed)) {
                Text(stringResource(R.string.kopa_project_checking), color = colors.muted)
            }
            status?.let { Text(it, color = colors.foreground,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        }
    }
}

@Composable
private fun KopaProjectManifest(preview: KopaProjectBackup.Preview) {
    val colors = LocalKlyroColors.current
    var visible by remember(preview) { mutableStateOf(10) }
    val bytes = android.text.format.Formatter.formatShortFileSize(LocalContext.current, preview.bytes)
    Text(preview.suggestedProjectName, style = MaterialTheme.typography.titleSmall, color = colors.foreground)
    Text(stringResource(R.string.kopa_project_manifest, preview.files.size, bytes), color = colors.foreground)
    if (preview.skippedEntries > 0) {
        Text(stringResource(R.string.kopa_project_skipped, preview.skippedEntries), color = colors.muted)
    }
    for (entry in preview.files.take(visible)) {
        Text(entry.path, style = MaterialTheme.typography.bodySmall, color = colors.foreground)
    }
    if (visible < preview.files.size) {
        TextButton(onClick = { visible += 20 }) { Text(stringResource(R.string.kopa_project_more)) }
    }
}
