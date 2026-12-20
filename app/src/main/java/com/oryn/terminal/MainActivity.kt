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
import java.io.FileNotFoundException
import java.io.FileInputStream
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.oryn.terminal.ui.motion.klyroPressScale
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.oryn.terminal.ui.KlyroDialog
import com.oryn.terminal.ui.KlyroModalPrimaryButton
import com.oryn.terminal.ui.KlyroModalQuietButton
import com.oryn.terminal.ui.KlyroModalDangerButton
import com.oryn.terminal.ui.KlyroModalTheme
import com.oryn.terminal.ui.KlyroSecondaryButton
import com.oryn.terminal.ui.KlyroUiMetrics
import com.oryn.terminal.ui.KlyroSettingsSheet
import com.oryn.terminal.ui.KlyroInstalledUpdateSheet
import com.oryn.terminal.ui.rememberUpdateForeground
import com.oryn.terminal.updates.KlyroVersion
import com.oryn.terminal.updates.UpdateReleaseInfo
import com.oryn.terminal.updates.UpdateReleaseJournal
import com.oryn.terminal.ui.KlyroWorkspaceSheet
import com.oryn.terminal.ui.KlyroTerminalFonts
import com.oryn.terminal.ui.KlyroHomeLayoutPolicy
import com.oryn.terminal.ui.KlyroHomeRecentSessionCard
import com.oryn.terminal.ui.KlyroTerminalTrackerWidget
import com.oryn.terminal.ui.TerminalTrackerItem
import com.oryn.terminal.ui.KlyroHomeDestinations
import com.oryn.terminal.ui.KlyroLearningPage
import com.oryn.terminal.ui.LocalKlyroColors
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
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
import com.oryn.terminal.workspace.KlyroWorkspaceStore
import com.oryn.terminal.workspace.WorkspaceSessionFocus
import com.oryn.terminal.workspace.WorkspaceStartDirectory
import com.oryn.terminal.termux.ProotRuntimeInstaller
import com.oryn.terminal.termux.TermuxBootstrapInstaller
import com.oryn.terminal.termux.KlyroStorageCommandBridge
import com.oryn.terminal.termux.KlyroSharedStorage
import android.os.Handler
import android.os.Looper
import com.oryn.terminal.ui.KlyroTerminalPalette
import com.oryn.terminal.ui.rememberTerminalPackState
import com.oryn.terminal.ui.OrynTerminalViewClient
import com.oryn.terminal.ui.TerminalPane
import com.oryn.terminal.plugins.KlyroInstallablePolicy
import com.oryn.terminal.ui.KlyroWorkProgress
import com.oryn.terminal.ui.KlyroInstallablePluginsPage
import com.oryn.terminal.ui.KlyroWorkspaceReport
import com.termux.terminal.TerminalSession
import java.io.IOException

class MainActivity : ComponentActivity() {
    private var activePalette: KlyroColors = KlyroColors.create(false, "lime")
    private var appliedTerminalPalette: KlyroColors? = null
    private var appliedTerminalPackId: String? = null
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
    private var diagnosticLaunchInProgress = false
    private var showWelcomeScreen by mutableStateOf(false)
    private var isVerifyingRuntime by mutableStateOf(false)
    private var readinessInspected by mutableStateOf(false)
    private var lastEnvironmentCheck by mutableStateOf<KlyroHealthReport.Check?>(null)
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
    private var pendingStorageRequestShared = false
    private var sharedStorageRequestActive = false
    private var sharedStorageFinishing = false
    private var storageBridgePollInFlight = false
    private var deferredStorageFolderPicker = false
    private var exportRelativePath by mutableStateOf("imports/klyro-export.txt")
    private var showExportPathDialog by mutableStateOf(false)
    private var exportPathError by mutableStateOf<String?>(null)
    private var pendingExportPath: String? = null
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
            if (pendingStorageRequestShared) requestSharedStorageAccess()
            else if (!chooseStorageFolder()) completeStorageRequest("DENIED")
        } catch (_: Exception) {
            completeStorageRequest("DENIED")
            Toast.makeText(this, "Unable to open Android folder picker",
                Toast.LENGTH_SHORT).show()
        }
    }

    private val storageBridgePoller = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed && pendingStorageRequestToken == null &&
                !storageBridgePollInFlight && !sharedStorageRequestActive && !sharedStorageFinishing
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
                        pendingStorageRequestShared = token.startsWith(KlyroStorageCommandBridge.SHARED_PREFIX)
                        pendingStorageRequestToken = token.removePrefix(KlyroStorageCommandBridge.SHARED_PREFIX)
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
        pendingStorageRequestShared = false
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

    private val manageSharedStorageLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { finishSharedStorageAccess() }

    private val legacySharedStorageLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { finishSharedStorageAccess() }

    private fun requestSharedStorageAccess() {
        if (sharedStorageRequestActive) return
        sharedStorageRequestActive = true
        try {
            when {
                KlyroSharedStorage.permissionGranted(this) -> finishSharedStorageAccess()
                android.os.Build.VERSION.SDK_INT >= 30 ->
                    manageSharedStorageLauncher.launch(KlyroSharedStorage.manageAccessIntent(this))
                android.os.Build.VERSION.SDK_INT <= 28 -> legacySharedStorageLauncher.launch(arrayOf(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ))
                else -> finishSharedStorageAccess()
            }
        } catch (_: android.content.ActivityNotFoundException) {
            finishSharedStorageAccess()
        } catch (_: SecurityException) {
            finishSharedStorageAccess()
        }
    }

    private fun finishSharedStorageAccess() {
        sharedStorageRequestActive = false
        if (sharedStorageFinishing) return
        sharedStorageFinishing = true
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val primary = KlyroSharedStorage.primaryIfGranted(applicationContext)
                if (primary == null) null else runCatching {
                    val paths = OrynPaths(filesDir, File(applicationInfo.nativeLibraryDir))
                    KlyroSharedStorage.createHomeLinks(paths.home)
                }.getOrDefault(false)
            }
            sharedStorageFinishing = false
            val status = when (result) {
                true -> "SHARED_OK"
                false -> "SHARED_LINKS_PARTIAL"
                null -> "DENIED"
            }
            if (pendingStorageRequestShared) completeStorageRequest(status)
            val message = when (result) {
                true -> R.string.shared_storage_ready
                false -> R.string.shared_storage_links_kept
                null -> R.string.shared_storage_denied
            }
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }

    private var authorizedImportInProgress = false

    private fun importFromAuthorizedFolder(): Boolean {
        if (authorizedImportInProgress) {
            Toast.makeText(this, R.string.settings_folder_copy_busy, Toast.LENGTH_SHORT).show()
            return false
        }
        val preferences = getSharedPreferences("klyro_storage", MODE_PRIVATE)
        val folders = (preferences.getStringSet("tree_uris", emptySet()).orEmpty() +
            listOfNotNull(preferences.getString("tree_uri", null))).distinct()
        if (folders.isEmpty()) {
            return chooseStorageFolder()
        }
        authorizedImportInProgress = true
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val transferContext = currentCoroutineContext()
                    runCatching {
                        val paths = OrynPaths(applicationContext.filesDir,
                            File(applicationContext.applicationInfo.nativeLibraryDir))
                        val destination = File(paths.home, "storage-imports")
                        KlyroFileSafety.verifyDestination(destination)
                        val grants = contentResolver.persistedUriPermissions
                            .filter { it.isReadPermission }.map { it.uri }.toSet()
                        var imported = 0
                        var scanned = 0
                        var downloadedBytes = 0L
                        var skippedFolders = 0
                        var readableFolders = 0
                        for (raw in folders) {
                            transferContext.ensureActive()
                            // The limit applies across ALL granted folders, not per folder.
                            if (imported >= 30 || scanned >= KlyroFileSafety.MAX_BATCH_ROWS ||
                                downloadedBytes >= KlyroFileSafety.MAX_BATCH_BYTES) break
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
                                    while (imported < 30 && scanned < KlyroFileSafety.MAX_BATCH_ROWS &&
                                        downloadedBytes < KlyroFileSafety.MAX_BATCH_BYTES && cursor.moveToNext()) {
                                        scanned++
                                        transferContext.ensureActive()
                                        val mime = cursor.getString(2) ?: continue
                                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                                        val size = if (cursor.isNull(3)) -1L else cursor.getLong(3)
                                        if (size > KlyroFileSafety.MAX_FILE_BYTES ||
                                            size > KlyroFileSafety.MAX_BATCH_BYTES - downloadedBytes) continue
                                        val name = KlyroFileSafety.safeName(cursor.getString(1), "file")
                                        val item = DocumentsContract.buildDocumentUriUsingTree(
                                            tree, cursor.getString(0))
                                        KlyroFileSafety.importFile(destination, name,
                                            openInput = { contentResolver.openInputStream(item) },
                                            maxBytes = KlyroFileSafety.MAX_BATCH_BYTES - downloadedBytes,
                                            onWritten = { downloadedBytes += it },
                                            checkCancelled = { transferContext.ensureActive() }
                                        ) ?: continue
                                        imported++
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
                        Triple(imported, skippedFolders, imported >= 30 || scanned >= KlyroFileSafety.MAX_BATCH_ROWS ||
                            downloadedBytes >= KlyroFileSafety.MAX_BATCH_BYTES)
                    }
                }
                val message = result.fold(
                    onSuccess = { (count, skipped, limited) ->
                        "Imported ${KlyroCounts.of(count, "file")} to ~/storage-imports" +
                            (if (skipped > 0) " (${KlyroCounts.of(skipped, "folder")} unavailable; reconnect and retry)" else "") +
                            if (limited) ". Batch limit reached." else ""
                    },
                    onFailure = { "Storage import failed: " + KlyroDiagnostics.storageFailure(it) }
                )
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            } finally {
                authorizedImportInProgress = false
            }
        }
        return true
    }

    private fun chooseStorageFolder(): Boolean = try {
        storageFolderLauncher.launch(null)
        true
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(this, R.string.settings_folder_picker_unavailable, Toast.LENGTH_LONG).show()
        false
    } catch (_: SecurityException) {
        Toast.makeText(this, R.string.settings_folder_picker_unavailable, Toast.LENGTH_LONG).show()
        false
    }

    private var fileImportPickerOpen = false
    private var fileImportInProgress = false
    private var fileImportError by mutableStateOf<String?>(null)

    private val importFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            fileImportPickerOpen = false
            if (uri == null) return@registerForActivityResult
            fileImportInProgress = true
            lifecycleScope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val transferContext = currentCoroutineContext()
                        runCatching {
                            val home = OrynPaths(filesDir, File(applicationInfo.nativeLibraryDir)).home
                            KlyroFileSafety.importFile(File(home, "imports"), selectedImportName(uri),
                                openInput = { contentResolver.openInputStream(uri) },
                                checkCancelled = { transferContext.ensureActive() }
                            ) ?: throw FileNotFoundException("Cannot open selected file")
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    result.onSuccess {
                        Toast.makeText(this@MainActivity,
                            getString(R.string.klyro_import_success, it.name), Toast.LENGTH_LONG).show()
                    }.onFailure {
                        fileImportError = getString(when {
                            it is SecurityException -> R.string.klyro_import_access_denied
                            it is FileNotFoundException -> R.string.klyro_import_file_unavailable
                            it.message == "File exceeds 32 MiB limit" -> R.string.klyro_import_too_large
                            it.message?.let { message -> "ENOSPC" in message || "No space left" in message } == true ->
                                R.string.klyro_import_no_space
                            else -> R.string.klyro_import_transfer_failed
                        })
                    }
                } finally {
                    fileImportInProgress = false
                }
            }
        }

    private fun selectedImportName(uri: Uri): String {
        // The display name is optional; a provider can serve the bytes without it.
        val displayName = try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                val column = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && it.moveToFirst()) it.getString(column) else null
            }
        } catch (_: RuntimeException) {
            null
        }
        return KlyroFileSafety.safeName(displayName)
    }

    private val exportFileLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri == null) {
                pendingExportPath = null
                return@registerForActivityResult
            }
            val relativePath = pendingExportPath ?: return@registerForActivityResult
            pendingExportPath = null
            lifecycleScope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    val transferContext = currentCoroutineContext()
                    runCatching {
                        val root = OrynPaths(
                            applicationContext.filesDir,
                            File(applicationContext.applicationInfo.nativeLibraryDir)
                        )
                        KlyroFileSafety.openExport(root.home, relativePath).use { input ->
                            val stream = contentResolver.openOutputStream(uri, "w")
                                ?: throw IOException("Unable to open destination")
                            stream.use { output -> KlyroFileSafety.copyLimited(input, output) { transferContext.ensureActive() } }
                        }
                    }
                }
                val message = outcome.fold(
                    onSuccess = { "Export completed" },
                    onFailure = { "Export failed: " + KlyroDiagnostics.storageFailure(it) }
                )
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            }
        }

    private fun chooseFileToExport(): Boolean {
        if (pendingExportPath != null || showExportPathDialog) {
            Toast.makeText(this, R.string.settings_file_export_busy, Toast.LENGTH_SHORT).show()
            return false
        }
        exportPathError = null
        showExportPathDialog = true
        return true
    }

    private fun chooseFileToImport(): Boolean {
        if (fileImportInProgress || fileImportPickerOpen) {
            Toast.makeText(this, R.string.settings_file_import_busy, Toast.LENGTH_SHORT).show()
            return false
        }
        fileImportPickerOpen = true
        return try {
            // The picker grants access to the chosen document only. No storage-wide permission.
            importFileLauncher.launch(arrayOf("*/*"))
            fileImportError = null
            true
        } catch (_: android.content.ActivityNotFoundException) {
            unavailableImportPicker()
        } catch (_: SecurityException) {
            unavailableImportPicker()
        }
    }

    private fun unavailableImportPicker(): Boolean {
        fileImportPickerOpen = false
        Toast.makeText(this, R.string.klyro_import_picker_unavailable, Toast.LENGTH_LONG).show()
        return false
    }

    private var installer: TermuxBootstrapInstaller? = null
    private var runtimeInstaller: ProotRuntimeInstaller? = null

    override fun attachBaseContext(newBase: android.content.Context) {
        // Pre-Android-13 manual locale; on 33+ the framework per-app locale
        // (set in applyAppLanguage) drives string resources instead.
        val tag = if (android.os.Build.VERSION.SDK_INT < 33) {
            newBase.getSharedPreferences("klyro_ui_theme", MODE_PRIVATE)
                .getString("app_language", "") ?: ""
        } else {
            ""
        }
        val wrapped = if (tag.isNotEmpty()) {
            val config = android.content.res.Configuration(newBase.resources.configuration)
            config.setLocale(java.util.Locale.forLanguageTag(tag))
            newBase.createConfigurationContext(config)
        } else {
            newBase
        }
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.oryn.terminal.ui.KlyroAccentRotationController.start(applicationContext)
        com.oryn.terminal.root.KopaRootBridge.init(applicationContext)
        pendingStorageRequestToken =
            savedInstanceState?.getString("klyro_pending_storage_request")
        deferredStorageFolderPicker = savedInstanceState
            ?.getBoolean("klyro_deferred_storage_picker", false) ?: false
        pendingStorageRequestShared = savedInstanceState?.getBoolean("klyro_pending_shared_storage") ?: false
        sharedStorageRequestActive = savedInstanceState?.getBoolean("klyro_shared_storage_active") ?: false
        if (savedInstanceState?.getBoolean("klyro_shared_storage_finishing") == true) {
            finishSharedStorageAccess()
        }
        exportRelativePath = savedInstanceState?.getString("klyro_export_path") ?: "imports/klyro-export.txt"
        showExportPathDialog = savedInstanceState?.getBoolean("klyro_export_dialog") ?: false
        exportPathError = savedInstanceState?.getString("klyro_export_error")
        pendingExportPath = savedInstanceState?.getString("klyro_pending_export_path")
        fileImportPickerOpen = savedInstanceState?.getBoolean("klyro_import_picker_open") == true
        showTechnicalDetails = savedInstanceState?.getBoolean("klyro_show_technical_details") ?: false
        if (terminalState.hasLiveSessions()) KlyroSessionService.ensureRunning(this)
        // Navigation is Activity UI state, independent of live PTY ownership.
        showWelcomeScreen = savedInstanceState?.getBoolean("klyro_show_welcome", false) ?: false
        terminalState.focusWorkspace(workspaceStore.activeId)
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
            readinessInspected = true
        } catch (error: IOException) {
            technicalErrorDetails = KlyroDiagnostics.summarize(error)
            readinessInspected = false
            statusMessage = "Klyro couldn't verify its private environment."
        }

        // An Android process restart cannot preserve a PTY. Never pretend the
        // previous process's sessions survived when the ViewModel is empty.
        if (KlyroSessionRecovery.shouldNotify(
                savedInstanceState?.getBoolean("klyro_had_sessions", false) == true,
                terminalState.sessions.size
            )) {
            showWelcomeScreen = true
            statusMessage = KlyroSessionRecovery.PROCESS_DEATH_MESSAGE
        }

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
            androidx.compose.runtime.DisposableEffect(themePreferences) {
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
                    when (key) {
                        "accent_id" -> accentId = KlyroColors.normalizedAccent(preferences?.getString("accent_id", null))
                        "theme_mode" -> themeMode = KlyroColors.normalizedThemeMode(preferences?.getString("theme_mode", null))
                    }
                }
                themePreferences.registerOnSharedPreferenceChangeListener(listener)
                onDispose { themePreferences.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            // One-time migration: legacy mono app themes become an app
            // light/dark mode plus the equivalent terminal pack extension.
            LaunchedEffect(Unit) {
                val update = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val channel = com.oryn.terminal.updates.UpdateChannelPreferences(applicationContext).channel
                        val installed = com.oryn.terminal.updates.KlyroVersion(
                            com.oryn.terminal.BuildConfig.VERSION_CODE.toLong(),
                            com.oryn.terminal.BuildConfig.VERSION_NAME
                        )
                        com.oryn.terminal.updates.KlyroUpdateRepository(applicationContext)
                            .check(channel, installed)
                    }.getOrNull()
                }
                if (update is com.oryn.terminal.updates.UpdateLookup.Available) {
                    statusMessage = "Update available: ${update.candidate.version.name} — open Settings > Updates"
                }
            }
            LaunchedEffect(Unit) {
                val storedMode = themePreferences.getString("theme_mode", null)
                if (storedMode?.startsWith("mono-") == true) {
                    val packId = if (storedMode == "mono-paper") "mono-paper" else "mono-black"
                    val appMode = if (storedMode == "mono-paper") "light" else "dark"
                    themePreferences.edit().putString("theme_mode", appMode).commit()
                    runCatching {
                        com.oryn.terminal.ui.KlyroTerminalPackPreferences(applicationContext)
                            .update { it.install(packId).apply(packId) }
                    }
                    themeMode = appMode
                }
            }
            val darkTheme = themeMode == "dark" || themeMode == "mono-black" ||
                themeMode == "mono-contrast" ||
                (themeMode == "system" && isSystemInDarkTheme())
            val systemDark = isSystemInDarkTheme()
            val palette = remember(darkTheme, accentId, themeMode) {
                KlyroColors.resolve(themeMode, accentId, systemDark)
            }
            // SideEffect runs after EVERY recomposition, including every
            // output-revision tick emitted by pkg/apt. Binder/window insets
            // calls are only necessary when chrome or the theme changes.
            val terminalPackId = rememberTerminalPackState().theme
            SideEffect {
                if (appliedTerminalPalette != palette || appliedTerminalPackId != terminalPackId) {
                    KlyroTerminalPalette.apply(palette, terminalState.sessions.map { it.session }, terminalPackId)
                    terminalState.viewClient?.invalidateTerminal()
                    appliedTerminalPackId = terminalPackId
                }
                if (appliedTerminalPalette != palette) {
                    activePalette = palette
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
                    installing = isInstalling,
                    launchingBash = bashLaunchInProgress,
                    status = statusMessage,
                    runtimeVerified = runtimeVerified,
                    runtimeHasWarnings = runtimeHasWarnings,
                    bashStarted = bashStarted,
                    verifyingRuntime = isVerifyingRuntime,
                    healthPhase = environmentCheckPhase(),
                    lastEnvironmentCheck = lastEnvironmentCheck,
                    runningPtyCount = terminalState.liveSessionCount,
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
                                clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.diagnostic_clipboard_label), details))
                                true
                            }.getOrDefault(false)
                            Toast.makeText(
                                this,
                                if (copied) getString(R.string.toast_technical_details_copied) else getString(R.string.toast_clipboard_unavailable),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    bootstrapInstalled = bootstrapInstalled,
                    runtimeInstalled = runtimeInstalled,
                    session = if (showWelcomeScreen) null else terminalState.activeSession,
                    hasRunningSessions = terminalState.activeTabId != null,
                    hasLiveSessions = terminalState.hasLiveSessions(),
                    tabs = terminalState.displayTabs,
                    activeTabId = terminalState.activeTabId,
                    outputRevision = { terminalState.outputRevision(terminalState.activeTabId) },
                    workspaces = workspaceStore.entries,
                    selectedWorkspaceId = workspaceStore.activeId,
                    tabWorkspaces = terminalState.tabWorkspaceIds,
                    tabsWithUnreadOutput = terminalState.tabsWithUnreadOutput,
                    finishedTabIds = terminalState.finishedTabIds,
                    jobSessions = terminalState.sessions.associate { it.id to it.session },
                    lastOutputElapsedMs = { terminalState.lastOutputElapsedMs },
                    onSelectWorkspace = { id ->
                        if (id != workspaceStore.activeId && selectWorkspace(id)) terminalState.focusWorkspace(id)
                    },
                    onCreateWorkspace = { name ->
                        workspaceStore.create(name)?.let { id ->
                            terminalState.focusWorkspace(id)
                            true
                        } ?: false
                    },
                    onRenameWorkspace = { id, name -> workspaceStore.rename(id, name) },
                    onDeleteWorkspace = { id ->
                        if (!workspaceStore.delete(id)) false
                        else {
                            terminalState.resetWorkspace(id)
                            terminalState.focusWorkspace(workspaceStore.activeId)
                            true
                        }
                    },
                    onAssignWorkspace = { tabId, workspaceId ->
                        val moved = workspaceStore.contains(workspaceId) &&
                            terminalState.assignWorkspace(tabId, workspaceId)
                        if (moved) terminalState.focusWorkspace(workspaceStore.activeId)
                        moved
                    },
                    currentSessionId = { terminalState.activeTabId },
                    onReorderWorkspaceSessions = { workspaceId, ids ->
                        workspaceStore.contains(workspaceId) && terminalState.reorderWorkspaceSessions(workspaceId, ids)
                    },
                    onCloseWorkspaceSessions = { workspaceId, ids ->
                        val closed = workspaceStore.contains(workspaceId) &&
                            terminalState.closeWorkspaceSessions(workspaceId, ids)
                        if (closed && !terminalState.hasRunningPtys()) KlyroSessionService.stopIfEmpty(this)
                        closed
                    },
                    onSelectTab = ::openWorkspaceTab,
                    onRenameTab = terminalState::renameTab,
                    onCloseTab = { id ->
                        terminalState.closeTab(id)
                        if (!terminalState.hasRunningPtys()) KlyroSessionService.stopIfEmpty(this)
                    },
                    onNewTab = ::launchBash,
                    onLaunchSsh = { launchSession(it) },
                    onReturnHome = { showWelcomeScreen = true },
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
                        terminalState.focusWorkspace(workspaceStore.activeId)
                        if (terminalState.activeTabId != null) showWelcomeScreen = false else launchBash()
                    },
                    onClose = ::closeBash,
                    onRecheck = ::requestEnvironmentRecheck
                )
                fileImportError?.let { message ->
                    KlyroModalTheme {
                        KlyroDialog(
                            onDismissRequest = { fileImportError = null },
                            containerColor = visualPalette.sheet,
                            title = { Text(stringResource(R.string.klyro_import_failure_title)) },
                            text = { Text(message) },
                            confirmButton = {
                                KlyroModalPrimaryButton(onClick = { chooseFileToImport() },
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(stringResource(R.string.klyro_import_retry))
                                }
                            },
                            dismissButton = {
                                KlyroModalQuietButton(onClick = { fileImportError = null },
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(stringResource(android.R.string.cancel))
                                }
                            }
                        )
                    }
                }
                if (showExportPathDialog) {
                    KlyroModalTheme {
                        KlyroDialog(
                            onDismissRequest = {
                                showExportPathDialog = false
                                exportPathError = null
                            },
                            containerColor = visualPalette.sheet,
                            title = { Text(stringResource(R.string.export_private_file_title)) },
                            text = {
                                OutlinedTextField(
                                    shape = KlyroUiMetrics.inputFieldShape,
                                    value = exportRelativePath,
                                    onValueChange = {
                                        exportRelativePath = KlyroTextLimit.takeCodePoints(it, 512)
                                        exportPathError = null
                                    },
                                    label = { Text(stringResource(R.string.export_private_file_path_label)) },
                                    singleLine = true,
                                    isError = exportPathError != null,
                                    supportingText = {
                                        Text(
                                            exportPathError
                                                ?: "Choose an existing file inside HOME, for example imports/notes.txt.",
                                            modifier = if (exportPathError != null)
                                                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                            else Modifier
                                        )
                                    },
                                )
                            },
                            confirmButton = {
                                KlyroModalPrimaryButton(onClick = {
                                    try {
                                        val home = OrynPaths(filesDir, File(applicationInfo.nativeLibraryDir)).home
                                        val source = KlyroFileSafety.exportFile(home, exportRelativePath)
                                        exportPathError = null
                                        showExportPathDialog = false
                                        pendingExportPath = exportRelativePath
                                        exportFileLauncher.launch(source.name)
                                    } catch (error: Exception) {
                                        pendingExportPath = null
                                        exportPathError = error.message ?: "Cannot export this file"
                                    }
                                }, enabled = exportRelativePath.isNotBlank(),
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(stringResource(R.string.export_private_file_choose))
                                }
                            },
                            dismissButton = {
                                KlyroModalQuietButton(onClick = {
                                    showExportPathDialog = false
                                    exportPathError = null
                                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text(stringResource(R.string.action_cancel))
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
        outState.putBoolean("klyro_had_sessions", terminalState.hasOpenSessions())
        outState.putString("klyro_pending_storage_request", pendingStorageRequestToken)
        outState.putBoolean("klyro_deferred_storage_picker", deferredStorageFolderPicker)
        outState.putBoolean("klyro_pending_shared_storage", pendingStorageRequestShared)
        outState.putBoolean("klyro_shared_storage_active", sharedStorageRequestActive)
        outState.putBoolean("klyro_shared_storage_finishing", sharedStorageFinishing)
        outState.putString("klyro_export_path", exportRelativePath)
        outState.putBoolean("klyro_export_dialog", showExportPathDialog)
        outState.putString("klyro_export_error", exportPathError)
        outState.putString("klyro_pending_export_path", pendingExportPath)
        outState.putBoolean("klyro_import_picker_open", fileImportPickerOpen)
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
                        runtimeInstalled -> verifyRuntime(prepareProfile = true)
                        else -> statusMessage = "Setup stopped before completion. Retry installation."
                    }
                }
            }
        }
    }

    private fun handlePrimaryAction() {
        if (isInstalling || isVerifyingRuntime) return
        if (runtimeInstalled) {
            verifyRuntime(prepareProfile = true)
        } else if (terminalState.hasLiveSessions()) {
            Toast.makeText(this, "Close running sessions before installing the runtime",
                Toast.LENGTH_LONG).show()
        } else {
            installEnvironment()
        }
    }

    private fun environmentCheckPhase(): KlyroHealthReport.Phase =
        KlyroHealthReport.phase(readinessInspected, runtimeInstalled, runtimeMutationInProgress(),
            isVerifyingRuntime, lastEnvironmentCheck)

    private fun requestEnvironmentRecheck() {
        if (!environmentCheckPhase().canRecheck()) {
            Toast.makeText(this, R.string.health_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        verifyRuntime(prepareProfile = false)
    }

    private fun verifyRuntime(prepareProfile: Boolean) {
        if (isVerifyingRuntime || isInstalling || !runtimeInstalled) return
        // Installer completion callbacks may arrive immediately before their worker
        // clears its global busy flag. Only the explicit, independent probe needs
        // that additional guard; setup retains its existing callback ordering.
        if (!prepareProfile && !environmentCheckPhase().canRecheck()) return
        // Runtime verification must not dismiss an unrelated PTY failure.
        isVerifyingRuntime = true
        runtimeVerified = false
        runtimeHasWarnings = false
        bashStarted = false
        statusMessage = "Checking Bash, UID and package manager…"
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    // A diagnostics action measures the current environment; only setup
                    // or its explicit Home action may prepare the generated profile.
                    if (prepareProfile) TermuxBootstrapInstaller(applicationContext).migrateShellProfile()
                    TerminalSessionManager(applicationContext).verifyBash(prepareProfile)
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
                lastEnvironmentCheck = KlyroHealthReport.Check.completed(System.currentTimeMillis(),
                    runtimeVerified, verification.bashStarted, verification.uidValid,
                    verification.aptResponds, verification.pkgResponds, runtimeHasWarnings)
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
                if (error is kotlinx.coroutines.CancellationException) throw error
                lastEnvironmentCheck = KlyroHealthReport.Check.failed(System.currentTimeMillis())
                runtimeVerified = false
                runtimeHasWarnings = false
                bashStarted = false
                technicalErrorDetails = KlyroDiagnostics.summarize(error)
                showTechnicalDetails = false
                statusMessage = "Klyro couldn't complete the environment check. Review diagnostics."
            }
        }
    }

    private fun runtimeMutationInProgress(): Boolean =
        isInstalling || TermuxBootstrapInstaller.isBusy() || ProotRuntimeInstaller.isBusy()

    private fun blockRuntimeReplacementDuringPackageInstall(): Boolean {
        if (!KlyroInstallablePolicy.packageWriteInProgress()) return false
        Toast.makeText(this, "Wait for the package installation to finish before changing the runtime.",
            Toast.LENGTH_LONG).show()
        return true
    }

    private fun installEnvironment(forceBootstrapRepair: Boolean = false) {
        if (isInstalling || isVerifyingRuntime || blockRuntimeReplacementDuringPackageInstall()) return
        if (bashLaunchInProgress || diagnosticLaunchInProgress || terminalState.hasLiveSessions()) {
            Toast.makeText(this, "Close running sessions and finish starting terminals before changing the runtime",
                Toast.LENGTH_LONG).show()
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
        statusMessage = "Preparing Klyro's private environment…"
        lastEnvironmentCheck = null
        KlyroSetupLedger.begin("bootstrap", statusMessage)

        activeInstaller.install(object : TermuxBootstrapInstaller.Listener {
            override fun onProgress(stage: String, percent: Int) {
                KlyroSetupLedger.progress("bootstrap", stage, percent)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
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
        if (blockRuntimeReplacementDuringPackageInstall()) {
            isInstalling = false
            return
        }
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
        lastEnvironmentCheck = null
        statusMessage = "Installing Klyro's verified ARM64 PRoot runtime…"
        KlyroSetupLedger.begin("proot", statusMessage)

        activeInstaller.install(object : ProotRuntimeInstaller.Listener {
            override fun onProgress(stage: String, percent: Int) {
                KlyroSetupLedger.progress("proot", stage, percent)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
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
                        verifyRuntime(prepareProfile = true)
                    }
                }
            }
        })
    }

    data class DiagnosticStressResult(val started: Boolean, val message: String)

    /** Prepares a disposable diagnostic on IO; PTY initialization stays on the main thread. */
    suspend fun startDiagnosticStress(): DiagnosticStressResult {
        if (!BuildConfig.DEBUG) return DiagnosticStressResult(false, "Diagnostic build required.")
        if (diagnosticLaunchInProgress) return DiagnosticStressResult(false, "A test is already starting.")
        if (runtimeMutationInProgress()) return DiagnosticStressResult(false, "Wait for runtime setup to finish.")
        if (terminalState.sessions.size >= 8)
            return DiagnosticStressResult(false, "Maximum 8 sessions; test not started.")

        val id = terminalState.reserveTabId()
        var attached = false
        val client = OrynTerminalSessionClient(applicationContext, terminalState.listenerFor(id))
        diagnosticLaunchInProgress = true
        return try {
            // TerminalSessionManager creates private directory layout and resolves
            // PRoot/command paths. Never do this work inside a UI button callback.
            val session = withContext(Dispatchers.IO) {
                val manager = TerminalSessionManager(applicationContext)
                manager.startBash("Stability test", client)
            }
            // State can change while preparation is on IO.
            if (runtimeMutationInProgress()) {
                DiagnosticStressResult(false, "Runtime setup started; test not started.")
            } else if (terminalState.sessions.size >= 8) {
                DiagnosticStressResult(false, "Maximum 8 sessions; test not started.")
            } else {
                terminalState.attachSession(session, client, OrynTerminalViewClient(applicationContext), id,
                    workspaceId = workspaceStore.activeId)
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
        } finally {
            if (!attached) client.dispose()
            diagnosticLaunchInProgress = false
        }
    }

    private fun selectWorkspace(id: String): Boolean {
        if (workspaceStore.select(id)) return true
        Toast.makeText(this, R.string.workspace_selection_failed, Toast.LENGTH_SHORT).show()
        return false
    }

    private fun openWorkspaceTab(id: Long) {
        val owner = terminalState.tabWorkspaceIds[id] ?: return
        if (owner != workspaceStore.activeId && !selectWorkspace(owner)) return
        terminalState.selectTab(id)
    }

    private fun launchBash() = launchSession(null)

    private fun launchSession(profile: com.oryn.terminal.ssh.KopaSshProfile?) {
        if (bashLaunchInProgress) return
        if (runtimeMutationInProgress()) {
            Toast.makeText(this, "Wait for runtime setup to finish", Toast.LENGTH_SHORT).show()
            return
        }
        if (terminalState.sessions.size >= 8) {
            Toast.makeText(this, "Maximum of 8 sessions. Close one to continue.",
                Toast.LENGTH_SHORT).show()
            return
        }
        val targetWorkspaceId = workspaceStore.activeId
        val workspaceName = workspaceStore.entries.firstOrNull { it.id == targetWorkspaceId }?.name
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
                    if (profile == null)
                        manager.startBash("Bash", newSessionClient, workspaceName, targetWorkspaceId.toString())
                    else manager.startSsh(profile, newSessionClient)
                }
                // Recheck because setup or another entry point can run while IO prepares Bash.
                if (runtimeMutationInProgress()) {
                    Toast.makeText(this@MainActivity, "Runtime setup started; session not opened",
                        Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if (terminalState.sessions.size >= 8) {
                    Toast.makeText(this@MainActivity,
                        "Maximum of 8 sessions. Close one to continue.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if ((profile != null && targetWorkspaceId != workspaceStore.activeId) ||
                    (targetWorkspaceId != KlyroWorkspaceCatalog.GENERAL && !workspaceStore.contains(targetWorkspaceId)) ||
                    workspaceStore.entries.firstOrNull { it.id == targetWorkspaceId }?.name != workspaceName) {
                    Toast.makeText(this@MainActivity, R.string.workspace_changed_during_launch, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                KlyroTerminalPalette.apply(activePalette, terminalState.sessions.map { it.session }, appliedTerminalPackId)
                val newViewClient = OrynTerminalViewClient(applicationContext)
                val foreground = workspaceStore.activeId == targetWorkspaceId
                terminalState.attachSession(newSession, newSessionClient, newViewClient,
                    tabId, workspaceId = workspaceStore.existingOrGeneral(targetWorkspaceId), foreground = foreground)
                attached = true
                KlyroSessionService.ensureRunning(this@MainActivity)
                if (foreground) showWelcomeScreen = false
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                if (attached) {
                    terminalState.closeTab(tabId)
                    KlyroSessionService.stopIfEmpty(this@MainActivity)
                }
                throw cancelled
            } catch (unavailable: TermuxBootstrapInstaller.SshLaunchUnavailable) {
                val message = when (unavailable.reason) {
                    TermuxBootstrapInstaller.SshLaunchUnavailable.Reason.CLIENT -> R.string.ssh_client_missing
                    TermuxBootstrapInstaller.SshLaunchUnavailable.Reason.KEY -> R.string.ssh_key_unavailable
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            } catch (missing: WorkspaceStartDirectory.Unavailable) {
                Toast.makeText(this@MainActivity,
                    getString(R.string.workspace_folder_unavailable, missing.projectPath),
                    Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                if (attached) {
                    terminalState.closeTab(tabId)
                    KlyroSessionService.stopIfEmpty(this@MainActivity)
                }
                if (profile != null) {
                    Toast.makeText(this@MainActivity, R.string.ssh_launch_failed, Toast.LENGTH_LONG).show()
                    return@launch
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
        lastEnvironmentCheck = null
        try {
            val manager = TerminalSessionManager(this)
            bootstrapInstalled = manager.getPaths().isBootstrapInstalled()
            runtimeInstalled = manager.isRuntimeInstalled()
            readinessInspected = true
            runtimeVerified = false
            runtimeHasWarnings = false
            bashStarted = false
            if (runtimeInstalled) {
                statusMessage = "Runtime installed · Bash startup has not been verified on this device."
            } else {
                statusMessage = manager.getReadinessMessage()
            }
        } catch (error: IOException) {
            readinessInspected = false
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
    installing: Boolean,
    launchingBash: Boolean,
    status: String,
    runtimeVerified: Boolean,
    runtimeHasWarnings: Boolean,
    bashStarted: Boolean,
    verifyingRuntime: Boolean,
    healthPhase: KlyroHealthReport.Phase,
    lastEnvironmentCheck: KlyroHealthReport.Check?,
    runningPtyCount: Int,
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
    outputRevision: () -> Long,
    workspaces: List<KlyroWorkspaceCatalog.Entry>,
    selectedWorkspaceId: String,
    tabWorkspaces: Map<Long, String>,
    tabsWithUnreadOutput: Set<Long>,
    finishedTabIds: Set<Long>,
    jobSessions: Map<Long, TerminalSession>,
    lastOutputElapsedMs: () -> Map<Long, Long>,
    onSelectWorkspace: (String) -> Unit,
    onCreateWorkspace: (String) -> Boolean,
    onRenameWorkspace: (String, String) -> Boolean,
    onDeleteWorkspace: (String) -> Boolean,
    onAssignWorkspace: (Long, String) -> Boolean,
    currentSessionId: () -> Long?,
    onReorderWorkspaceSessions: (String, List<Long>) -> Boolean,
    onCloseWorkspaceSessions: (String, List<Long>) -> Boolean,
    onSelectTab: (Long) -> Unit,
    onRenameTab: (Long, String) -> Unit,
    onCloseTab: (Long) -> Unit,
    onNewTab: () -> Unit,
    onLaunchSsh: ((com.oryn.terminal.ssh.KopaSshProfile) -> Unit)? = null,
    onReturnHome: () -> Unit,
    onSetupStorage: () -> Boolean,
    onImportStorageFolder: () -> Boolean,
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
    val languageContext = androidx.compose.ui.platform.LocalContext.current
    var showLearning by rememberSaveable { mutableStateOf(false) }
    var showHomeSettings by rememberSaveable { mutableStateOf(false) }
    var showHistoryFromHome by rememberSaveable { mutableStateOf(false) }
    var installedReleaseNotes by remember { mutableStateOf<UpdateReleaseInfo?>(null) }
    val releaseJournal = remember(context) { UpdateReleaseJournal(context) }
    var showHomeWorkspaces by rememberSaveable { mutableStateOf(false) }
    // Keep the saveable position alive when Plugins or Terminal replaces Home.
    val homeScrollState = rememberScrollState()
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
    LaunchedEffect(showHomeSettings) {
        if (showHomeSettings) {
            homeFontSize = KlyroTerminalFonts.normalizeSize(homeFontPrefs.getFloat("font_size_sp", KlyroTerminalFonts.DEFAULT_SIZE))
            homeFontFamily = KlyroTerminalFonts.normalize(
                homeFontPrefs.getString("font_family", "system"))
        } else {
            showHistoryFromHome = false
        }
    }
    val homeModifiers = buildSet {
        if (viewClient?.isControlDown() == true) add("Ctrl")
        if (viewClient?.isAltDown() == true) add("Alt")
        if (viewClient?.isShiftDown() == true) add("Shift")
        if (viewClient?.isFnDown() == true) add("Fn")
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
    val homeWorkspaceName = workspaces.firstOrNull { it.id == selectedWorkspaceId }?.displayName ?: "General"
    val workspaceSessions = remember(selectedWorkspaceId, tabs, tabWorkspaces, finishedTabIds) {
        homeWorkspaceSessionCounts(selectedWorkspaceId, tabs, tabWorkspaces, finishedTabIds)
    }
    val recentSession = homeRecentSession(activeTabId, tabs, tabWorkspaces,
        workspaces.associate { it.id to it.displayName }, finishedTabIds)
    val recentPty = recentSession?.let { jobSessions[it.id] }
    var recentDirectory by remember(recentSession?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(session, showPlugins, showLearning, recentSession?.id, recentPty) {
        if (session == null && !showPlugins && !showLearning && recentPty != null) {
            recentDirectory = withContext(Dispatchers.IO) {
                runCatching {
                    val paths = OrynPaths(context.filesDir,
                        File(context.applicationInfo.nativeLibraryDir))
                    homeDisplayDirectory(recentPty.cwd, paths.home.absolutePath, paths.root.absolutePath)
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
    var lastMeasuredFreeBytes by remember(context) { mutableStateOf(-1L) }
    LaunchedEffect(context, lastEnvironmentCheck?.completedAtMillis) {
        // Initial diagnostics are intentionally asynchronous. Both filesystem
        // statfs and PackageManager may stall behind dpkg/other binder work.
        val snapshot = withContext(Dispatchers.IO) {
            Pair(
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0)
                        .versionName ?: "unknown"
                }.getOrDefault("unknown"),
                runCatching {
                    android.os.StatFs(context.filesDir.absolutePath).availableBytes
                }.getOrDefault(-1L)
            )
        }
        appVersion = snapshot.first
        lastMeasuredFreeBytes = snapshot.second
    }
    val diagnosticReport = remember(
        appVersion, bootstrapInstalled, runtimeInstalled, healthPhase, lastEnvironmentCheck,
        runningPtyCount, workspaces.size, lastMeasuredFreeBytes, technicalErrorDetails != null
    ) {
        KlyroHealthReport.format(
            appVersion, android.os.Build.VERSION.SDK_INT,
            bootstrapInstalled, runtimeInstalled, healthPhase, lastEnvironmentCheck,
            runningPtyCount, workspaces.size, lastMeasuredFreeBytes, !technicalErrorDetails.isNullOrBlank()
        )
    }
    val screenChrome = ui.chrome
    val homePatternVisibility = remember { HomePatternVisibility() }
    val homeMaze = rememberHomeTiltMaze()
    val homeVisible = !showPlugins && !showLearning &&
        !(session != null && sessionClient != null && viewClient != null)
    val idleHome = homeVisible && !showHomeSettings && !showHomeWorkspaces &&
        !showRepairConfirmation && !installing && !verifyingRuntime && !launchingBash
    val updateForeground = rememberUpdateForeground()
    LaunchedEffect(idleHome, updateForeground) {
        if (idleHome && updateForeground && installedReleaseNotes == null) {
            installedReleaseNotes = releaseJournal.takeInstalledNotes(
                KlyroVersion(BuildConfig.VERSION_CODE.toLong(), BuildConfig.VERSION_NAME))
        }
    }
    val mascotEnabled = rememberHomeMascotEnabled()
    // Only confirmed failures on Home change the portrait; warnings and active retries do not.
    val homeMascotError = !installing && !verifyingRuntime && !launchingBash &&
        (badge.severity == KlyroRuntimeBadgeSeverity.ERROR || homeStatus.terminalFailure != null)
    val greeting = rememberHomeGreeting(idleHome && installedReleaseNotes == null && !homeMascotError, mascotEnabled)
    val bannerHeight = KlyroHomeLayoutPolicy.coverHeightDp(
        LocalConfiguration.current.screenHeightDp
    ).dp
    val bannerSpace = (bannerHeight - WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding() -
        KlyroUiMetrics.minTouch - KlyroUiMetrics.spaceSm).coerceAtLeast(0.dp)

    Box(Modifier.fillMaxSize().background(screenChrome)) {
        if (homeVisible) {
            KlyroHomePixelCover(bannerHeight, screenChrome,
                animate = (!showHomeSettings && !showHomeWorkspaces) || homePatternVisibility.shouldAnimate,
                onBoundsChanged = { homePatternVisibility.coverBounds = it },
                mazeVisible = !showHomeSettings && !showHomeWorkspaces && !showRepairConfirmation,
                maze = homeMaze)
        }
        Surface(
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            color = if (homeVisible) Color.Transparent else screenChrome
        ) {
        if (showPlugins) {
            val workspaceSessions = tabs.filter { (id, _) ->
                WorkspaceSessionFocus.owns(tabWorkspaces, selectedWorkspaceId, id)
            }
            KlyroInstallablePluginsPage(
                report = KlyroWorkspaceReport(homeWorkspaceName, workspaceSessions.size,
                    workspaceSessions.count { (id, _) -> id in finishedTabIds }),
                runtimeChanging = installing || verifyingRuntime,
                onBack = { showPlugins = false }
            )
        } else if (showLearning) {
            KlyroLearningPage(onBack = { showLearning = false })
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
                outputRevision = outputRevision(),
                launchingBash = launchingBash,
                workspaces = workspaces,
                selectedWorkspaceId = selectedWorkspaceId,
                tabWorkspaces = tabWorkspaces,
                tabsWithUnreadOutput = tabsWithUnreadOutput,
                finishedTabIds = finishedTabIds,
                jobSessions = jobSessions,
                lastOutputElapsedMs = lastOutputElapsedMs(),
                onSelectWorkspace = onSelectWorkspace,
                onCreateWorkspace = onCreateWorkspace,
                onRenameWorkspace = onRenameWorkspace,
                onDeleteWorkspace = onDeleteWorkspace,
                onAssignWorkspace = onAssignWorkspace,
                diagnosticReport = diagnosticReport,
                healthPhase = healthPhase,
                lastEnvironmentCheck = lastEnvironmentCheck,
                onRecheck = onRecheck,
                currentSessionId = currentSessionId,
                onReorderWorkspaceSessions = onReorderWorkspaceSessions,
                onCloseWorkspaceSessions = onCloseWorkspaceSessions,
                onSelectTab = onSelectTab,
                onRenameTab = onRenameTab,
                onCloseTab = onCloseTab,
                onNewTab = onNewTab,
                onLaunchSsh = onLaunchSsh,
                onReturnHome = onReturnHome,
                onOpenPlugins = { showPlugins = true },
                onLanguageChange = { applyAppLanguage(languageContext, it) },
                onSetupStorage = onSetupStorage,
                onImportStorageFolder = onImportStorageFolder,
                sessionClient = sessionClient,
                viewClient = viewClient,
                sessionFailureMessage = sessionFailureMessage,
                nativePasteRequest = nativePasteRequest,
                onNativePasteConsumed = onNativePasteConsumed,
                runtimeHasWarnings = runtimeHasWarnings,
                onClose = onClose
            )
        } else {
            // One scrollable dashboard: keep the tools with the terminal,
            // not pinned below a spacer that consumes the remaining viewport.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth)
                        .fillMaxWidth()
                        .verticalScroll(homeScrollState)
                        .padding(horizontal = KlyroUiMetrics.sheetGutter)
                        .padding(bottom = KlyroUiMetrics.spaceLg),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    HomeSessionSurface(
                        bannerSpace, mascotEnabled, greeting, hasError = homeMascotError,
                        canGreet = idleHome && updateForeground && installedReleaseNotes == null
                    ) {
                        // A live (or retained) PTY stays reachable even when new shells
                        // cannot start. Environment setup is a separate recovery path.
                        if (homeAction == KlyroHomeAction.RESUME_SESSION && recentSession != null) {
                            KlyroHomeRecentSessionCard(recentSession, recentDirectory, homeWorkspaceName) {
                                resumeHomeTab(recentSession.id)
                            }
                        } else if (homeAction != KlyroHomeAction.NONE) {
                            val launchSource = remember { MutableInteractionSource() }
                            val launchPressed by launchSource.collectIsPressedAsState()
                            Button(
                                interactionSource = launchSource,
                                onClick = onLaunch,
                                enabled = homeAction != KlyroHomeAction.START_BASH || !launchingBash,
                                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.workspaceRow),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ui.accent,
                                    contentColor = ui.onAccent,
                                    disabledContainerColor = ui.tile,
                                    disabledContentColor = ui.muted
                                ),
                                shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
                            ) {
                                if (launchingBash && homeAction == KlyroHomeAction.START_BASH) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                                        color = ui.muted
                                    )
                                } else {
                                    Icon(
                                        painterResource(R.drawable.hugeicons_terminal), null,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphMedium)
                                    )
                                }
                                Spacer(Modifier.width(KlyroUiMetrics.spaceMd))
                                Text(
                                    if (homeAction == KlyroHomeAction.RESUME_SESSION)
                                        stringResource(R.string.home_resume_session)
                                    else if (launchingBash) stringResource(R.string.home_opening_terminal)
                                    else stringResource(R.string.home_open_terminal),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f).klyroPressScale(launchPressed)
                                )
                                if (!launchingBash) Icon(
                                    painterResource(R.drawable.hugeicons_chevron_right), null,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                )
                            }
                        }
                        if (!runtimeVerified) {
                            Button(
                                onClick = onInstall,
                                enabled = !installing && !verifyingRuntime &&
                                    (!hasLiveSessions || runtimeInstalled),
                                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.compactRow),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasRunningSessions) ui.tile else ui.accent,
                                    contentColor = if (hasRunningSessions) ui.foreground else ui.onAccent,
                                    disabledContainerColor = ui.tile,
                                    disabledContentColor = ui.muted
                                ),
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                            ) {
                                Text(
                                    stringResource(when (KlyroHomeSetupLabelPolicy.label(
                                        installing, verifyingRuntime, runtimeInstalled,
                                        bootstrapInstalled, technicalErrorDetails != null,
                                        hasLiveSessions
                                    )) {
                                        KlyroHomeSetupLabel.INSTALLING -> R.string.home_setup_installing
                                        KlyroHomeSetupLabel.VERIFYING -> R.string.home_setup_verifying
                                        KlyroHomeSetupLabel.BLOCKED_BY_SESSION -> R.string.home_setup_blocked
                                        KlyroHomeSetupLabel.RECHECK -> R.string.home_setup_recheck
                                        KlyroHomeSetupLabel.VERIFY -> R.string.home_setup_verify
                                        KlyroHomeSetupLabel.RETRY_PROOT -> R.string.home_setup_retry_proot
                                        KlyroHomeSetupLabel.INSTALL_PROOT -> R.string.home_setup_install_proot
                                        KlyroHomeSetupLabel.RETRY_SETUP -> R.string.home_setup_retry
                                        KlyroHomeSetupLabel.SETUP -> R.string.home_setup
                                    }),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (installing || verifyingRuntime) {
                            val stage = when {
                                verifyingRuntime -> R.string.work_setup_verify
                                status.startsWith("Downloading") -> R.string.work_setup_download
                                status.startsWith("Extracting") -> R.string.work_setup_extract
                                status.startsWith("Creating") -> R.string.work_setup_links
                                status.startsWith("Verifying") || status.contains("checksum verified") ||
                                    status.startsWith("Verified cached") -> R.string.work_setup_verify
                                else -> R.string.work_setup_prepare
                            }
                            KlyroWorkProgress(stringResource(stage))
                        }
                    }

                    KlyroTerminalTrackerWidget(
                        items = tabs.map { (id, title) ->
                            val wsId = tabWorkspaces[id] ?: KlyroWorkspaceCatalog.GENERAL
                            TerminalTrackerItem(
                                id = id,
                                title = title,
                                workspace = workspaces.firstOrNull { it.id == wsId }?.displayName ?: "General",
                                running = id !in finishedTabIds,
                                active = id == activeTabId
                            )
                        },
                        runningCount = tabs.count { (id, _) -> id !in finishedTabIds },
                        endedCount = tabs.count { (id, _) -> id in finishedTabIds },
                        workspaceName = homeWorkspaceName,
                        onOpenSession = { resumeHomeTab(it) }
                    )

                    KlyroHomeDestinations(
                        workspaceName = homeWorkspaceName,
                        onWorkspaces = { showHomeWorkspaces = true },
                        onPlugins = { showPlugins = true },
                        onSettings = { showHomeSettings = true },
                        workspaceSessions = workspaceSessions,
                        onLearn = { showLearning = true }
                    )

                    if (calmHomeReady) {
                        Text(
                            stringResource(R.string.home_environment_ready),
                            modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceXs, horizontal = KlyroUiMetrics.spaceMd),
                            color = ui.muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else Surface(
                        modifier = Modifier.fillMaxWidth().animateContentSize(),
                        color = ui.sheet,
                        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
                        border = null
                    ) {
                        Column(
                            modifier = Modifier.padding(KlyroUiMetrics.spaceLg),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val stackRuntimeAction = LocalDensity.current.fontScale >= 1.3f ||
                                LocalConfiguration.current.screenWidthDp < 360
                            val recheckAction: @Composable () -> Unit = {
                                KlyroSecondaryButton(
                                    onClick = onRecheck,
                                    enabled = healthPhase.canRecheck(),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                        .semantics {
                                            contentDescription = "Recheck environment"
                                            if (verifyingRuntime) stateDescription = "Checking environment"
                                            else if (installing) stateDescription = "Unavailable during installation"
                                            else if (!healthPhase.canRecheck()) stateDescription = "Environment unavailable"
                                        },
                                    accentAction = false,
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
                                    modifier = Modifier.size(44.dp).background(
                                        stateColor.copy(alpha = .12f), RoundedCornerShape(14.dp)
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (badge.severity == KlyroRuntimeBadgeSeverity.READY) {
                                        Icon(
                                            painterResource(R.drawable.hugeicons_checkmark_circle_01),
                                            contentDescription = null,
                                            tint = stateColor,
                                            modifier = Modifier.size(24.dp)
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
                                        Text(stringResource(R.string.terminal_session_label),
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
                                            Text(stringResource(R.string.action_copy), color = ui.accent, fontSize = 13.sp)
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
                            if (KlyroRuntimeRepairPolicy.canOffer(
                                    runtimeInstalled, runtimeVerified,
                                    technicalErrorDetails != null, hasLiveSessions,
                                    installing, verifyingRuntime
                                )) {
                                TextButton(
                                    onClick = { showRepairConfirmation = true },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) { Text(stringResource(R.string.repair_bootstrap_action), color = ui.warningInk) }
                            }
                        }
                    }

                }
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
                onAssignCurrentTab = onAssignWorkspace,
                onSwitchTab = ::resumeHomeTab, onRenameTab = onRenameTab,
                onReorderWorkspaceSessions = onReorderWorkspaceSessions,
                onCloseWorkspaceSessions = onCloseWorkspaceSessions,
                onDismiss = { showHomeWorkspaces = false }
            )
        }
    }
    installedReleaseNotes?.takeIf { idleHome }?.let { release ->
        CompositionLocalProvider(LocalHomePatternVisibility provides homePatternVisibility) {
            KlyroInstalledUpdateSheet(release,
                onHistory = {
                    installedReleaseNotes = null
                    showHistoryFromHome = true
                    showHomeSettings = true
                },
                onDismiss = { installedReleaseNotes = null })
        }
    }
    if (showHomeSettings) {
        CompositionLocalProvider(LocalHomePatternVisibility provides homePatternVisibility) {
        KlyroSettingsSheet(
            initialSection = if (showHistoryFromHome) "updates" else "home",
            initialUpdateHistory = showHistoryFromHome,
            fromHome = true,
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
            onResetModifiers = { viewClient?.releaseModifiers() },
            activeModifiers = homeModifiers,
            onSetupStorage = onSetupStorage,
            onImportStorageFolder = onImportStorageFolder,
            diagnosticReport = diagnosticReport,
            onRecheckEnvironment = onRecheck,
            healthPhase = healthPhase,
            lastEnvironmentCheck = lastEnvironmentCheck,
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
            KlyroDialog(
                onDismissRequest = { showRepairConfirmation = false },
                containerColor = ui.sheet,
                title = { Text(stringResource(R.string.repair_bootstrap_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                        Text(stringResource(R.string.repair_bootstrap_body_short))
                        if (hasLiveSessions) {
                            Text(stringResource(R.string.repair_bootstrap_close_sessions_danger),
                                color = ui.danger, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                confirmButton = {
                    KlyroModalDangerButton(
                        enabled = !hasLiveSessions,
                        onClick = {
                            showRepairConfirmation = false
                            onRepair()
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text(stringResource(R.string.repair_replace_bootstrap), fontWeight = FontWeight.SemiBold) }
                },
                dismissButton = {
                    KlyroModalQuietButton(
                        onClick = { showRepairConfirmation = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text(stringResource(R.string.action_cancel)) }
                }
            )
        }
    }
}

internal fun applyAppLanguage(context: android.content.Context, tag: String) {
    val appContext = context.applicationContext
    appContext.getSharedPreferences("klyro_ui_theme", android.content.Context.MODE_PRIVATE)
        .edit().putString("app_language", tag).apply()
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        val localeManager = appContext.getSystemService(android.app.LocaleManager::class.java)
        localeManager?.applicationLocales = if (tag.isEmpty()) {
            android.os.LocaleList.getEmptyLocaleList()
        } else {
            android.os.LocaleList.forLanguageTags(tag)
        }
        // The framework recreates activities with the new locales.
    } else {
        (context as? android.app.Activity)?.recreate()
    }
}
