package com.oryn.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts
import com.oryn.terminal.core.OrynPaths
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import com.oryn.terminal.ui.motion.klyroPressScale
import com.oryn.terminal.ui.motion.klyroStaggeredEntrance
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import com.oryn.terminal.ui.KlyroColors
import com.oryn.terminal.ui.KlyroModalTheme
import com.oryn.terminal.ui.KlyroSecondaryButton
import com.oryn.terminal.ui.KlyroUiMetrics
import com.oryn.terminal.ui.KlyroSettingsSheet
import com.oryn.terminal.ui.KlyroWorkspaceSheet
import com.oryn.terminal.ui.KlyroTerminalFonts
import com.oryn.terminal.ui.KlyroHomeRecentSessionCard
import com.oryn.terminal.ui.KlyroBrandChoice
import com.oryn.terminal.ui.LocalKlyroColors
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.session.TerminalSessionManager
import com.oryn.terminal.core.KlyroCounts
import com.oryn.terminal.core.KlyroDiagnostics
import com.oryn.terminal.core.KlyroHealthReport
import com.oryn.terminal.core.KlyroTextLimit
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.oryn.terminal.workspace.KlyroWorkspaceDirectory
import com.oryn.terminal.workspace.KlyroWorkspaceStore
import com.oryn.terminal.termux.ProotRuntimeInstaller
import com.oryn.terminal.termux.TermuxBootstrapInstaller
import com.oryn.terminal.termux.KlyroStorageCommandBridge
import android.os.Handler
import android.os.Looper
import com.oryn.terminal.ui.KlyroTerminalPalette
import com.oryn.terminal.ui.OrynTerminalViewClient
import com.oryn.terminal.ui.TerminalPane
import com.oryn.terminal.ui.KlyroPluginsPage
import com.termux.terminal.TerminalSession
import java.io.IOException

class MainActivity : ComponentActivity() {
    private var activePalette: KlyroColors = KlyroColors.create(false, "lime")
    private var appliedTerminalPalette: KlyroColors? = null
    private var installProgress by mutableIntStateOf(0)
    private var isInstalling by mutableStateOf(false)
    private var statusMessage by mutableStateOf("Checking Klyro's private environment…")
    private var technicalErrorDetails by mutableStateOf<String?>(null)
    private var showTechnicalDetails by mutableStateOf(false)
    private var bootstrapInstalled by mutableStateOf(false)
    private var runtimeInstalled by mutableStateOf(false)
    private var runtimeVerified by mutableStateOf(false)
    private var runtimeHasWarnings by mutableStateOf(false)
    private var bashStarted by mutableStateOf(false)
    private var bashLaunchInProgress by mutableStateOf(false)
    private var sessionLossNoticePending by mutableStateOf(false)
    private var showWelcomeScreen by mutableStateOf(false)
    private var isVerifyingRuntime by mutableStateOf(false)
    private var observingPreviousInstall = false
    private val terminalState: TerminalSessionViewModel get() = KlyroSessionRuntime.sessions
    private val workspaceStore by lazy { KlyroWorkspaceStore(applicationContext) }
    private val storageCommandBridge by lazy {
        runCatching {
            val paths = OrynPaths(applicationContext.filesDir,
                File(applicationContext.applicationInfo.nativeLibraryDir))
            KlyroStorageCommandBridge(paths.home)
        }.getOrNull()
    }
    private var pendingStorageRequestToken: String? = null
    private var storageBridgePollInFlight = false
    private var deferredStorageFolderPicker = false
    private val fileExport by viewModels<KlyroFileExportModel>()
    private var exportRelativePath by mutableStateOf("")
    private var showExportPathDialog by mutableStateOf(false)
    private var preparingExport by mutableStateOf(false)
    private var exportPathError by mutableStateOf<String?>(null)
    private var pendingExportPath by mutableStateOf<String?>(null)
    private val resumeFrame = Runnable {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.FIRST_FRAME, 1)
    }
    private val storageBridgeHandler = Handler(Looper.getMainLooper())
    private fun launchPendingStoragePicker() {
        if (pendingStorageRequestToken == null || isFinishing || isDestroyed) return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            deferredStorageFolderPicker = true
            return
        }
        deferredStorageFolderPicker = false
        try {
            chooseStorageFolder()
        } catch (_: Exception) {
            completeStorageRequest("DENIED")
            Toast.makeText(this, "Unable to open Android folder picker",
                Toast.LENGTH_SHORT).show()
        }
    }

    private val storageBridgePoller = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed && pendingStorageRequestToken == null &&
                !storageBridgePollInFlight
            ) {
                storageBridgePollInFlight = true
                // Canonical paths and Files.readAllBytes can block on slow
                // storage. Do not run these operations on Android's UI thread,
                // especially in the first frame after returning from recents.
                lifecycleScope.launch {
                    val token = try {
                        withContext(Dispatchers.IO) {
                            runCatching { storageCommandBridge?.poll() }.getOrNull()
                        }
                    } finally {
                        storageBridgePollInFlight = false
                    }
                    if (token != null && !isFinishing && !isDestroyed) {
                        pendingStorageRequestToken = token
                        launchPendingStoragePicker()
                    }
                }
            }
            if (!isFinishing && !isDestroyed) {
                storageBridgeHandler.postDelayed(this, 750L)
            }
        }
    }

    private fun completeStorageRequest(status: String) {
        val token = pendingStorageRequestToken ?: return
        pendingStorageRequestToken = null
        // Completing a setup-storage request writes to a private state file.
        // This can contend with dpkg filesystem activity; never run it from
        // an ActivityResult callback on the main thread.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { storageCommandBridge?.finish(token, status) }
                .onFailure { error ->
                    android.util.Log.w("KlyroStorage",
                        "Could not complete storage request", error)
                }
        }
    }
    private val storageFolderLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) {
                completeStorageRequest("CANCELLED")
                return@registerForActivityResult
            }
            try {
                contentResolver.takePersistableUriPermission(
                    // Folder import only needs read access. Exports use CreateDocument separately.
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                getSharedPreferences("klyro_storage", MODE_PRIVATE)
                    .edit()
                    .putString("tree_uri", uri.toString())
                    .putStringSet("tree_uris", (
                        getSharedPreferences("klyro_storage", MODE_PRIVATE)
                            .getStringSet("tree_uris", emptySet()).orEmpty() + uri.toString()
                    ).toSet()).apply()
                completeStorageRequest("OK")
                Toast.makeText(this, "Storage folder authorized for Klyro", Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                completeStorageRequest("DENIED")
                Toast.makeText(this, "Folder authorization was not granted", Toast.LENGTH_LONG).show()
            }
        }

    private companion object {
        val storageImportLock = Mutex()
    }

    private fun launchStorageImport(work: suspend () -> Unit) {
        if (!storageImportLock.tryLock()) {
            Toast.makeText(this, "An import is already in progress", Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try { work() } finally { storageImportLock.unlock() }
        }
    }

    private data class FolderImportSummary(
        val imported: Int, val skippedFolders: Int, val skippedFiles: Int, val reachedLimit: Boolean
    )

    private fun importFromAuthorizedFolder() {
        val preferences = getSharedPreferences("klyro_storage", MODE_PRIVATE)
        val folders = (preferences.getStringSet("tree_uris", emptySet()).orEmpty() +
            listOfNotNull(preferences.getString("tree_uri", null))).distinct()
        if (folders.isEmpty()) {
            Toast.makeText(this, "Choose a storage folder first", Toast.LENGTH_LONG).show()
            chooseStorageFolder()
            return
        }
        launchStorageImport {
            val result = withContext(Dispatchers.IO) {
                val transferContext = currentCoroutineContext()
                runCatching {
                    val paths = OrynPaths(applicationContext.filesDir,
                        File(applicationContext.applicationInfo.nativeLibraryDir))
                    val destination = File(paths.home, "storage-imports")
                    KlyroFileSafety.verifyDestination(destination, paths.home)
                    val grants = contentResolver.persistedUriPermissions
                        .filter { it.isReadPermission }.map { it.uri }.toSet()
                    var imported = 0
                    var skippedFolders = 0
                    var readableFolders = 0
                    var skippedFiles = 0
                    var scanned = 0
                    val scanLimit = 1000
                    for (raw in folders) {
                        transferContext.ensureActive()
                        // The limit applies across ALL granted folders, not per folder.
                        if (imported >= 30 || scanned >= scanLimit) break
                        val tree = Uri.parse(raw)
                        if (tree !in grants) {
                            skippedFolders++
                            continue
                        }
                        try {
                            val documentId = DocumentsContract.getTreeDocumentId(tree)
                            val children = DocumentsContract.buildChildDocumentsUriUsingTree(
                                tree, documentId)
                            val projection = arrayOf(
                                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                DocumentsContract.Document.COLUMN_MIME_TYPE,
                                DocumentsContract.Document.COLUMN_SIZE
                            )
                            contentResolver.query(children, projection, null, null, null)?.use { cursor ->
                                readableFolders++
                                while (imported < 30 && scanned < scanLimit && cursor.moveToNext()) {
                                    scanned++
                                    transferContext.ensureActive()
                                    val mime = cursor.getString(2)
                                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                                    val size = if (cursor.isNull(3)) -1L else cursor.getLong(3)
                                    if (mime == null || size > KlyroFileSafety.MAX_FILE_BYTES) {
                                        skippedFiles++
                                        continue
                                    }
                                    try {
                                        val name = KlyroFileSafety.safeName(cursor.getString(1), "file")
                                        val item = DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                                        KlyroFileSafety.verifyDestination(destination, paths.home)
                                        val temporary = File.createTempFile(".klyro-", ".tmp", destination)
                                        try {
                                            contentResolver.openInputStream(item)?.use { input ->
                                                FileOutputStream(temporary).use { output ->
                                                    KlyroFileSafety.copyLimited(input, output) { transferContext.ensureActive() }
                                                }
                                            } ?: throw IOException("Cannot open file")
                                            transferContext.ensureActive()
                                            KlyroFileSafety.commitImport(temporary, destination, name, paths.home)
                                            imported++
                                        } finally {
                                            temporary.delete()
                                        }
                                    } catch (_: Exception) {
                                        transferContext.ensureActive()
                                        skippedFiles++
                                    }
                                }
                            } ?: throw IOException("Cannot read authorized folder")
                        } catch (_: Exception) {
                            transferContext.ensureActive()
                            // A revoked or broken provider must not block other grants.
                            skippedFolders++
                        }
                    }
                    if (readableFolders == 0) {
                        throw IOException("No readable authorized folders; reconnect a folder")
                    }
                    FolderImportSummary(imported, skippedFolders, skippedFiles,
                        imported >= 30 || scanned >= scanLimit)
                }
            }
            val message = result.fold(
                onSuccess = { (count, skipped, skippedFiles, reachedLimit) ->
                    (if (count == 0) "No files imported" else "Imported ${KlyroCounts.of(count, "file")} to ~/storage-imports") +
                        (if (skipped > 0) " · ${KlyroCounts.of(skipped, "folder")} unavailable; reconnect and retry" else "") +
                        (if (skippedFiles > 0) " · ${KlyroCounts.of(skippedFiles, "file")} skipped" else "") +
                        (if (reachedLimit) " · Import limit reached" else "")
                },
                onFailure = { "Storage import failed: " + KlyroDiagnostics.storageFailure(it) }
            )
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun chooseStorageFolder() {
        storageFolderLauncher.launch(null)
    }

    private val importFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            launchStorageImport {
                val result = withContext(Dispatchers.IO) {
                    val transferContext = currentCoroutineContext()
                    runCatching {
                        val paths = OrynPaths(
                            applicationContext.filesDir,
                            File(applicationContext.applicationInfo.nativeLibraryDir)
                        )
                        val destinationDir = File(paths.home, "imports")
                        KlyroFileSafety.verifyDestination(destinationDir, paths.home)
                        var sourceName = "imported-file"
                        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                sourceName = cursor.getString(0) ?: sourceName
                            }
                        }
                        val safeName = KlyroFileSafety.safeName(sourceName)
                        KlyroFileSafety.verifyDestination(destinationDir, paths.home)
                        val temporary = File.createTempFile(".klyro-import-", ".tmp", destinationDir)
                        try {
                            contentResolver.openInputStream(uri)?.use { input ->
                                FileOutputStream(temporary).use { output ->
                                    KlyroFileSafety.copyLimited(input, output) { transferContext.ensureActive() }
                                }
                            } ?: throw IOException("Cannot open selected file")
                            transferContext.ensureActive()
                            KlyroFileSafety.commitImport(temporary, destinationDir, safeName, paths.home).name
                        } finally {
                            if (temporary.exists()) temporary.delete()
                        }
                    }
                }
                result.onSuccess {
                    Toast.makeText(this@MainActivity, "Imported: ~/imports/" + it, Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(this@MainActivity, "Import failed: " + KlyroDiagnostics.storageFailure(it), Toast.LENGTH_LONG).show()
                }
            }
        }

    private val exportFileLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val relativePath = pendingExportPath
            pendingExportPath = null
            if (uri != null && relativePath != null) fileExport.export(relativePath, uri)
        }

    private fun chooseFileToExport() {
        if (preparingExport || pendingExportPath != null ||
            fileExport.transfer.value != KlyroFileExportModel.Transfer.Idle) {
            Toast.makeText(this, "Finish the current export first", Toast.LENGTH_SHORT).show()
            return
        }
        exportPathError = null
        showExportPathDialog = true
    }

    private fun prepareExportDestination() {
        if (preparingExport || pendingExportPath != null) return
        val relativePath = exportRelativePath
        preparingExport = true
        exportPathError = null
        lifecycleScope.launch {
            try {
                val sourceName = withContext(Dispatchers.IO) {
                    val home = OrynPaths(filesDir, File(applicationInfo.nativeLibraryDir)).home
                    KlyroFileSafety.exportFile(home, relativePath).name
                }
                if (!showExportPathDialog) return@launch
                pendingExportPath = relativePath
                exportFileLauncher.launch(sourceName)
                showExportPathDialog = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                pendingExportPath = null
                exportPathError = if (error is KlyroFileSafety.InvalidExportSource) error.message
                    else KlyroDiagnostics.storageFailure(error)
            } finally {
                preparingExport = false
            }
        }
    }

    private fun chooseFileToImport() {
        importFileLauncher.launch(arrayOf("*/*"))
    }

    private var installer: TermuxBootstrapInstaller? = null
    private var runtimeInstaller: ProotRuntimeInstaller? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingStorageRequestToken =
            savedInstanceState?.getString("klyro_pending_storage_request")
        deferredStorageFolderPicker = savedInstanceState
            ?.getBoolean("klyro_deferred_storage_picker", false) ?: false
        exportRelativePath = savedInstanceState?.getString("klyro_export_path").orEmpty()
        showExportPathDialog = savedInstanceState?.getBoolean("klyro_export_dialog") ?: false
        exportPathError = savedInstanceState?.getString("klyro_export_error")
        pendingExportPath = savedInstanceState?.getString("klyro_pending_export_path")
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                fileExport.transfer.collect { result ->
                    if (result is KlyroFileExportModel.Transfer.Finished && fileExport.consume(result)) {
                        Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        showTechnicalDetails = savedInstanceState?.getBoolean("klyro_show_technical_details") ?: false
        if (terminalState.hasLiveSessions()) KlyroSessionService.ensureRunning(this)
        // Navigation is Activity UI state, independent of live PTY ownership.
        showWelcomeScreen = savedInstanceState?.getBoolean("klyro_show_welcome", false) ?: false
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        // The bars are transparent; draw a matching fallback behind system insets.
        // The Compose root paints the actual active-screen color edge to edge.
        window.decorView.setBackgroundColor(activePalette.chrome.toArgb())

        try {
            installer = TermuxBootstrapInstaller(this)
            runtimeInstaller = ProotRuntimeInstaller(this)
            val manager = TerminalSessionManager(this)
            statusMessage = manager.getReadinessMessage()
            bootstrapInstalled = manager.getPaths().isBootstrapInstalled()
            runtimeInstalled = manager.isRuntimeInstalled()
        } catch (error: IOException) {
            technicalErrorDetails = KlyroDiagnostics.summarize(error)
            statusMessage = "Klyro couldn't verify its private environment."
        }

        // An Android process restart cannot preserve a PTY. Never pretend the
        // previous process's sessions survived when the ViewModel is empty.
        sessionLossNoticePending = KlyroSessionRecovery.restoreNotice(
            previouslyPending = savedInstanceState?.getBoolean("klyro_session_loss_pending") == true,
            previouslyHadSessions = savedInstanceState?.getBoolean("klyro_had_sessions") == true,
            retainedCount = terminalState.sessions.size
        )
        if (sessionLossNoticePending) showWelcomeScreen = true

        com.oryn.terminal.diagnostics.FreezeRecorder.start(applicationContext)
        if (intent?.getBooleanExtra("freeze_reports", false) == true)
            com.oryn.terminal.diagnostics.FreezeRecorder.openReports.value = true
        setContent {
            val themePreferences = remember {
                getSharedPreferences("klyro_ui_theme", MODE_PRIVATE)
            }
            var themeMode by remember {
                mutableStateOf(
                    KlyroColors.normalizedThemeMode(
                        themePreferences.getString("theme_mode", "system")
                    )
                )
            }
            var accentId by remember {
                mutableStateOf(KlyroColors.normalizedAccent(
                    themePreferences.getString("accent_id", "mint")
                ))
            }
            val darkTheme = themeMode == "dark" || themeMode == "mono-black" ||
                (themeMode == "system" && isSystemInDarkTheme())
            val palette = remember(darkTheme, accentId, themeMode) {
                if (themeMode.startsWith("mono-")) KlyroColors.monochrome(themeMode)
                else KlyroColors.create(darkTheme, accentId)
            }
            // SideEffect runs after EVERY recomposition, including every
            // output-revision tick emitted by pkg/apt. Binder/window insets
            // calls are only necessary when chrome or the theme changes.
            SideEffect {
                if (appliedTerminalPalette != palette) {
                    activePalette = palette
                    KlyroTerminalPalette.apply(palette, terminalState.sessions.map { it.session })
                    terminalState.viewClient?.invalidateTerminal()
                    appliedTerminalPalette = palette
                    window.decorView.setBackgroundColor(palette.chrome.toArgb())
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        window.isNavigationBarContrastEnforced = false
                        window.isStatusBarContrastEnforced = false
                    }
                    val controller = WindowInsetsControllerCompat(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
            // Animate only Compose colors. Native PTY palette and system bars keep
            // their final values, avoiding per-frame native and Binder updates.
            val motionEnabled = rememberHomeMotionEnabled()
            val visualPalette = com.oryn.terminal.ui.rememberAnimatedKlyroPalette(palette, motionEnabled)
            CompositionLocalProvider(LocalKlyroColors provides visualPalette,
                LocalKlyroMotionEnabled provides motionEnabled) {
                MaterialTheme(
                    colorScheme = if (darkTheme) darkColorScheme(
                        surface = visualPalette.chrome,
                        primary = visualPalette.accent,
                        onPrimary = visualPalette.onAccent,
                        secondary = visualPalette.accent,
                        onSecondary = visualPalette.onAccent,
                        surfaceVariant = visualPalette.tile,
                        onSurfaceVariant = visualPalette.muted,
                        outline = visualPalette.muted,
                        error = visualPalette.danger,
                        background = visualPalette.background,
                        onBackground = visualPalette.foreground,
                        onSurface = visualPalette.foreground
                    ) else lightColorScheme(
                        surface = visualPalette.chrome,
                        primary = visualPalette.accent,
                        onPrimary = visualPalette.onAccent,
                        secondary = visualPalette.accent,
                        onSecondary = visualPalette.onAccent,
                        surfaceVariant = visualPalette.tile,
                        onSurfaceVariant = visualPalette.muted,
                        outline = visualPalette.muted,
                        error = visualPalette.danger,
                        background = visualPalette.background,
                        onBackground = visualPalette.foreground,
                        onSurface = visualPalette.foreground
                    )
                ) {
                // Material3 and foundation controls share the same transparent
                // touch feedback. Accessibility focus and real haptics remain active.
                com.oryn.terminal.ui.KlyroTransparentTouchFeedback {
                com.oryn.terminal.ui.FreezeRecoveryNotice()
                LaunchedEffect(Unit) {
                    androidx.compose.runtime.withFrameNanos { }
                    com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.FIRST_FRAME)
                }
                OrynTerminalApp(
                    darkChrome = darkTheme,
                    themeMode = themeMode,
                    accentId = accentId,
                    onAccentIdChange = { selected ->
                        accentId = KlyroColors.normalizedAccent(selected)
                        themePreferences.edit().putString("accent_id", accentId).apply()
                    },
                    onThemeModeChange = { selected ->
                        if (selected in KlyroColors.themeModes) {
                            themeMode = selected
                            themePreferences.edit().putString("theme_mode", selected).apply()
                        }
                    },
                    progress = installProgress,
                    installing = isInstalling,
                    launchingBash = bashLaunchInProgress,
                    status = statusMessage,
                    runtimeVerified = runtimeVerified,
                    runtimeHasWarnings = runtimeHasWarnings,
                    bashStarted = bashStarted,
                    verifyingRuntime = isVerifyingRuntime,
                    technicalErrorDetails = technicalErrorDetails,
                    showTechnicalDetails = showTechnicalDetails,
                    onToggleTechnicalDetails = {
                        showTechnicalDetails = !showTechnicalDetails
                    },
                    onCopyTechnicalDetails = {
                        val details = technicalErrorDetails
                        if (!details.isNullOrBlank()) {
                            val copied = runCatching {
                                val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
                                    ?: error("Clipboard service unavailable")
                                clipboard.setPrimaryClip(ClipData.newPlainText("Klyro technical details", details))
                                true
                            }.getOrDefault(false)
                            Toast.makeText(
                                this,
                                if (copied) "Technical details copied" else "Clipboard unavailable",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    bootstrapInstalled = bootstrapInstalled,
                    runtimeInstalled = runtimeInstalled,
                    session = if (showWelcomeScreen) null else terminalState.activeSession,
                    hasRunningSessions = terminalState.sessions.isNotEmpty(),
                    hasLiveSessions = terminalState.hasLiveSessions(),
                    tabs = terminalState.displayTabs,
                    activeTabId = terminalState.activeTabId,
                    outputRevision = terminalState.outputRevision(terminalState.activeTabId),
                    workspaces = workspaceStore.entries,
                    selectedWorkspaceId = workspaceStore.activeId,
                    tabWorkspaces = terminalState.tabWorkspaceIds,
                    tabsWithUnreadOutput = terminalState.tabsWithUnreadOutput,
                    finishedTabIds = terminalState.finishedTabIds,
                    jobSessions = terminalState.sessions.associate { it.id to it.session },
                    lastOutputElapsedMs = terminalState.lastOutputElapsedMs,
                    onSelectWorkspace = { workspaceStore.select(it) },
                    onCreateWorkspace = { workspaceStore.create(it) != null },
                    onRenameWorkspace = { id, name -> workspaceStore.rename(id, name) },
                    onSetWorkspaceDirectory = workspaceStore::setStartDirectory,
                    onDeleteWorkspace = { id ->
                        if (!workspaceStore.delete(id)) false
                        else {
                            terminalState.resetWorkspace(id)
                            true
                        }
                    },
                    onAssignWorkspace = { tabId, workspaceId ->
                        if (workspaceStore.entries.any { it.id == workspaceId }) {
                            terminalState.assignWorkspace(tabId, workspaceId)
                        }
                    },
                    currentSessionId = { terminalState.activeTabId },
                    onSelectTab = terminalState::selectTab,
                    onRenameTab = terminalState::renameTab,
                    onCloseTab = { id ->
                        terminalState.closeTab(id)
                        if (!terminalState.hasRunningPtys()) KlyroSessionService.stopIfEmpty(this)
                    },
                    onNewTab = ::launchBash,
                    onReturnHome = { showWelcomeScreen = true },
                    onImportFile = ::chooseFileToImport,
                    onExportFile = ::chooseFileToExport,
                    exportUiVisible = showExportPathDialog || pendingExportPath != null,
                    onSetupStorage = ::chooseStorageFolder,
                    onImportStorageFolder = ::importFromAuthorizedFolder,
                    terminalTitle = terminalState.terminalTitle,
                    sessionClient = terminalState.sessionClient,
                    viewClient = terminalState.viewClient,
                    sessionFailureMessage = terminalState.sessionFailureMessage,
                    nativePasteRequest = terminalState.pendingNativePaste,
                    onNativePasteConsumed = terminalState::clearNativePaste,
                    onInstall = ::handlePrimaryAction,
                    onRepair = { installEnvironment(forceBootstrapRepair = true) },
                    onLaunch = {
                        if (terminalState.sessions.isNotEmpty()) showWelcomeScreen = false
                        else launchBash()
                    },
                    onClose = ::closeBash,
                    onRecheck = ::verifyRuntime
                )
                if (sessionLossNoticePending) {
                    KlyroModalTheme {
                        AlertDialog(
                            onDismissRequest = { sessionLossNoticePending = false },
                            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                            containerColor = visualPalette.sheet,
                            title = { Text("Previous sessions ended") },
                            text = { Text(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE) },
                            confirmButton = {
                                TextButton(
                                    onClick = { sessionLossNoticePending = false },
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                ) { Text("Got it") }
                            }
                        )
                    }
                } else if (showExportPathDialog) {
                    KlyroModalTheme {
                        AlertDialog(
                            onDismissRequest = {
                                showExportPathDialog = false
                                exportPathError = null
                            },
                            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                            containerColor = visualPalette.sheet,
                            title = { Text("Export a private file") },
                            text = {
                                OutlinedTextField(
                                    value = exportRelativePath,
                                    onValueChange = {
                                        exportRelativePath = KlyroTextLimit.takeCodePoints(it, 512)
                                        exportPathError = null
                                    },
                                    label = { Text("Path relative to HOME") },
                                    enabled = !preparingExport,
                                    singleLine = true,
                                    isError = exportPathError != null,
                                    supportingText = {
                                        Text(
                                            exportPathError
                                                ?: "Choose a file up to 32 MiB inside HOME, for example imports/notes.txt.",
                                            modifier = if (exportPathError != null)
                                                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                            else Modifier
                                        )
                                    },
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = ::prepareExportDestination,
                                    enabled = exportRelativePath.isNotBlank() && !preparingExport,
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(if (preparingExport) "Checking file…" else "Choose destination")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    showExportPathDialog = false
                                    exportPathError = null
                                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
                }
                }
            }
        }
        // A completed setup failure must not trigger an automatic retry on rotation.
        val previousSetup = KlyroSetupLedger.snapshot()
        when (KlyroSetupResumePolicy.decide(
            TermuxBootstrapInstaller.isBusy() || ProotRuntimeInstaller.isBusy(),
            bootstrapInstalled, previousSetup, terminalState.hasLiveSessions()
        )) {
            KlyroSetupResumeAction.OBSERVE -> observePreviousInstall()
            KlyroSetupResumeAction.SHOW_FAILURE -> {
                technicalErrorDetails = previousSetup?.details
                statusMessage = previousSetup?.message ?: "Setup failed. Review diagnostics."
            }
            KlyroSetupResumeAction.VERIFY_PROOT -> installProotRuntime()
            KlyroSetupResumeAction.IDLE -> Unit
        }
    }

    override fun onStart() {
        super.onStart()
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.STARTED)
    }

    override fun onResume() {
        com.oryn.terminal.diagnostics.FreezeRecorder.transition(com.oryn.terminal.diagnostics.FreezeEvents.Code.RESUMED)
        super.onResume()
        android.util.Log.i("KlyroLifecycle",
            "RESUME liveSessions=" + terminalState.sessions.size)
        // PTYs keep reading in the foreground service while this Activity is
        // backgrounded. Refresh their latest emulator screen once, rather
        // than replaying thousands of stale View invalidations on resume.
        window.decorView.removeCallbacks(resumeFrame)
        window.decorView.postOnAnimation(resumeFrame)
        terminalState.sessions.forEach { it.client.setUiActive(true) }
        if (deferredStorageFolderPicker) launchPendingStoragePicker()
        storageBridgeHandler.removeCallbacks(storageBridgePoller)
        storageBridgeHandler.post(storageBridgePoller)
    }

    override fun onPause() {
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.PAUSE_BEGIN)
        android.util.Log.i("KlyroLifecycle",
            "PAUSE liveSessions=" + terminalState.sessions.size)
        // Only pause UI callbacks; NEVER stop, close or signal a shell here.
        window.decorView.removeCallbacks(resumeFrame)
        terminalState.sessions.forEach { it.client.setUiActive(false) }
        storageBridgeHandler.removeCallbacks(storageBridgePoller)
        super.onPause()
        com.oryn.terminal.diagnostics.FreezeRecorder.transition(com.oryn.terminal.diagnostics.FreezeEvents.Code.PAUSED)
    }

    override fun onStop() {
        com.oryn.terminal.diagnostics.FreezeRecorder.transition(com.oryn.terminal.diagnostics.FreezeEvents.Code.STOPPED)
        android.util.Log.i("KlyroLifecycle",
            "STOP liveSessions=" + terminalState.sessions.size)
        super.onStop()
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_UP)
            com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.TOUCH_DISPATCH)
        return super.dispatchTouchEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.WINDOW_FOCUS, if (hasFocus) 1L else 0L)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("freeze_reports", false))
            com.oryn.terminal.diagnostics.FreezeRecorder.openReports.value = true
    }

    override fun onDestroy() {
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.DESTROYED)
        // Safety net for exceptional Activity teardown: no polling Runnable
        // from this Activity should retain a dead window or its callbacks.
        storageBridgeHandler.removeCallbacks(storageBridgePoller)
        android.util.Log.i("KlyroLifecycle",
            "DESTROY finishing=" + isFinishing +
                " configChange=" + isChangingConfigurations +
                " liveSessions=" + terminalState.sessions.size)
        // Never close any sessions here: the foreground service owns lifetime.
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("klyro_show_welcome", showWelcomeScreen)
        outState.putBoolean("klyro_session_loss_pending", sessionLossNoticePending)
        outState.putBoolean("klyro_had_sessions", terminalState.hasOpenSessions())
        outState.putString("klyro_pending_storage_request", pendingStorageRequestToken)
        outState.putBoolean("klyro_deferred_storage_picker", deferredStorageFolderPicker)
        outState.putString("klyro_export_path", exportRelativePath)
        outState.putBoolean("klyro_export_dialog", showExportPathDialog)
        outState.putString("klyro_export_error", exportPathError)
        outState.putString("klyro_pending_export_path", pendingExportPath)
        outState.putBoolean("klyro_show_technical_details", showTechnicalDetails)
        super.onSaveInstanceState(outState)
    }

    /**
     * On rotation, background workers keep their app-context and static gate.
     * The new Activity observes the old operation rather than starting a
     * competing installer. All UI updates run in lifecycleScope (main thread).
     */
    private fun observePreviousInstall() {
        if (observingPreviousInstall) return
        observingPreviousInstall = true
        isInstalling = true
        statusMessage = KlyroSetupLedger.snapshot()?.message ?: "Finishing previous environment setup…"
        lifecycleScope.launch {
            val started = android.os.SystemClock.elapsedRealtime()
            while ((TermuxBootstrapInstaller.isBusy() || ProotRuntimeInstaller.isBusy())
                    && android.os.SystemClock.elapsedRealtime() - started < 360_000L) {
                KlyroSetupLedger.snapshot()?.let { snapshot ->
                    if (snapshot.success == null) {
                        statusMessage = snapshot.message
                        installProgress = snapshot.progress
                    }
                }
                delay(1000L)
            }
            observingPreviousInstall = false
            isInstalling = false
            if (TermuxBootstrapInstaller.isBusy() || ProotRuntimeInstaller.isBusy()) {
                statusMessage = "Setup is still running. Reopen Klyro to check its result."
            } else {
                val previous = KlyroSetupLedger.snapshot()
                refreshReadiness()
                if (previous?.success == false) {
                    technicalErrorDetails = previous.details
                    showTechnicalDetails = false
                    statusMessage = previous.message
                } else {
                    when {
                        bootstrapInstalled && !runtimeInstalled && terminalState.hasLiveSessions() ->
                            statusMessage = "Sessions preserved. Close them before installing PRoot."
                        bootstrapInstalled && !runtimeInstalled -> installProotRuntime()
                        runtimeInstalled -> verifyRuntime()
                        else -> statusMessage = "Setup stopped before completion. Retry installation."
                    }
                }
            }
        }
    }

    private fun handlePrimaryAction() {
        if (isInstalling || isVerifyingRuntime) return
        if (runtimeInstalled) {
            verifyRuntime()
        } else if (terminalState.hasLiveSessions()) {
            Toast.makeText(this, "Close running sessions before installing the runtime",
                Toast.LENGTH_LONG).show()
        } else {
            installEnvironment()
        }
    }

    private fun verifyRuntime() {
        if (isVerifyingRuntime || isInstalling || !runtimeInstalled) return
        // Runtime verification must not dismiss an unrelated PTY failure.
        isVerifyingRuntime = true
        runtimeVerified = false
        runtimeHasWarnings = false
        bashStarted = false
        statusMessage = "Checking Bash, UID and package manager…"
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    TermuxBootstrapInstaller(applicationContext).migrateShellProfile()
                    TerminalSessionManager(applicationContext).verifyBash()
                }
            }
            isVerifyingRuntime = false
            result.onSuccess { verification ->
                bashStarted = verification.bashStarted
                runtimeVerified = verification.isEnvironmentReady()
                // Only the known mandoc line can be ignored; every other stderr
                // line remains a warning, even without a "WARNING" prefix.
                runtimeHasWarnings = verification.hasWarnings &&
                    !KlyroVerificationWarnings.suppressHarmlessWarning(
                        verification.diagnostics, verification.hasWarnings, runtimeVerified
                    )
                val cleanStderr = !runtimeHasWarnings
                technicalErrorDetails = if (runtimeVerified && cleanStderr) null else verification.diagnostics
                showTechnicalDetails = false
                statusMessage = when {
                    runtimeVerified && cleanStderr -> "Environment ready · Bash, UID, APT and pkg verified."
                    runtimeVerified -> "Ready with warnings · Bash, UID, APT and pkg passed. Open the technical details to see the warnings."
                    bashStarted -> "Bash starts, but the environment is incomplete. Review diagnostics."
                    else -> "Bash startup failed. Review diagnostics."
                }
            }.onFailure { error ->
                runtimeVerified = false
                runtimeHasWarnings = false
                bashStarted = false
                technicalErrorDetails = KlyroDiagnostics.summarize(error)
                showTechnicalDetails = false
                statusMessage = "Klyro couldn't complete the environment check. Review diagnostics."
            }
        }
    }

    private fun installEnvironment(forceBootstrapRepair: Boolean = false) {
        if (isInstalling || isVerifyingRuntime) return
        if (forceBootstrapRepair && terminalState.hasLiveSessions()) {
            Toast.makeText(this, "Close running sessions before repairing the bootstrap", Toast.LENGTH_LONG).show()
            return
        }
        if (TermuxBootstrapInstaller.isBusy() || ProotRuntimeInstaller.isBusy()) {
            observePreviousInstall()
            return
        }
        if (bootstrapInstalled && !forceBootstrapRepair) {
            installProotRuntime()
            return
        }

        val activeInstaller = installer ?: run {
            statusMessage = "Installer is unavailable. Restart Klyro and try again."
            return
        }
        technicalErrorDetails = null
        showTechnicalDetails = false
        bashStarted = false
        runtimeVerified = false
        runtimeHasWarnings = false
        isInstalling = true
        installProgress = 0
        statusMessage = "Preparing Klyro's private environment…"
        KlyroSetupLedger.begin("bootstrap", statusMessage)

        activeInstaller.install(object : TermuxBootstrapInstaller.Listener {
            override fun onProgress(stage: String, percent: Int) {
                KlyroSetupLedger.progress("bootstrap", stage, percent)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    installProgress = percent.coerceIn(0, 100)
                    statusMessage = stage
                }
            }

            override fun onComplete(success: Boolean, message: String) {
                KlyroSetupLedger.finish("bootstrap", success, message, activeInstaller.getLastErrorDetails())
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    bootstrapInstalled = success
                    statusMessage = message
                    if (success) {
                        installProotRuntime()
                    } else {
                        isInstalling = false
                        technicalErrorDetails = activeInstaller.getLastErrorDetails()
                        showTechnicalDetails = false
                        refreshReadiness()
                        statusMessage = message
                    }
                }
            }
        })
    }

    private fun installProotRuntime() {
        if (isVerifyingRuntime) return
        if (ProotRuntimeInstaller.isBusy()) {
            observePreviousInstall()
            return
        }
        val activeInstaller = runtimeInstaller ?: run {
            isInstalling = false
            statusMessage = "Proot installer is unavailable. Restart Klyro and try again."
            return
        }
        technicalErrorDetails = null
        showTechnicalDetails = false
        bashStarted = false
        runtimeVerified = false
        runtimeHasWarnings = false
        isInstalling = true
        installProgress = 0
        statusMessage = "Installing Klyro's verified ARM64 PRoot runtime…"
        KlyroSetupLedger.begin("proot", statusMessage)

        activeInstaller.install(object : ProotRuntimeInstaller.Listener {
            override fun onProgress(stage: String, percent: Int) {
                KlyroSetupLedger.progress("proot", stage, percent)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    installProgress = percent.coerceIn(0, 100)
                    statusMessage = stage
                }
            }

            override fun onComplete(success: Boolean, message: String) {
                KlyroSetupLedger.finish("proot", success, message, activeInstaller.getLastErrorDetails())
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    isInstalling = false
                    refreshReadiness()
                    if (!success) {
                        runtimeInstalled = false
                        runtimeVerified = false
                        technicalErrorDetails = activeInstaller.getLastErrorDetails()
                        showTechnicalDetails = false
                        statusMessage = message
                    } else if (runtimeInstalled) {
                        verifyRuntime()
                    }
                }
            }
        })
    }

    data class DiagnosticStressResult(val started: Boolean, val message: String)

    /** Prepares a disposable diagnostic on IO; PTY initialization stays on the main thread. */
    suspend fun startDiagnosticStress(): DiagnosticStressResult {
        if (!BuildConfig.DEBUG) return DiagnosticStressResult(false, "Diagnostic build required.")
        if (terminalState.sessions.size >= 8)
            return DiagnosticStressResult(false, "Maximum 8 sessions; test not started.")

        val id = terminalState.reserveTabId()
        var attached = false
        return try {
            val client = OrynTerminalSessionClient(applicationContext, terminalState.listenerFor(id))
            // TerminalSessionManager creates private directory layout and resolves
            // PRoot/command paths. Never do this work inside a UI button callback.
            val session = withContext(Dispatchers.IO) {
                val manager = TerminalSessionManager(applicationContext)
                manager.startBash("Stability test", client)
            }
            // Another button/Activity may have added a session while IO was busy.
            if (terminalState.sessions.size >= 8) {
                DiagnosticStressResult(false, "Maximum 8 sessions; test not started.")
            } else {
                terminalState.attachSession(session, client, OrynTerminalViewClient(applicationContext), id)
                attached = true
                terminalState.renameTab(id, "Stability test")
                // Termux requires emulator initialization and callbacks on main.
                session.updateSize(80, 24)
                KlyroSessionService.ensureRunning(this)
                showWelcomeScreen = false
                val bytes = com.oryn.terminal.diagnostics.StabilityScenario.COMMAND.toByteArray(Charsets.UTF_8)
                if (!session.tryWrite(bytes, 0, bytes.size)) {
                    DiagnosticStressResult(false, "Test input rejected; diagnostic tab retained.")
                } else {
                    com.oryn.terminal.diagnostics.FreezeRecorder.recordStabilityRun(id)
                    DiagnosticStressResult(true,
                        "Command queued in separate tab. Go Home → another app → return. Check for the END marker.")
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            if (attached) {
                terminalState.closeTab(id)
                KlyroSessionService.stopIfEmpty(this)
            }
            throw cancelled
        } catch (e: Exception) {
            if (attached) {
                terminalState.closeTab(id)
                KlyroSessionService.stopIfEmpty(this)
            }
            DiagnosticStressResult(false,
                "Test not started (${e.javaClass.simpleName}); existing sessions preserved.")
        }
    }

    private fun launchBash() {
        if (bashLaunchInProgress) return
        if (terminalState.sessions.size >= 8) {
            Toast.makeText(this, "Maximum of 8 sessions. Close one to continue.",
                Toast.LENGTH_SHORT).show()
            return
        }
        val targetWorkspaceId = workspaceStore.activeId
        val targetDirectory = workspaceStore.entries.firstOrNull { it.id == targetWorkspaceId }
            ?.startDirectory.orEmpty()
        bashLaunchInProgress = true
        lifecycleScope.launch {
            val tabId = terminalState.reserveTabId()
            val newSessionClient = OrynTerminalSessionClient(
                applicationContext, terminalState.listenerFor(tabId))
            var attached = false
            try {
                // Private directory and PRoot path resolution belongs on IO.
                val newSession = withContext(Dispatchers.IO) {
                    val manager = TerminalSessionManager(applicationContext)
                    manager.startBash("Bash", newSessionClient, targetDirectory)
                }
                if (workspaceStore.entries.none { it.id == targetWorkspaceId }) {
                    Toast.makeText(this@MainActivity,
                        "Workspace removed. Select another workspace and try again.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                // Another entry point can fill the eighth slot while IO runs.
                if (terminalState.sessions.size >= 8) {
                    Toast.makeText(this@MainActivity,
                        "Maximum of 8 sessions. Close one to continue.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                KlyroTerminalPalette.apply(activePalette, terminalState.sessions.map { it.session })
                val newViewClient = OrynTerminalViewClient(applicationContext)
                terminalState.attachSession(newSession, newSessionClient, newViewClient,
                    tabId, workspaceId = targetWorkspaceId)
                attached = true
                KlyroSessionService.ensureRunning(this@MainActivity)
                showWelcomeScreen = false
            } catch (_: KlyroWorkspaceDirectory.Unavailable) {
                Toast.makeText(this@MainActivity,
                    "Start folder unavailable. Change or clear it in Workspaces.", Toast.LENGTH_LONG).show()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                if (attached) {
                    terminalState.closeTab(tabId)
                    KlyroSessionService.stopIfEmpty(this@MainActivity)
                }
                throw cancelled
            } catch (error: Exception) {
                if (attached) {
                    terminalState.closeTab(tabId)
                    KlyroSessionService.stopIfEmpty(this@MainActivity)
                }
                runtimeVerified = false
                bashStarted = false
                technicalErrorDetails = KlyroDiagnostics.summarize(error)
                showTechnicalDetails = false
                statusMessage = "Klyro couldn't start Bash. Check the technical details."
                Toast.makeText(this@MainActivity,
                    "Couldn't start Bash. See Home for details.", Toast.LENGTH_LONG).show()
            } finally {
                if (!attached) newSessionClient.dispose()
                bashLaunchInProgress = false
            }
        }
    }

    private fun closeBash() {
        terminalState.closeSession()
        if (!terminalState.hasRunningPtys()) KlyroSessionService.stopIfEmpty(this)
    }

    private fun refreshReadiness() {
        try {
            val manager = TerminalSessionManager(this)
            bootstrapInstalled = manager.getPaths().isBootstrapInstalled()
            runtimeInstalled = manager.isRuntimeInstalled()
            runtimeVerified = false
            runtimeHasWarnings = false
            bashStarted = false
            if (runtimeInstalled) {
                statusMessage = "Runtime installed · Bash startup has not been verified on this device."
            } else {
                statusMessage = manager.getReadinessMessage()
            }
        } catch (error: IOException) {
            bootstrapInstalled = false
            runtimeInstalled = false
            technicalErrorDetails = KlyroDiagnostics.summarize(error)
            showTechnicalDetails = false
            statusMessage = "Klyro couldn't validate its private environment."
        }
    }

}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun OrynTerminalApp(
    darkChrome: Boolean,
    themeMode: String,
    accentId: String,
    onAccentIdChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    progress: Int,
    installing: Boolean,
    launchingBash: Boolean,
    status: String,
    runtimeVerified: Boolean,
    runtimeHasWarnings: Boolean,
    bashStarted: Boolean,
    verifyingRuntime: Boolean,
    technicalErrorDetails: String?,
    showTechnicalDetails: Boolean,
    onToggleTechnicalDetails: () -> Unit,
    onCopyTechnicalDetails: () -> Unit,
    bootstrapInstalled: Boolean,
    runtimeInstalled: Boolean,
    session: TerminalSession?,
    hasRunningSessions: Boolean,
    hasLiveSessions: Boolean,
    tabs: List<Pair<Long, String>>,
    activeTabId: Long?,
    outputRevision: Long,
    workspaces: List<KlyroWorkspaceCatalog.Entry>,
    selectedWorkspaceId: String,
    tabWorkspaces: Map<Long, String>,
    tabsWithUnreadOutput: Set<Long>,
    finishedTabIds: Set<Long>,
    jobSessions: Map<Long, TerminalSession>,
    lastOutputElapsedMs: Map<Long, Long>,
    onSelectWorkspace: (String) -> Unit,
    onCreateWorkspace: (String) -> Boolean,
    onRenameWorkspace: (String, String) -> Boolean,
    onSetWorkspaceDirectory: (String, String) -> Boolean,
    onDeleteWorkspace: (String) -> Boolean,
    onAssignWorkspace: (Long, String) -> Unit,
    currentSessionId: () -> Long?,
    onSelectTab: (Long) -> Unit,
    onRenameTab: (Long, String) -> Unit,
    onCloseTab: (Long) -> Unit,
    onNewTab: () -> Unit,
    onReturnHome: () -> Unit,
    onImportFile: () -> Unit,
    onExportFile: () -> Unit,
    exportUiVisible: Boolean,
    onSetupStorage: () -> Unit,
    onImportStorageFolder: () -> Unit,
    terminalTitle: String,
    sessionClient: OrynTerminalSessionClient?,
    viewClient: OrynTerminalViewClient?,
    sessionFailureMessage: String?,
    nativePasteRequest: TerminalSessionViewModel.NativePasteRequest?,
    onNativePasteConsumed: (TerminalSessionViewModel.NativePasteRequest) -> Unit,
    onInstall: () -> Unit,
    onRepair: () -> Unit,
    onLaunch: () -> Unit,
    onClose: () -> Unit,
    onRecheck: () -> Unit
) {
    // Setup and terminal chrome share the same persisted appearance selection.
    // Each role keeps its contrast in both Klyro Soft Mint and Klyro Dark.
    val ui = LocalKlyroColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val homeStatus = KlyroHomeStatusPolicy.resolve(status, sessionFailureMessage)
    // Preserve the plugin route across rotation; navigating back never stops a PTY.
    var showPlugins by rememberSaveable { mutableStateOf(false) }
    var showHomeSettings by rememberSaveable { mutableStateOf(false) }
    var showHomeWorkspaces by rememberSaveable { mutableStateOf(false) }
    // Keep the saveable position alive when Plugins or Terminal replaces Home.
    val homeScrollState = rememberScrollState()
    var homeLauncherIcon by remember(context) {
        mutableStateOf(KlyroBrandChoice.DEFAULT)
    }
    LaunchedEffect(showHomeSettings) {
        if (!showHomeSettings) {
            // PackageManager uses Binder; keep it off the UI thread and out of composition.
            homeLauncherIcon = withContext(Dispatchers.IO) {
                KlyroBrandChoice.selected(context)
            }
        }
    }
    // Settings must remain available even before Bash can start.
    val homeFontPrefs = remember(context) {
        context.getSharedPreferences("klyro_terminal_preferences", android.content.Context.MODE_PRIVATE)
    }
    var homeFontSize by remember(context) {
        mutableStateOf(KlyroTerminalFonts.normalizeSize(homeFontPrefs.getFloat("font_size_sp", KlyroTerminalFonts.DEFAULT_SIZE)))
    }
    var homeFontFamily by remember(context) {
        mutableStateOf(KlyroTerminalFonts.normalize(
            homeFontPrefs.getString("font_family", "system")
        ))
    }
    var homeModifierRevision by remember { mutableIntStateOf(0) }
    LaunchedEffect(showHomeSettings) {
        if (showHomeSettings) {
            homeFontSize = KlyroTerminalFonts.normalizeSize(homeFontPrefs.getFloat("font_size_sp", KlyroTerminalFonts.DEFAULT_SIZE))
            homeFontFamily = KlyroTerminalFonts.normalize(
                homeFontPrefs.getString("font_family", "system"))
        }
    }
    val homeModifiers = remember(viewClient, homeModifierRevision) {
        buildSet {
            if (viewClient?.isControlDown() == true) add("Ctrl")
            if (viewClient?.isAltDown() == true) add("Alt")
            if (viewClient?.isShiftDown() == true) add("Shift")
            if (viewClient?.isFnDown() == true) add("Fn")
        }
    }
    var showRepairConfirmation by rememberSaveable { mutableStateOf(false) }
    val warningLines = remember(technicalErrorDetails) {
        KlyroVerificationWarnings.unexpectedLines(technicalErrorDetails.orEmpty()).distinct()
    }
    val badge = KlyroRuntimeBadgePolicy.resolve(
        installing, verifyingRuntime, runtimeVerified, runtimeHasWarnings,
        bashStarted, runtimeInstalled, bootstrapInstalled,
        technicalErrorDetails != null
    )
    val stateLabel = badge.label.lowercase(java.util.Locale.ROOT)
        .replaceFirstChar { it.titlecase() }
    val calmHomeReady = badge.severity == KlyroRuntimeBadgeSeverity.READY &&
        technicalErrorDetails == null && homeStatus.terminalFailure == null
    val homeWorkspaceName = workspaces.firstOrNull { it.id == selectedWorkspaceId }?.name ?: "General"
    val recentSession = homeRecentSession(activeTabId, tabs, tabWorkspaces,
        workspaces.associate { it.id to it.name }, finishedTabIds)
    val recentPty = recentSession?.let { jobSessions[it.id] }
    var recentDirectory by remember(recentSession?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(session, showPlugins, recentSession?.id, recentPty) {
        if (session == null && !showPlugins && recentPty != null) {
            recentDirectory = withContext(Dispatchers.IO) {
                runCatching {
                    val home = OrynPaths(context.filesDir,
                        File(context.applicationInfo.nativeLibraryDir)).home.absolutePath
                    homeDisplayDirectory(recentPty.cwd, home)
                }.getOrNull()
            }
        }
    }
    fun resumeHomeTab(id: Long) {
        onSelectTab(id)
        if (currentSessionId() == id) {
            showHomeWorkspaces = false
            onLaunch()
        }
    }
    val stateColor = when (badge.severity) {
        KlyroRuntimeBadgeSeverity.READY -> ui.readyInk
        KlyroRuntimeBadgeSeverity.WARNING -> ui.warningInk
        KlyroRuntimeBadgeSeverity.ERROR -> ui.danger
        KlyroRuntimeBadgeSeverity.NEUTRAL -> ui.accent
    }

    val homeAction = KlyroHomeActionPolicy.decide(runtimeVerified, hasRunningSessions)
    // PTY output increments outputRevision and can recompose this whole
    // screen thousands of times during pkg install. The previous code did a
    // PackageManager binder query and filesystem usableSpace stat on EVERY
    // recomposition, including when Settings wasn't visible. A saturated
    // filesystem can stall the Android main thread for multiple seconds.
    var appVersion by remember(context) { mutableStateOf("unknown") }
    var diskFreeAtLaunch by remember(context) { mutableStateOf(-1L) }
    LaunchedEffect(context) {
        // Initial diagnostics are intentionally asynchronous. Both filesystem
        // statfs and PackageManager may stall behind dpkg/other binder work.
        val snapshot = withContext(Dispatchers.IO) {
            Pair(
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0)
                        .versionName ?: "unknown"
                }.getOrDefault("unknown"),
                runCatching { context.filesDir.usableSpace }.getOrDefault(-1L)
            )
        }
        appVersion = snapshot.first
        diskFreeAtLaunch = snapshot.second
    }
    val diagnosticReport = remember(
        appVersion, bootstrapInstalled, runtimeInstalled, runtimeVerified,
        runtimeHasWarnings, tabs.size, workspaces.size,
        diskFreeAtLaunch, technicalErrorDetails
    ) {
        KlyroHealthReport.format(
            appVersion, android.os.Build.VERSION.SDK_INT,
            bootstrapInstalled, runtimeInstalled, runtimeVerified,
            runtimeHasWarnings, tabs.size, workspaces.size,
            diskFreeAtLaunch, technicalErrorDetails
        )
    }
    val screenChrome = ui.chrome
    val homePatternVisibility = remember { HomePatternVisibility() }
    val homeVisible = !showPlugins &&
        !(session != null && sessionClient != null && viewClient != null)
    val compactHomeHeight = LocalConfiguration.current.screenHeightDp < 660
    val bannerHeight = if (compactHomeHeight) 148.dp else 256.dp
    val bannerSpace = if (compactHomeHeight) 80.dp else 194.dp
    // The cover is dark in every theme, so its status-bar icons must stay light.
    // Restore normal light-theme icons when navigating away from Home.
    LaunchedEffect(homeVisible, darkChrome, screenChrome) {
        (context as? ComponentActivity)?.let { activity ->
            WindowInsetsControllerCompat(activity.window, activity.window.decorView)
                .isAppearanceLightStatusBars = !homeVisible && !darkChrome
        }
    }

    Box(Modifier.fillMaxSize().background(screenChrome)) {
        if (homeVisible) {
            KlyroHomePixelCover(bannerHeight, screenChrome,
                animate = (!showHomeSettings && !showHomeWorkspaces) || homePatternVisibility.shouldAnimate,
                onBoundsChanged = { homePatternVisibility.coverBounds = it })
        }
        Surface(
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            color = if (homeVisible) Color.Transparent else screenChrome
        ) {
        if (showPlugins) {
            KlyroPluginsPage(onBack = { showPlugins = false })
        } else if (session != null && sessionClient != null && viewClient != null) {
            TerminalPane(
                session = session,
                darkChrome = darkChrome,
                themeMode = themeMode,
                accentId = accentId,
                onAccentIdChange = onAccentIdChange,
                onThemeModeChange = onThemeModeChange,
                title = terminalTitle,
                tabs = tabs,
                activeTabId = activeTabId,
                outputRevision = outputRevision,
                launchingBash = launchingBash,
                workspaces = workspaces,
                selectedWorkspaceId = selectedWorkspaceId,
                tabWorkspaces = tabWorkspaces,
                tabsWithUnreadOutput = tabsWithUnreadOutput,
                finishedTabIds = finishedTabIds,
                jobSessions = jobSessions,
                lastOutputElapsedMs = lastOutputElapsedMs,
                onSelectWorkspace = onSelectWorkspace,
                onCreateWorkspace = onCreateWorkspace,
                onRenameWorkspace = onRenameWorkspace,
                onSetWorkspaceDirectory = onSetWorkspaceDirectory,
                onDeleteWorkspace = onDeleteWorkspace,
                onAssignWorkspace = onAssignWorkspace,
                diagnosticReport = diagnosticReport,
                onRecheck = onRecheck,
                currentSessionId = currentSessionId,
                onSelectTab = onSelectTab,
                onRenameTab = onRenameTab,
                onCloseTab = onCloseTab,
                onNewTab = onNewTab,
                onReturnHome = onReturnHome,
                onImportFile = onImportFile,
                onExportFile = onExportFile,
                exportUiVisible = exportUiVisible,
                onSetupStorage = onSetupStorage,
                onImportStorageFolder = onImportStorageFolder,
                sessionClient = sessionClient,
                viewClient = viewClient,
                sessionFailureMessage = sessionFailureMessage,
                nativePasteRequest = nativePasteRequest,
                onNativePasteConsumed = onNativePasteConsumed,
                runtimeHasWarnings = runtimeHasWarnings,
                verifyingRuntime = verifyingRuntime,
                onClose = onClose
            )
        } else {
            // The primary action, runtime and tools are one scrollable group.
            // Avoid separating the CTA from its context with an empty viewport.
            Column(
                modifier = Modifier.fillMaxSize()
                    .padding(horizontal = KlyroUiMetrics.sheetGutter,
                        vertical = KlyroUiMetrics.spaceLg),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceLg)
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .verticalScroll(homeScrollState),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceLg)
                ) {
                // The identity sits just beneath the faded cover art.
                Spacer(Modifier.fillMaxWidth().height(bannerSpace))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(56.dp)
                            .klyroStaggeredEntrance(0, "home-brand")
                            .clip(RoundedCornerShape(17.dp))
                            .background(ui.tile),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                                if (homeLauncherIcon == KlyroBrandChoice.ALTERNATIVE)
                                    R.drawable.ic_klyro_brand_a else R.drawable.ic_klyro_brand_b
                            ),
                            contentDescription = "Klyro Shell logo",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("KLYRO", color = ui.foreground, fontSize = 23.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                            modifier = Modifier.semantics { heading() })
                        Text("SHELL · $homeWorkspaceName", color = ui.muted,
                            fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }

                // Keep the terminal action with the content it serves, not
                // isolated across an empty screen from the runtime and tools.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // An existing PTY remains reachable while runtime checks fail or run.
                    if (homeAction != KlyroHomeAction.NONE) {
                        if (homeAction == KlyroHomeAction.RESUME_SESSION && recentSession != null) {
                            KlyroHomeRecentSessionCard(recentSession, recentDirectory) {
                                resumeHomeTab(recentSession.id)
                            }
                        } else {
                        val launchSource = remember { MutableInteractionSource() }
                        val launchPressed by launchSource.collectIsPressedAsState()
                        Button(
                            interactionSource = launchSource,
                            onClick = onLaunch,
                            enabled = homeAction != KlyroHomeAction.START_BASH || !launchingBash,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ui.accent,
                                contentColor = ui.onAccent
                            ),
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                        ) {
                            if (launchingBash && homeAction == KlyroHomeAction.START_BASH) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                                    color = ui.onAccent)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                if (homeAction == KlyroHomeAction.RESUME_SESSION)
                                    "Return to terminal"
                                else if (launchingBash) "Starting Bash…"
                                else "Launch Bash",
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f).klyroPressScale(launchPressed),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Start
                            )
                            Icon(
                                painter = painterResource(R.drawable.hugeicons_chevron_right),
                                contentDescription = null,
                                tint = ui.onAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (!runtimeVerified) {
                        Button(
                            onClick = onInstall,
                            enabled = !installing && !verifyingRuntime &&
                                (!hasLiveSessions || runtimeInstalled),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hasRunningSessions) ui.tile else ui.accent,
                                contentColor = if (hasRunningSessions) ui.foreground else ui.onAccent,
                                disabledContainerColor = ui.tile,
                                disabledContentColor = ui.muted
                            ),
                            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                        ) {
                            Text(
                                KlyroHomeSetupLabelPolicy.label(
                                    installing, verifyingRuntime, runtimeInstalled,
                                    bootstrapInstalled, technicalErrorDetails != null,
                                    hasLiveSessions
                                ),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                        }
                }

                // Workspaces is a top-level destination, so it must stay
                // reachable from Home even before a second workspace exists.
                // Hiding this row until `size > 1` made the only Home route to
                // "New workspace" appear only after the user had already
                // created one from the terminal.
                Row(
                    Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                        .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
                        .clickable(role = Role.Button, onClickLabel = "Open workspaces") {
                            showHomeWorkspaces = true
                        }.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(painterResource(R.drawable.hugeicons_folder_01), null, tint = ui.muted,
                        modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Workspaces", color = ui.muted, style = MaterialTheme.typography.labelSmall)
                        Text(homeWorkspaceName, color = ui.foreground, style = MaterialTheme.typography.titleSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(painterResource(R.drawable.hugeicons_chevron_right), null, tint = ui.muted,
                        modifier = Modifier.size(20.dp))
                }

                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    color = if (calmHomeReady) screenChrome else ui.sheet,
                    shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
                    border = null
                ) {
                    Column(
                        modifier = Modifier.klyroStaggeredEntrance(1, "home-runtime-status").padding(if (calmHomeReady) 8.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val stackRuntimeAction = LocalDensity.current.fontScale >= 1.3f ||
                            LocalConfiguration.current.screenWidthDp < 360
                        val recheckAction: @Composable () -> Unit = {
                            KlyroSecondaryButton(
                                onClick = onRecheck,
                                enabled = !verifyingRuntime && !installing,
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .semantics {
                                        contentDescription = "Recheck environment"
                                        if (verifyingRuntime) stateDescription = "Checking environment"
                                        else if (installing) stateDescription = "Unavailable during installation"
                                    },
                                accentAction = true,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    if (verifyingRuntime) "Checking…" else "Recheck",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(if (calmHomeReady) 32.dp else 44.dp).background(
                                    stateColor.copy(alpha = .12f), RoundedCornerShape(14.dp)
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (badge.severity == KlyroRuntimeBadgeSeverity.READY) {
                                    Icon(
                                        painterResource(R.drawable.hugeicons_checkmark_circle_01),
                                        contentDescription = null,
                                        tint = stateColor,
                                        modifier = Modifier.size(if (calmHomeReady) 20.dp else 24.dp)
                                    )
                                } else {
                                    Text(
                                        if (badge.severity == KlyroRuntimeBadgeSeverity.NEUTRAL) "·" else "!",
                                        modifier = Modifier.clearAndSetSemantics { },
                                        color = stateColor, fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    stateLabel,
                                    color = ui.foreground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 20.sp
                                )
                                Text(
                                    if (badge.severity == KlyroRuntimeBadgeSeverity.READY)
                                        homeStatus.runtimeMessage.substringAfter(
                                            " · ", homeStatus.runtimeMessage)
                                    else homeStatus.runtimeMessage,
                                    modifier = Modifier.semantics {
                                        liveRegion = LiveRegionMode.Polite
                                    },
                                    color = if (runtimeHasWarnings) ui.warningInk
                                        else if (technicalErrorDetails != null) ui.danger
                                        else ui.muted,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                )
                            }
                            if (runtimeVerified && !stackRuntimeAction) recheckAction()
                        }
                        if (runtimeVerified && stackRuntimeAction) recheckAction()

                        homeStatus.terminalFailure?.let { failure ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = ui.dangerContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("TERMINAL SESSION",
                                        color = ui.danger,
                                        style = MaterialTheme.typography.labelSmall)
                                    Text(failure,
                                        color = ui.danger,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp)
                                }
                            }
                        }
                        if (runtimeHasWarnings && warningLines.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = ui.warningContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        if (warningLines.size == 1) "1 distinct runtime warning"
                                        else "${warningLines.size} distinct runtime warnings · first shown; open technical details for all",
                                        color = ui.warningInk, fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        warningLines.first(),
                                        color = ui.muted, fontSize = 12.sp, lineHeight = 17.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (technicalErrorDetails != null) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = onToggleTechnicalDetails,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        if (showTechnicalDetails) "Hide technical details"
                                        else "Show technical details",
                                        color = ui.accent,
                                        fontSize = 13.sp
                                    )
                                }
                                if (showTechnicalDetails) {
                                    TextButton(
                                        onClick = onCopyTechnicalDetails,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                            .semantics { contentDescription = "Copy technical details" },
                                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
                                    ) {
                                        Text("Copy", color = ui.accent, fontSize = 13.sp)
                                    }
                                }
                            }
                            if (showTechnicalDetails) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                                    color = ui.background,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(10.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        Text(
                                            technicalErrorDetails,
                                            color = ui.muted,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                        if (installing) {
                            LinearProgressIndicator(
                                progress = { (progress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = ui.accent,
                                trackColor = ui.tile
                            )
                            Text("$progress%", color = ui.accent, fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace)
                        }
                        if (KlyroRuntimeRepairPolicy.canOffer(
                                runtimeInstalled, runtimeVerified,
                                technicalErrorDetails != null, hasLiveSessions,
                                installing, verifyingRuntime
                            )) {
                            TextButton(
                                onClick = { showRepairConfirmation = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Repair private bootstrap", color = ui.warningInk) }
                        }
                    }
                }

                }
                KlyroHomeUtilityBar(
                    onPlugins = { showPlugins = true },
                    onSettings = { showHomeSettings = true }
                )
            }
        }
    }
    }
    if (showHomeWorkspaces && homeVisible) {
        CompositionLocalProvider(LocalHomePatternVisibility provides homePatternVisibility) {
            KlyroWorkspaceSheet(
                entries = workspaces, selectedId = selectedWorkspaceId,
                tabs = tabs, finishedTabIds = finishedTabIds,
                tabWorkspaces = tabWorkspaces, activeTabId = activeTabId,
                onSelectProject = onSelectWorkspace, onCreateProject = onCreateWorkspace,
                onRenameProject = onRenameWorkspace, onDeleteProject = onDeleteWorkspace,
                onAssignCurrentTab = { workspace ->
                    activeTabId?.takeIf { jobSessions[it]?.isRunning() == true }?.let { onAssignWorkspace(it, workspace) }
                },
                onSwitchTab = ::resumeHomeTab, onRenameTab = onRenameTab, onCloseTab = onCloseTab,
                onDismiss = { showHomeWorkspaces = false },
                onSetStartDirectory = onSetWorkspaceDirectory,
                onOpenTerminal = if (runtimeVerified && !installing && !verifyingRuntime && !launchingBash) onNewTab else null
            )
        }
    }
    if (showHomeSettings) {
        CompositionLocalProvider(LocalHomePatternVisibility provides homePatternVisibility) {
        KlyroSettingsSheet(
            initialSection = "home",
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            accentId = accentId,
            onAccentIdChange = onAccentIdChange,
            fontSizeSp = homeFontSize,
            fontFamilyId = homeFontFamily,
            onFontFamilyChange = { value ->
                homeFontFamily = KlyroTerminalFonts.normalize(value)
                homeFontPrefs.edit().putString("font_family", homeFontFamily).apply()
            },
            onFontChange = { size ->
                homeFontSize = KlyroTerminalFonts.normalizeSize(size)
                homeFontPrefs.edit().putFloat("font_size_sp", homeFontSize).apply()
            },
            onResetFont = {
                homeFontSize = KlyroTerminalFonts.DEFAULT_SIZE
                homeFontPrefs.edit().remove("font_size_sp").apply()
            },
            onResetModifiers = {
                viewClient?.setControlDown(false)
                viewClient?.setAltDown(false)
                viewClient?.setShiftDown(false)
                viewClient?.setFnDown(false)
                homeModifierRevision++
            },
            activeModifiers = homeModifiers,
            onSetupStorage = onSetupStorage,
            onImportStorageFolder = onImportStorageFolder,
            onImportFile = onImportFile,
            onExportFile = onExportFile,
            diagnosticReport = diagnosticReport,
            onRecheckEnvironment = onRecheck,
            verifyingRuntime = verifyingRuntime,
            onCopyDiagnostic = {
                val copied = runCatching {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as? ClipboardManager ?: error("Clipboard unavailable")
                    clipboard.setPrimaryClip(ClipData.newPlainText(
                        "Klyro health snapshot", diagnosticReport))
                }.isSuccess
                Toast.makeText(context,
                    if (copied) "Report copied" else "Clipboard unavailable",
                    Toast.LENGTH_SHORT).show()
            },
            onShareDiagnostic = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, diagnosticReport)
                }
                if (runCatching {
                        context.startActivity(Intent.createChooser(send, "Share Klyro report"))
                    }.isFailure) {
                    Toast.makeText(context, "No sharing app available",
                        Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showHomeSettings = false }
        )
        }
    }
    if (showRepairConfirmation) {
        KlyroModalTheme {
            AlertDialog(
                onDismissRequest = { showRepairConfirmation = false },
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = ui.sheet,
                title = { Text("Repair private bootstrap?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                        Text(
                            "This activates a clean bootstrap. Current packages and files are retained in " +
                                "/usr.previous; they are not installed in the new environment. HOME files are kept. " +
                                "Review the backup before another repair. All terminal sessions must be closed."
                        )
                        if (hasLiveSessions) {
                            Text("Close all running sessions before repairing.",
                                color = ui.danger, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !hasLiveSessions,
                        onClick = {
                            showRepairConfirmation = false
                            onRepair()
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                        colors = ButtonDefaults.textButtonColors(contentColor = ui.danger)
                    ) { Text("Replace private bootstrap", fontWeight = FontWeight.SemiBold) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showRepairConfirmation = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun KlyroHomeUtilityBar(
    onPlugins: () -> Unit,
    onSettings: () -> Unit
) {
    val ui = LocalKlyroColors.current
    val pluginsSource = remember { MutableInteractionSource() }
    val settingsSource = remember { MutableInteractionSource() }
    val pluginsPressed by pluginsSource.collectIsPressedAsState()
    val settingsPressed by settingsSource.collectIsPressedAsState()
    Surface(
        modifier = Modifier.fillMaxWidth()
            .klyroStaggeredEntrance(2, "home-utility-bar"),
        color = ui.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KlyroHomeUtilityAction(
                title = "Plugins",
                iconRes = R.drawable.hugeicons_puzzle,
                accented = true,
                pressed = pluginsPressed,
                modifier = Modifier.weight(1f)
                    .clickable(interactionSource = pluginsSource, indication = LocalIndication.current,
                        role = Role.Button, onClickLabel = "Open Klyro plugins") { onPlugins() }
                    .semantics { contentDescription = "Plugins" }
            )
            Box(Modifier.width(1.dp).height(28.dp).background(ui.key))
            KlyroHomeUtilityAction(
                title = "Settings",
                iconRes = R.drawable.hugeicons_settings_01,
                accented = false,
                pressed = settingsPressed,
                modifier = Modifier.weight(1f)
                    .clickable(
                        interactionSource = settingsSource,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "Open Klyro settings"
                    ) { onSettings() }
                    .semantics { contentDescription = "Settings" }
            )
        }
    }
}

@Composable
private fun KlyroHomeUtilityAction(
    title: String,
    iconRes: Int,
    accented: Boolean,
    pressed: Boolean,
    modifier: Modifier = Modifier
) {
    val ui = LocalKlyroColors.current
    Row(
        modifier = modifier
            .heightIn(min = KlyroUiMetrics.minTouch)
            .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
            .klyroPressScale(pressed)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = if (accented) ui.accent else ui.muted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            color = ui.foreground,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1
        )
    }
}
