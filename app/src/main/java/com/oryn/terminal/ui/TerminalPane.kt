package com.oryn.terminal.ui

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import android.content.Intent
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.os.SystemClock
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.res.painterResource
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroHealthReport
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.oryn.terminal.TerminalSessionViewModel
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.oryn.terminal.workspace.WorkspaceSessionFocus
import com.oryn.terminal.core.OrynPaths
import com.oryn.terminal.plugins.KlyroPluginManager
import com.oryn.terminal.plugins.KlyroTerminalPacks
import com.oryn.terminal.plugins.TerminalPackKey
import com.oryn.terminal.plugins.KlyroPluginCommand
import com.oryn.terminal.plugins.KlyroDevToolsCatalog
import com.oryn.terminal.plugins.KlyroDevToolsDiscovery
import com.oryn.terminal.plugins.KlyroDevToolsStore
import com.oryn.terminal.plugins.KlyroDevToolFavoritesStore
import com.oryn.terminal.plugins.KlyroDevToolFavoriteScope
import java.io.File
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** UI-only monotonic state; no command names, arguments or output are retained. */
private data class JobActivityUi(
    val sample: KlyroJobProbe.Sample,
    val detectedAtElapsedMs: Long
)

private fun KlyroJobProbe.Sample.sameStatusAs(other: KlyroJobProbe.Sample): Boolean =
    state == other.state && shellPid == other.shellPid && foregroundGroup == other.foregroundGroup

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TerminalPane(
    session: TerminalSession,
    darkChrome: Boolean,
    themeMode: String,
    accentId: String,
    onAccentIdChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    title: String,
    tabs: List<Pair<Long, String>>,
    activeTabId: Long?,
    outputRevision: Long,
    launchingBash: Boolean,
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
    onDeleteWorkspace: (String) -> Boolean,
    onAssignWorkspace: (Long, String) -> Boolean,
    diagnosticReport: String,
    onRecheck: () -> Unit,
    currentSessionId: () -> Long?,
    onSelectTab: (Long) -> Unit,
    onRenameTab: (Long, String) -> Unit,
    onCloseTab: (Long) -> Unit,
    onNewTab: () -> Unit,
    onReturnHome: () -> Unit,
    onImportFile: () -> Boolean,
    onExportFile: () -> Boolean,
    onSetupStorage: () -> Boolean,
    onSetupSharedStorage: (() -> Boolean)? = null,
    onImportStorageFolder: () -> Boolean,
    sessionClient: OrynTerminalSessionClient,
    viewClient: OrynTerminalViewClient,
    sessionFailureMessage: String?,
    nativePasteRequest: TerminalSessionViewModel.NativePasteRequest?,
    onNativePasteConsumed: (TerminalSessionViewModel.NativePasteRequest) -> Unit,
    onClose: () -> Unit,
    runtimeHasWarnings: Boolean = false,
    healthPhase: KlyroHealthReport.Phase = KlyroHealthReport.Phase.UNCHECKED,
    lastEnvironmentCheck: KlyroHealthReport.Check? = null,
    modifier: Modifier = Modifier,
    onReorderWorkspaceSessions: (String, List<Long>) -> Boolean = { _, _ -> false },
    onCloseWorkspaceSessions: (String, List<Long>) -> Boolean = { _, _ -> false },
    onOpenPlugins: (() -> Unit)? = null,
    onLaunchSsh: ((com.oryn.terminal.ssh.KopaSshProfile) -> Unit)? = null
) {
    val ui = LocalKlyroColors.current
    var showSshProfiles by rememberSaveable { mutableStateOf(false) }
    val terminalPacks = rememberTerminalPackState()
    val terminalCanvas = KlyroTerminalPalette.canvas(ui, terminalPacks.theme)
    // TerminalView stays dark for ANSI contrast; only surrounding chrome changes.
    val TerminalBackground = ui.background
    val TerminalSurface = ui.chrome
    val TerminalAccent = ui.accent
    val TerminalText = ui.foreground
    val TerminalMuted = ui.muted
    val frameMotif by rememberTerminalFrameMotif()
    val inactiveTabSurface = ui.key
    fun write(target: TerminalSession, value: String) {
        TerminalActionPolicy.runIfCurrent(activeTabId, currentSessionId(), target.isRunning()) {
            writeToRunningSession(target, value)
            viewClient.releaseModifiers()
        }
    }
    fun sendCodePointIfRunning(target: TerminalSession, codePoint: Int) {
        TerminalActionPolicy.runIfCurrent(activeTabId, currentSessionId(), target.isRunning()) {
            sendCodePointToRunningSession(target, codePoint)
            viewClient.releaseModifiers()
        }
    }
    var showToolsMenu by remember(session) { mutableStateOf(false) }
    var visibleTerminalLinks by remember(session) { mutableStateOf<List<String>?>(null) }
    var showWorkspaceSheet by remember(session) { mutableStateOf(false) }
    var showCommandPalette by remember(session) { mutableStateOf(false) }
    val currentProject = workspaces.firstOrNull { it.id == selectedWorkspaceId }?.displayName ?: "General"
    val scopedTabs = remember(tabs, tabWorkspaces, selectedWorkspaceId) {
        tabs.filter { WorkspaceSessionFocus.owns(tabWorkspaces, selectedWorkspaceId, it.first) }
    }
    val canStartSession = tabs.size < 8 && !launchingBash
    val activeSession = scopedTabs.firstOrNull { it.first == activeTabId }
    var showTerminalSettings by remember(session) { mutableStateOf(false) }
    var initialSettingsSection by remember(session) { mutableStateOf("home") }
    var sessionSheetId by remember(session) { mutableStateOf<Long?>(null) }
    var renameDialogId by remember(session) { mutableStateOf<Long?>(null) }
    // A session can be closed while its sheet or rename dialog is open.
    LaunchedEffect(scopedTabs, sessionSheetId, renameDialogId) {
        val availableIds = scopedTabs.map { it.first }.toSet()
        if (sessionSheetId != null && sessionSheetId !in availableIds) sessionSheetId = null
        if (renameDialogId != null && renameDialogId !in availableIds) renameDialogId = null
    }
    // Clearing the emulator locally does not emit a PTY onTextChanged event.
    // Force the smart Select/Paste button to observe its fresh transcript.
    var terminalActionRevision by remember(session) { mutableStateOf(0) }
    var selectedOutput by remember(session) { mutableStateOf<String?>(null) }
    var selectedOutputTruncated by remember(session) { mutableStateOf(false) }
    var selectedOutputPage by remember(session) { mutableStateOf(0) }
    val transcriptExport = remember { KlyroTranscriptExportState() }
    val context = LocalContext.current
    LaunchedEffect(activeTabId) {
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.TERMINAL, activeTabId ?: 0)
    }
    val clipboardManager = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    val pinnedStore = remember(context) { KlyroPinnedCommandStore(context) }
    val pinnedWorkspaceId = activeTabId?.let(tabWorkspaces::get) ?: KlyroWorkspaceCatalog.GENERAL
    LaunchedEffect(workspaces) {
        pinnedStore.removeMissingWorkspaces(workspaces.map { it.id }.toSet())
    }
    val pinnedWorkspaceName = workspaces.firstOrNull { it.id == pinnedWorkspaceId }?.displayName ?: "General"
    val keyboardPager = rememberPagerState(pageCount = { 2 })
    val keyboardPagerScope = rememberCoroutineScope()
    val keyboardMotionEnabled = com.oryn.terminal.rememberHomeMotionEnabled()
    var keyboardDockExpanded by rememberSaveable { mutableStateOf(true) }
    val keyboardDockGlass = rememberTerminalDockGlass()
    val compactDock = rememberTerminalDockCompact()
    fun selectDockPage(page: Int) {
        keyboardDockExpanded = true
        keyboardPagerScope.launch {
            if (keyboardMotionEnabled) keyboardPager.animateScrollToPage(page)
            else keyboardPager.scrollToPage(page)
        }
    }
    var clipboardAvailable by remember(session) {
        mutableStateOf(ClipboardTextReader.hasPlainText(clipboardManager))
    }
    val lifecycleOwner = context as? LifecycleOwner
    var tabJobActivity by remember { mutableStateOf<Map<Long, JobActivityUi>>(emptyMap()) }
    var recentOutputTabIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var detailsElapsedMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    val latestOutputTimes by rememberUpdatedState(lastOutputElapsedMs)
    val openDetailsId by rememberUpdatedState(sessionSheetId)
    LaunchedEffect(sessionSheetId) {
        if (sessionSheetId != null) detailsElapsedMs = SystemClock.elapsedRealtime()
    }

    LaunchedEffect(jobSessions, lifecycleOwner) {
        // Expire old output badges even when there is no remaining process to sample.
        tabJobActivity = tabJobActivity.filterKeys { it in jobSessions }
        recentOutputTabIds = recentOutputTabIds.filterTo(mutableSetOf()) { it in jobSessions }
        if (jobSessions.isEmpty()) return@LaunchedEffect
        suspend fun monitorJobs() {
            while (true) {
                val measured = withContext(Dispatchers.IO) {
                    jobSessions.mapValues { (_, terminal) -> KlyroJobProbe.sample(terminal) }
                }
                val now = SystemClock.elapsedRealtime()
                val previous = tabJobActivity
                val next = measured.mapValues { (tabId, sample) ->
                    val old = previous[tabId]
                    if (old != null && old.sample.sameStatusAs(sample)) {
                        old
                    } else {
                        JobActivityUi(sample, now)
                    }
                }
                // Compose sees no state change if successive samples are equivalent.
                tabJobActivity = next
                val outputs = latestOutputTimes
                recentOutputTabIds = jobSessions.keys.filterTo(mutableSetOf()) { id ->
                    val lastOutput = outputs[id] ?: 0L
                    KlyroJobProbe.recentOutput(lastOutput, now)
                }
                if (next[openDetailsId]?.sample?.hasForegroundJob() == true) {
                    detailsElapsedMs = now
                }
                delay(1_400L)
            }
        }
        val lifecycle = lifecycleOwner?.lifecycle
        if (lifecycle == null) monitorJobs() else {
            // Resume samples immediately and cancel polling entirely in the background.
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { monitorJobs() }
        }
    }
    fun recentOutput(id: Long): Boolean = id in recentOutputTabIds
    // Keep TalkBack descriptions stable during duration ticks.
    fun activitySpeech(id: Long): String = if (id in finishedTabIds) "Session ended" else
        KlyroJobProbe.statusLabel(tabJobActivity[id]?.sample, recentOutput(id))
    fun activityLabel(id: Long): String {
        if (id in finishedTabIds) return "Session ended"
        val uiState = tabJobActivity[id]
        val result = activitySpeech(id)
        return if (uiState?.sample?.hasForegroundJob() == true) {
            "$result · " + KlyroJobProbe.elapsedLabel(
                uiState.detectedAtElapsedMs, detailsElapsedMs
            )
        } else result
    }
    fun compactActivity(id: Long): String? = when {
        id in finishedTabIds -> "DONE"
        tabJobActivity[id]?.sample?.hasForegroundJob() == true -> "JOB"
        recentOutput(id) -> "OUT"
        else -> null
    }

    DisposableEffect(clipboardManager, session, lifecycleOwner) {
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            clipboardAvailable = ClipboardTextReader.hasPlainText(clipboardManager)
        }
        val observer = LifecycleEventObserver { _, event ->
            // Clipboard access is restricted in the background on modern
            // Android; refresh availability when the terminal regains focus.
            if (event == Lifecycle.Event.ON_RESUME) {
                clipboardAvailable = ClipboardTextReader.hasPlainText(clipboardManager)
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        runCatching { clipboardManager?.addPrimaryClipChangedListener(listener) }
        clipboardAvailable = ClipboardTextReader.hasPlainText(clipboardManager)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            runCatching { clipboardManager?.removePrimaryClipChangedListener(listener) }
        }
    }
    var pendingMultilinePaste by remember(session) { mutableStateOf<TerminalPasteReview?>(null) }
    fun pasteClipboard() {
        if (pendingMultilinePaste != null) {
            Toast.makeText(context, "Finish reviewing the current paste first", Toast.LENGTH_SHORT).show()
            return
        }
        val emulator = session.emulator
        if (!session.isRunning() || emulator == null) {
            Toast.makeText(context, "Terminal unavailable; start or reopen a session to paste",
                Toast.LENGTH_SHORT).show()
            return
        }
        val content = ClipboardTextReader.readPlainText(clipboardManager)
        if (!ClipboardPastePolicy.canPaste(content)) {
            Toast.makeText(context, "No supported clipboard text", Toast.LENGTH_SHORT).show()
        } else if (ClipboardPastePolicy.requiresConfirmation(content)) {
            val tabId = activeTabId
            if (tabId != null && currentSessionId() == tabId) {
                pendingMultilinePaste = TerminalPasteReview(tabId, content!!)
            } else {
                Toast.makeText(context, "Paste not sent — session changed", Toast.LENGTH_SHORT).show()
            }
        } else {
            // Termux TerminalEmulator handles DECSET 2004 bracketed paste.
            val accepted = TerminalActionPolicy.pasteIfCurrent(
                activeTabId, currentSessionId(), session.isRunning(), content!!
            ) { emulator.pasteWithResult(it) }
            if (!accepted) Toast.makeText(context,
                "Paste not sent — session changed or input busy", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(nativePasteRequest, session) {
        nativePasteRequest?.let { request ->
            val incoming = request.text
            val emulator = session.emulator
            // Revalidate the original tab, not whichever pane now has focus.
            if (request.tabId != activeTabId || request.tabId != currentSessionId()) {
                Toast.makeText(context, "Paste not sent — session changed",
                    Toast.LENGTH_SHORT).show()
            } else if (pendingMultilinePaste != null) {
                Toast.makeText(context, "Finish reviewing the current paste first", Toast.LENGTH_SHORT).show()
            } else if (!session.isRunning() || emulator == null) {
                Toast.makeText(context, "Terminal unavailable; paste cancelled",
                    Toast.LENGTH_SHORT).show()
            } else if (!ClipboardPastePolicy.canPaste(incoming)) {
                Toast.makeText(context, "Unsupported or unsafe pasted text",
                    Toast.LENGTH_SHORT).show()
            } else if (ClipboardPastePolicy.requiresConfirmation(incoming)) {
                pendingMultilinePaste = TerminalPasteReview(request.tabId, incoming)
            } else {
                val accepted = TerminalActionPolicy.pasteIfCurrent(
                    activeTabId, currentSessionId(), session.isRunning(), incoming
                ) { emulator.pasteWithResult(it) }
                if (!accepted) Toast.makeText(context,
                    "Paste not sent — session changed or input busy", Toast.LENGTH_SHORT).show()
            }
            // Consume only this event. A second identical paste can arrive before
            // Compose dispatches this acknowledgement.
            onNativePasteConsumed(request)
        }
    }
    var activeTerminalView by remember(session) { mutableStateOf<TerminalView?>(null) }
    var readingHistory by remember(session) { mutableStateOf(false) }
    val fontPreferences = remember(context) {
        context.getSharedPreferences("klyro_terminal_preferences", Context.MODE_PRIVATE)
    }
    var terminalFontSp by remember {
        mutableStateOf(KlyroTerminalFonts.normalizeSize(fontPreferences.getFloat("font_size_sp", KlyroTerminalFonts.DEFAULT_SIZE)))
    }
    var terminalFontId by remember {
        mutableStateOf(KlyroTerminalFonts.normalize(fontPreferences.getString("font_family", "system")))
    }
    val terminalTypeface = remember(context, terminalFontId) {
        KlyroTerminalFonts.load(context, terminalFontId)
    }
    val terminalTextSizePx = with(LocalDensity.current) { terminalFontSp.sp.roundToPx() }
    // Avoid resetting pinch-to-zoom during unrelated Compose recomposition.
    LaunchedEffect(terminalTextSizePx, activeTerminalView) {
        viewClient.setBaseTextSizePx(terminalTextSizePx)
        activeTerminalView?.setTextSize(terminalTextSizePx)
    }
    LaunchedEffect(terminalTypeface, activeTerminalView) {
        activeTerminalView?.setTypeface(terminalTypeface)
    }
    LaunchedEffect(terminalCanvas, activeTerminalView) {
        activeTerminalView?.setBackgroundColor(terminalCanvas.toArgb())
        activeTerminalView?.invalidate()
    }
    fun changeTerminalFont(size: Float) {
        terminalFontSp = KlyroTerminalFonts.normalizeSize(size)
        fontPreferences.edit().putFloat("font_size_sp", terminalFontSp).apply()
    }
    var showTranscriptSearch by rememberSaveable(session) { mutableStateOf(false) }
    var transcriptQuery by rememberSaveable(session) { mutableStateOf("") }
    var findMatchCase by rememberSaveable(session) { mutableStateOf(false) }
    var searchIndex by rememberSaveable(session) { mutableStateOf(0) }
    var searchPage by rememberSaveable(session) { mutableStateOf(0) }
    var searchSnapshot by remember(session) {
        mutableStateOf<TranscriptSearch.Snapshot?>(null)
    }
    var searchingTranscript by remember(session) { mutableStateOf(false) }
    var pendingSearch by remember(session) { mutableStateOf<Int?>(null) }
    var pendingSearchOffset by remember(session) { mutableStateOf(0) }
    var pendingSearchPage by remember(session) { mutableStateOf(0) }
    var pendingSearchQuery by remember(session) { mutableStateOf("") }
    var pendingSearchCase by remember(session) { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val diagnosticImeBottom = ime.getBottom(density)
    LaunchedEffect(diagnosticImeBottom) {
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.IME, diagnosticImeBottom.toLong())
    }
    // Debounce query edits, but sample output revisions at a bounded cadence.
    // Restarting the debounce for each PTY write starves search during continuous output.
    val latestOutputRevision by rememberUpdatedState(outputRevision)
    // The mutable PTY buffer is still read only on the UI thread.
    LaunchedEffect(
        showTranscriptSearch, transcriptQuery, findMatchCase, searchPage,
        session
    ) {
        if (!showTranscriptSearch || transcriptQuery.isBlank()) {
            searchSnapshot = null
            searchingTranscript = false
            return@LaunchedEffect
        }
        searchingTranscript = true
        delay(170)
        // Idle search has no polling wakeups. Conflate bursts to keep the newest
        // revision (including the trailing update) without restarting the scan loop.
        snapshotFlow { latestOutputRevision }.conflate().collect {
            val emulator = session.emulator
            val snapshot = if (emulator == null) null else TranscriptSearch.scanPage(
                emulator.screen, emulator.mColumns, emulator.mRows,
                transcriptQuery, findMatchCase, searchPage
            )
            val previous = if (searchSnapshot?.pageFromNewest == searchPage) {
                searchSnapshot?.newest?.getOrNull(searchIndex)
            } else null
            searchIndex = when {
                snapshot == null -> 0
                searchIndex == Int.MAX_VALUE -> snapshot.newest.lastIndex.coerceAtLeast(0)
                previous != null -> TranscriptSearch.nearestIndex(
                    snapshot.newest, previous.row, previous.logicalOffset
                )
                else -> 0
            }
            if (snapshot != null && snapshot.pageFromNewest != searchPage) {
                searchPage = snapshot.pageFromNewest
            }
            searchSnapshot = snapshot
            searchingTranscript = false
            delay(170)
        }
    }
    LaunchedEffect(pendingSearch, session, activeTerminalView) {
        val targetRow = pendingSearch ?: return@LaunchedEffect
        val targetOffset = pendingSearchOffset
        val requestedPage = pendingSearchPage
        val requestedQuery = pendingSearchQuery
        val requestedCase = pendingSearchCase
        val view = activeTerminalView ?: return@LaunchedEffect
        // Dialog dismissal and IME animation resize the PTY and reset TerminalView's top row.
        var stableFrames = 0
        var lastHeight = -1
        // Do not hang indefinitely if the keyboard remains open or the view keeps resizing.
        var framesWaited = 0
        while (stableFrames < 3 && framesWaited++ < 120 && view.isAttachedToWindow) {
            withFrameNanos { }
            stableFrames = if (ime.getBottom(density) == 0 && view.height == lastHeight) stableFrames + 1 else 0
            lastHeight = view.height
        }
        // A detached/closed PTY must never receive a deferred scroll or focus.
        var found = false
        if (view.isAttachedToWindow && currentSessionId() == activeTabId && view.getCurrentSession() === session) {
            session.emulator?.let { emulator ->
                val result = TranscriptSearch.scanPage(
                    emulator.screen, emulator.mColumns, emulator.mRows,
                    requestedQuery, requestedCase, requestedPage
                )
                val selected = result.newest.getOrNull(
                    TranscriptSearch.nearestIndex(result.newest, targetRow, targetOffset)
                )
                if (selected != null) {
                    found = true
                    com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.SCROLL, selected.row.toLong())
                    view.setTopRow(TranscriptSearch.topRow(
                        selected.row, emulator.mRows, emulator.screen.activeTranscriptRows
                    ))
                    view.invalidate()
                }
            }
        }
        if (!found && currentSessionId() == activeTabId) {
            Toast.makeText(context, "Search result is no longer available", Toast.LENGTH_SHORT).show()
        }
        // Focus restoration belongs to the modal-aware effect below. Never
        // steal focus from a new dialog opened while the IME was resizing.
        pendingSearch = null
    }
    fun openSessionSheet(id: Long) {
        if (scopedTabs.any { it.first == id }) {
            sessionSheetId = id
        }
    }
    val controlActive = viewClient.isControlDown()
    val altActive = viewClient.isAltDown()
    val shiftActive = viewClient.isShiftDown()
    val fnActive = viewClient.isFnDown()
    var endSessionTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(scopedTabs, endSessionTargetId) {
        if (endSessionTargetId != null && scopedTabs.none { it.first == endSessionTargetId }) endSessionTargetId = null
    }
    val showEndSessionConfirmation = endSessionTargetId != null
    var warningNoteDismissed by rememberSaveable(session, runtimeHasWarnings) { mutableStateOf(false) }

    LaunchedEffect(
        activeTabId, activeTerminalView, sessionSheetId, renameDialogId,
        showWorkspaceSheet, showCommandPalette, showToolsMenu,
        showTerminalSettings, showTranscriptSearch, showEndSessionConfirmation,
        selectedOutput, pendingMultilinePaste, transcriptExport.active
    ) {
        if (sessionSheetId == null && renameDialogId == null &&
            !showWorkspaceSheet &&
            !showCommandPalette && !showToolsMenu && !showTerminalSettings &&
            !showTranscriptSearch && !showEndSessionConfirmation &&
            selectedOutput == null && pendingMultilinePaste == null && !transcriptExport.active
        ) {
            activeTerminalView?.takeIf { it.isAttachedToWindow && it.getCurrentSession() === session && currentSessionId() == activeTabId }?.let { view ->
                view.isFocusableInTouchMode = true
                view.requestFocus()
            }
        }
    }

    BackHandler(
        enabled = !showEndSessionConfirmation && !showToolsMenu &&
            !showTerminalSettings && !showTranscriptSearch &&
            !showWorkspaceSheet && !showCommandPalette &&
            pendingMultilinePaste == null && selectedOutput == null && !transcriptExport.active &&
            sessionSheetId == null && renameDialogId == null
    ) {
        onReturnHome()
    }

    var showSessionDrawer by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val adaptiveToolbar = fontPreferences.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, false)
    val terminalLayout = KlyroTerminalLayoutPolicy.resolve(
        imeBottomPx = ime.getBottom(density),
        maxHeightDp = maxHeight.value,
        fontScale = density.fontScale,
        adaptiveHeader = fontPreferences.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, false),
        adaptiveToolbar = adaptiveToolbar,
        sessionDrawerEnabled = fontPreferences.getBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, false)
    )
    val compact = terminalLayout.compactHeader
    val showReturnToLive = readingHistory && maxWidth >= (if (scopedTabs.size == 2) 408.dp else 380.dp)
    fun selectTerminalOutput(expectedSelection: Boolean) {
        // Honor the action shown at touch-down, not a different action caused
        // by terminal output changing between composition and the tap.
        if (!expectedSelection) {
            pasteClipboard()
            return
        }
        val snapshot = session.emulator?.screen?.getTranscriptTail(TerminalActionPolicy.MAX_SELECTION_UTF16_UNITS)
        val output = snapshot?.text.orEmpty()
        if (TerminalActionPolicy.hasCopyableOutput(output)) {
            selectedOutputPage = 0
            selectedOutputTruncated = snapshot?.truncated == true
            selectedOutput = TerminalActionPolicy.selectionTail(output)
        } else {
            Toast.makeText(context, "Terminal output changed; nothing to select",
                Toast.LENGTH_SHORT).show()
        }
    }
    // Never reduce key targets below Android's 48dp minimum: scroll narrow rows.
    val adaptiveToolbarActive = adaptiveToolbar &&
        (terminalLayout.keyboardOpen || density.fontScale >= 1.3f)
    val singleKeyRow = terminalLayout.compactToolbar &&
        (maxWidth >= 736.dp || adaptiveToolbarActive)
    val canSendKeys = session.isRunning() && session.emulator != null && activeTabId !in finishedTabIds
    LaunchedEffect(canSendKeys, viewClient) {
        // Clear sticky modifiers when a PTY exits while a key is held.
        if (!canSendKeys) viewClient.releaseModifiers()
    }
    val toolsMenuMaxWidth = maxWidth - KlyroUiMetrics.spaceXl
    val toolsMenuMaxHeight = maxHeight - KlyroUiMetrics.minTouch
    val toolsMenu: @Composable () -> Unit = {
        Box {
            IconButton(
                onClick = { showToolsMenu = !showToolsMenu },
                modifier = Modifier.size(KlyroUiMetrics.minTouch).semantics {
                    stateDescription = if (showToolsMenu) "Expanded" else "Collapsed"
                },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (showToolsMenu) ui.key else Color.Transparent
                )
            ) {
                Icon(painterResource(R.drawable.hugeicons_more_vertical),
                    contentDescription = "More actions",
                    tint = if (showToolsMenu) TerminalText else TerminalMuted,
                    modifier = Modifier.size(KlyroUiMetrics.glyphMedium))
            }
            KlyroAnchoredMenu(
                title = "Terminal actions",
                expanded = showToolsMenu,
                onDismissRequest = { showToolsMenu = false },
                modifier = Modifier.semantics { testTag = "terminal-actions-menu" },
                maxWidth = toolsMenuMaxWidth,
                maxHeight = toolsMenuMaxHeight
            ) {
                if (activeSession != null) {
                    val workspaceId = tabWorkspaces[activeSession.first] ?: KlyroWorkspaceCatalog.GENERAL
                    val workspace = workspaces.firstOrNull { it.id == workspaceId }?.displayName ?: "General"
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(ui.tile)
                            .semantics { testTag = "terminal-actions-context" }
                            .padding(horizontal = KlyroUiMetrics.spaceLg, vertical = KlyroUiMetrics.spaceSm),
                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                    ) {
                        Text(activeSession.second,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold, color = ui.foreground,
                            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(if (activeSession.first in finishedTabIds) "$workspace · Session ended" else workspace,
                            style = MaterialTheme.typography.bodySmall, color = ui.muted,
                            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                KlyroMenuItem("Command Palette", R.drawable.hugeicons_search_01, emphasized = true) {
                    showToolsMenu = false
                    showCommandPalette = true
                }
                KlyroMenuItem(stringResource(R.string.terminal_visible_links), R.drawable.hugeicons_arrow_up_right_01,
                    enabled = session.emulator != null) {
                    showToolsMenu = false
                    visibleTerminalLinks = viewClient.visibleWebLinks(session)
                }
                if (!showReturnToLive) {
                    KlyroMenuItem(stringResource(R.string.terminal_latest_output), R.drawable.hugeicons_arrow_down_02,
                        enabled = session.emulator != null) {
                        showToolsMenu = false
                        if (!viewClient.jumpToLatestOutput(session)) {
                            Toast.makeText(context, R.string.terminal_latest_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                KlyroMenuItem(stringResource(R.string.transcript_export_action), R.drawable.hugeicons_download_01,
                    enabled = session.emulator != null && !transcriptExport.active) {
                    showToolsMenu = false
                    val snapshot = session.emulator?.screen
                        ?.getTranscriptTail(KlyroTranscriptExportPolicy.MAX_UTF16_UNITS)
                    if (!transcriptExport.offer(snapshot)) {
                        Toast.makeText(context, R.string.transcript_export_empty, Toast.LENGTH_SHORT).show()
                    }
                }
                KlyroMenuItem(stringResource(R.string.session_recovery_action), R.drawable.hugeicons_download_01,
                    enabled = session.emulator != null && activeSession != null && !transcriptExport.active) {
                    showToolsMenu = false
                    val owner = activeSession?.first?.takeIf { it == currentSessionId() }
                        ?.let(tabWorkspaces::get)?.let { id -> workspaces.firstOrNull { it.id == id } }
                    val snapshot = session.emulator?.screen?.getVisibleTranscriptTail(
                        com.oryn.terminal.session.SessionRecoveryStore.MAX_UTF16_UNITS
                    )
                    if (owner == null || !transcriptExport.offerRecovery(snapshot,
                            KlyroTranscriptExportState.RecoveryTarget(owner.id, owner.name))) {
                        Toast.makeText(context, R.string.session_recovery_unavailable, Toast.LENGTH_SHORT).show()
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceXs, horizontal = KlyroUiMetrics.spaceLg),
                    color = ui.muted.copy(alpha = .24f)
                )
                KlyroMenuItem("Workspaces", R.drawable.hugeicons_grid2x2) {
                    showToolsMenu = false
                    showWorkspaceSheet = true
                }
                onOpenPlugins?.let { openPlugins ->
                    KlyroMenuItem(stringResource(R.string.plugin_catalog_title), R.drawable.hugeicons_puzzle) {
                        showToolsMenu = false
                        keyboard?.hide()
                        openPlugins()
                    }
                }
                if (onLaunchSsh != null) {
                    KlyroMenuItem(stringResource(R.string.ssh_profiles), R.drawable.hugeicons_terminal) {
                        showToolsMenu = false
                        keyboard?.hide()
                        showSshProfiles = true
                    }
                }
                KlyroMenuItem("Settings", R.drawable.hugeicons_settings_01) {
                    showToolsMenu = false
                    initialSettingsSection = "home"
                    showTerminalSettings = true
                }
                KlyroMenuItem("Home", R.drawable.hugeicons_home_03) {
                    showToolsMenu = false
                    onReturnHome()
                }
            }
        }
    }
    val tabStripScroll = rememberScrollState()
    val selectedTabRequester = remember { BringIntoViewRequester() }
    val inlineSessionCount = KlyroTerminalLayoutPolicy.inlineSessionCount(
        scopedTabs.size, maxWidth.value, density.fontScale, terminalLayout
    )
    val inlineTabs = scopedTabs.take(inlineSessionCount)
    val overflowTabs = scopedTabs.drop(inlineSessionCount)
    val lifecycleState = lifecycleOwner?.lifecycle?.currentStateFlow?.collectAsState()
    val headerMotion = keyboardMotionEnabled && lifecycleState?.value?.isAtLeast(Lifecycle.State.RESUMED) == true
    val framePhase = rememberTerminalFramePhase(frameMotif.shouldAnimate(
        started = lifecycleState?.value?.isAtLeast(Lifecycle.State.STARTED) == true,
        paneVisible = true, // TerminalPane is removed when Home or Plugins is displayed.
        motionEnabled = keyboardMotionEnabled
    ))
    val frameAnchor = remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val frameScene = remember(frameMotif, framePhase, TerminalAccent, TerminalText, TerminalBackground) {
        TerminalFrameScene(frameMotif, framePhase,
            androidx.compose.ui.graphics.lerp(TerminalAccent, TerminalText, .12f), TerminalBackground, frameAnchor)
    }
    val rainline = rememberKlyroRainlinePhase(headerMotion && scopedTabs.any { compactActivity(it.first) == "JOB" })
    LaunchedEffect(activeTabId, overflowTabs, compact) {
        if (activeTabId != null && overflowTabs.any { it.first == activeTabId }) {
            withFrameNanos { }
            selectedTabRequester.bringIntoView()
        }
    }
    val sessionTab: @Composable (Pair<Long, String>, Modifier) -> Unit = { (id, tabTitle), tabModifier ->
        KlyroTerminalSessionTab(
            title = tabTitle,
            workspaceName = workspaces.firstOrNull {
                it.id == (tabWorkspaces[id] ?: KlyroWorkspaceCatalog.GENERAL)
            }?.name ?: "General",
            active = id == activeTabId,
            activityTag = compactActivity(id),
            activityAnnouncement = activitySpeech(id),
            showUnreadOutput = id in tabsWithUnreadOutput,
            modifier = tabModifier,
            motionEnabled = headerMotion,
            rainlinePhase = rainline,
            onSelect = { onSelectTab(id) },
            onManage = { openSessionSheet(id) }
        )
    }
    val newSession: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(
                    enabled = canStartSession,
                    role = Role.Button,
                    onClickLabel = if (launchingBash) "Starting Bash…"
                        else if (tabs.size < 8) "New terminal" else
                        "Maximum 8 terminal sessions",
                    onClick = onNewTab
                )
                .semantics {
                    contentDescription = if (launchingBash) "Starting Bash…"
                        else if (tabs.size < 8) "New terminal" else
                        "Maximum 8 terminal sessions"
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                // A translucent affordance, distinct from the active tab.
                color = if (canStartSession) TerminalAccent.copy(alpha = 0.14f) else inactiveTabSurface,
                contentColor = if (canStartSession) TerminalAccent else TerminalMuted,
                shape = androidx.compose.foundation.shape.CircleShape,
                border = null
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (launchingBash) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                            color = TerminalAccent)
                    } else if (tabs.size < 8) {
                        Icon(painterResource(R.drawable.hugeicons_plus_sign),
                            contentDescription = null,
                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                    } else {
                        Text("8/8", fontSize = 10.sp, color = TerminalMuted,
                            fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
    val returnToLive: @Composable () -> Unit = {
        if (showReturnToLive) {
            KlyroReturnToLiveButton(tint = TerminalText) { viewClient.jumpToLatestOutput(session) }
        }
    }
    val drawerButton: @Composable () -> Unit = {
        if (terminalLayout.sessionDrawerEnabled) {
            Box(
                modifier = Modifier.size(KlyroUiMetrics.minTouch)
                    .clickable(role = Role.Button, onClickLabel = "Open session drawer") { showSessionDrawer = true }
                    .semantics { contentDescription = "Open session drawer" },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(R.drawable.hugeicons_terminal), null, modifier = Modifier.size(20.dp)) }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalBackground)
    ) {
        // Header chrome remains distinct from the terminal output and dock.
        Column(Modifier.fillMaxWidth().background(TerminalSurface)) {
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = KlyroUiMetrics.compactRow)
                        .padding(horizontal = KlyroUiMetrics.spaceSm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        Surface(
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                .clickable(
                                    onClickLabel = "Choose workspace",
                                    role = Role.Button,
                                    onClick = { showWorkspaceSheet = true }
                                )
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Workspace: $currentProject"
                                },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(
                                KlyroUiMetrics.controlCorner
                            ),
                            color = Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = if (inlineSessionCount == 2) KlyroUiMetrics.spaceXs else KlyroUiMetrics.spaceMd,
                                    vertical = KlyroUiMetrics.spaceXs
                                ),
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (inlineSessionCount == 0) Icon(
                                    painterResource(R.drawable.hugeicons_grid2x2),
                                    contentDescription = null,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall),
                                    tint = TerminalMuted
                                )
                                Text(
                                    currentProject,
                                    modifier = Modifier.weight(1f, fill = false),
                                    color = TerminalText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Icon(
                                    painter = painterResource(R.drawable.hugeicons_chevron_right),
                                    contentDescription = null,
                                    modifier = Modifier.rotate(90f).size(KlyroUiMetrics.spaceLg),
                                    tint = TerminalMuted
                                )
                            }
                        }
                    }
                    inlineTabs.forEachIndexed { index, tab ->
                        key(tab.first) {
                            if (index > 0) Spacer(Modifier.width(KlyroUiMetrics.spaceXs))
                            sessionTab(tab, Modifier.weight(1f).then(
                                if (index == 1 && canStartSession)
                                    Modifier.sessionAddCutout(TerminalSurface) else Modifier
                            ))
                        }
                    }
                    returnToLive()
                    drawerButton()
                    newSession()
                    toolsMenu()
                }
            }

            // With more than two sessions, use a single rail for every tab.
            // Plus and the overflow menu remain in the header.
            AnimatedVisibility(
                visible = overflowTabs.isNotEmpty(),
                // Animate the drawing, not the height: don't ask the PTY to
                // reflow its rows over multiple animation frames.
                enter = if (headerMotion) {
                    val settle = tween<IntOffset>(160, easing = LinearOutSlowInEasing)
                    fadeIn(tween(145), initialAlpha = .76f) +
                        slideInVertically(settle) { fullHeight -> -fullHeight / 13 }
                } else EnterTransition.None,
                exit = ExitTransition.None
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.spaceSm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (compact) toolsMenu()
                    Row(
                        modifier = Modifier.weight(1f)
                            .sessionOverflowIndicator(tabStripScroll, TerminalAccent)
                            .horizontalScroll(tabStripScroll)
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        overflowTabs.forEach { (id, tabTitle) ->
                            key(id) {
                                sessionTab(id to tabTitle, if (id == activeTabId)
                                    Modifier.bringIntoViewRequester(selectedTabRequester) else Modifier)
                            }
                        }
                    }
                    if (compact) {
                        returnToLive()
                        drawerButton()
                        newSession()
                    }
                }
            }
        }

        val finishedMessage = sessionFailureMessage ?: if (activeTabId in finishedTabIds)
            "Session finished. Output is retained until you close this tab." else null
        if (finishedMessage != null) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = if (sessionFailureMessage != null) ui.dangerContainer else ui.tile,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.controlCorner)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        finishedMessage,
                        color = if (sessionFailureMessage != null) ui.danger else ui.foreground,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onReturnHome,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Text("Home", color = TerminalText, fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = { endSessionTargetId = activeTabId },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) {
                        Text("Close tab", color = TerminalText, fontSize = 12.sp)
                    }
                    }
                }
            }
        }

        if (runtimeHasWarnings && finishedMessage == null && !warningNoteDismissed) {
            KlyroTerminalRuntimeWarningBanner(
                onReviewDiagnostics = {
                    initialSettingsSection = "diagnostics"
                    showTerminalSettings = true
                },
                onDismiss = { warningNoteDismissed = true }
            )
        }

        Box(
            // A single consistently clipped surface replaces the previous
            // square AndroidView with misaligned decorative corner strips.
            modifier = Modifier.fillMaxWidth().weight(1f)
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                .background(terminalCanvas)
        ) {
        key(session) {
        AndroidView(
            // Inset real terminal glyphs inside the clipped rounded viewport.
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            factory = { context ->
                TerminalView(context, null).apply {
                    // TerminalView is final. The upstream
                    // floating ActionMode's More calls showContextMenu().
                    // Register a real Android context-menu item; do not
                    // subclass the terminal or replace its selection engine.
                    setOnCreateContextMenuListener { menu, _, _ ->
                        menu.add("Select all").setOnMenuItemClickListener {
                            // Explicit native Select all must never activate clipboard Paste.
                            selectTerminalOutput(expectedSelection = true)
                            true
                        }
                    }
                    setTerminalViewClient(viewClient)
                    setTextSize(terminalTextSizePx)
                    setTypeface(terminalTypeface)
                    setBackgroundColor(terminalCanvas.toArgb())
                    isFocusable = true
                    isFocusableInTouchMode = true
                    sessionClient.attachView(this)
                    viewClient.attachView(this)
                    addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                        if (right-left != oldRight-oldLeft || bottom-top != oldBottom-oldTop)
                            com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.RESIZE,
                                (right-left).toLong(), (bottom-top).toLong())
                    }
                    attachSession(session)
                    activeTerminalView = this
                    setScrollbackObserver { readingHistory = it }
                }
            },
            update = { view ->
                // Avoid redundant client attachments on every Compose recomposition.
                if (activeTerminalView !== view) {
                    activeTerminalView = view
                    sessionClient.attachView(view)
                    viewClient.attachView(view)
                }
                if (view.getCurrentSession() !== session) {
                    view.attachSession(session)
                }
            },
            onRelease = { view ->
                // Compose can remove this AndroidView when Klyro is sent home,
                // switched to another tab, or recreated. Do not keep an old
                // Activity/View tree pinned by process-owned session clients.
                view.setScrollbackObserver(null)
                sessionClient.detachViewIfCurrent(view)
                viewClient.detachViewIfCurrent(view)
                if (activeTerminalView === view) activeTerminalView = null
            }
        )
        }
        }

        // Portrait: two fixed rows; compact height: one scrollable row to preserve PTY height.
        // A collapsed dock never asks for selection state. Its page content is
        // mounted lazily; defer even the bounded visible-screen snapshot until then.
        val canSelect by remember(session, outputRevision, terminalActionRevision) {
            lazy(LazyThreadSafetyMode.NONE) {
                session.emulator?.let { emulator ->
                    val screen = emulator.screen
                    screen.activeTranscriptRows > 0 ||
                        TerminalActionPolicy.hasCopyableOutput(
                            screen.getSelectedText(0, 0,
                                emulator.mColumns - 1, emulator.mRows - 1)
                        )
                } ?: false
            }
        }
        fun toggleDockShift() { viewClient.setShiftDown(!viewClient.isShiftDown()) }
        fun toggleDockFn() { viewClient.setFnDown(!viewClient.isFnDown()) }
        fun findDockOutput() { searchIndex = 0; showTranscriptSearch = true }
        fun clearDockOutput() {
            keyboardPagerScope.launch {
                val sample = withContext(Dispatchers.IO) { KlyroJobProbe.sample(session) }
                if (currentSessionId() != activeTabId || !session.isRunning()) return@launch
                when (TerminalDisplayActions.clearSafely(
                    session, sample.state == KlyroJobProbe.State.SHELL_FOREGROUND
                )) {
                    TerminalDisplayActions.ClearResult.SCREEN_AND_SCROLLBACK -> {
                        terminalActionRevision++
                        activeTerminalView?.setTopRow(0)
                        activeTerminalView?.invalidate()
                    }
                    TerminalDisplayActions.ClearResult.SCROLLBACK_ONLY -> {
                        terminalActionRevision++
                        activeTerminalView?.setTopRow(0)
                        activeTerminalView?.invalidate()
                        Toast.makeText(context,
                            "Scrollback cleared; current program and input preserved",
                            Toast.LENGTH_SHORT).show()
                    }
                    TerminalDisplayActions.ClearResult.UNAVAILABLE -> Toast.makeText(context,
                        "Clear unavailable in full-screen programs or a closed terminal",
                        Toast.LENGTH_SHORT).show()
                }
            }
        }
        fun jumpToScrollEdge(oldest: Boolean) {
            if (!oldest) {
                viewClient.jumpToLatestOutput(session)
                return
            }
            val view = activeTerminalView ?: return
            val emulator = view.getCurrentSession()?.emulator ?: return
            if (view.getCurrentSession() !== session || emulator.isAlternateBufferActive ||
                view.isSelectingText()) return
            val history = emulator.screen.activeTranscriptRows
            view.setTopRow(-history)
            view.invalidate()
            if (history > 0) Toast.makeText(context,
                "Oldest retained terminal output", Toast.LENGTH_SHORT).show()
        }
        val escapeKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("ESC", modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys) { sendCodePointIfRunning(session, 27) }
        }
        val tabKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("TAB", modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys) { sendCodePointIfRunning(session, 9) }
        }
        val ctrlKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("CTRL", active = controlActive, modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys) {
                viewClient.setControlDown(!viewClient.isControlDown())
            }
        }
        val altKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("ALT", active = altActive, modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys) {
                viewClient.setAltDown(!viewClient.isAltDown())
            }
        }
        val shiftKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("SHIFT", active = shiftActive, modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys) {
                toggleDockShift()
            }
        }
        val fnKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("FN", active = fnActive, modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys) {
                toggleDockFn()
            }
        }
        val pasteKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("PASTE", description = "Paste clipboard",
                modifier = Modifier.weight(1f), darkChrome = darkChrome,
                enabled = canSendKeys && clipboardAvailable && pendingMultilinePaste == null && nativePasteRequest == null) {
                pasteClipboard()
            }
        }
        val selectKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("SELECT", description = "Select terminal output", active = selectedOutput != null,
                glyph = R.drawable.klyro_select_output,
                modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSelect) {
                selectTerminalOutput(expectedSelection = true)
            }
        }
        val leftKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("←", description = "Left arrow", glyph = R.drawable.hugeicons_arrow_left_02, modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSendKeys,
                longClickDescription = "Go to start of line",
                onLongClick = { write(session, TerminalNavigationPolicy.horizontalLongPress(false,
                    session.emulator?.isAlternateBufferActive == true, controlActive, altActive, shiftActive)) }
            ) { write(session, TerminalNavigationPolicy.arrow('D', controlActive, altActive, shiftActive)) }
        }
        val upKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("↑", description = "Up arrow", glyph = R.drawable.hugeicons_arrow_up_02, modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSendKeys) { write(session, TerminalNavigationPolicy.arrow('A', controlActive, altActive, shiftActive)) }
        }
        val downKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("↓", description = "Down arrow", glyph = R.drawable.hugeicons_arrow_down_02, modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSendKeys) { write(session, TerminalNavigationPolicy.arrow('B', controlActive, altActive, shiftActive)) }
        }
        val rightKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("→", description = "Right arrow", glyph = R.drawable.hugeicons_arrow_right_02, modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSendKeys,
                longClickDescription = "Go to end of line",
                onLongClick = { write(session, TerminalNavigationPolicy.horizontalLongPress(true,
                    session.emulator?.isAlternateBufferActive == true, controlActive, altActive, shiftActive)) }
            ) { write(session, TerminalNavigationPolicy.arrow('C', controlActive, altActive, shiftActive)) }
        }
        val lineEndKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("END", description = "Go to end of line",
                modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSendKeys,
                longClickDescription = "Return to live terminal output",
                onLongClick = { jumpToScrollEdge(oldest = false) }) {
                write(session, TerminalNavigationPolicy.horizontalLongPress(true,
                    session.emulator?.isAlternateBufferActive == true,
                    controlActive, altActive, shiftActive))
            }
        }
        val findKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("FIND", description = "Find in terminal output", active = showTranscriptSearch,
                modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSelect) {
                // Keep the previous query for successive searches in this session.
                findDockOutput()
            }
        }
        val clearKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("CLEAR", description = "Clear terminal screen at shell; otherwise clear scrollback", glyph = R.drawable.hugeicons_eraser,
                cautionOnPress = true, modifier = Modifier.weight(1f), darkChrome = darkChrome, enabled = canSendKeys && session.emulator?.isAlternateBufferActive != true &&
                    (canSelect || (session.emulator?.screen?.activeTranscriptRows ?: 0) > 0)) {
                clearDockOutput()
            }
        }
        val homeKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("HOME", description = "Go to start of line",
                modifier = Modifier.weight(1f), enabled = canSendKeys,
                longClickDescription = "Go to oldest retained output",
                onLongClick = { jumpToScrollEdge(oldest = true) }) {
                write(session, TerminalNavigationPolicy.horizontalLongPress(false,
                    session.emulator?.isAlternateBufferActive == true, controlActive, altActive, shiftActive))
            }
        }
        val pageUpKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("PGUP", description = "Page up", modifier = Modifier.weight(1f), enabled = canSendKeys,
                longClickDescription = "Go to oldest retained output",
                onLongClick = { jumpToScrollEdge(oldest = true) }) {
                write(session, TerminalNavigationPolicy.page(false, controlActive, altActive, shiftActive))
            }
        }
        val pageDownKey: @Composable RowScope.() -> Unit = {
            TerminalExtraKey("PGDN", description = "Page down", modifier = Modifier.weight(1f), enabled = canSendKeys,
                longClickDescription = "Return to live terminal output",
                onLongClick = { jumpToScrollEdge(oldest = false) }) {
                write(session, TerminalNavigationPolicy.page(true, controlActive, altActive, shiftActive))
            }
        }
        val packRows = remember(terminalPacks.keys) { KlyroTerminalPacks.keyRows(terminalPacks.keys) }
        val renderPackKey: @Composable RowScope.(TerminalPackKey) -> Unit = { key ->
            when (key) {
                TerminalPackKey.ESC -> escapeKey()
                TerminalPackKey.TAB -> tabKey()
                TerminalPackKey.CTRL -> ctrlKey()
                TerminalPackKey.ALT -> altKey()
                TerminalPackKey.HOME -> homeKey()
                TerminalPackKey.END -> lineEndKey()
                TerminalPackKey.SELECT -> selectKey()
                TerminalPackKey.SHIFT -> shiftKey()
                TerminalPackKey.FN -> fnKey()
                TerminalPackKey.LEFT -> leftKey()
                TerminalPackKey.UP -> upKey()
                TerminalPackKey.DOWN -> downKey()
                TerminalPackKey.RIGHT -> rightKey()
                TerminalPackKey.CLEAR -> clearKey()
            }
        }
        val firstRow: @Composable RowScope.() -> Unit = {
            packRows[0].forEach { key -> renderPackKey(key) }
        }
        val secondRow: @Composable RowScope.() -> Unit = {
            packRows[1].forEach { key -> renderPackKey(key) }
        }
        KlyroTerminalKeyDock(
            expanded = keyboardDockExpanded,
            selectedPage = keyboardPager.currentPage,
            motionEnabled = keyboardMotionEnabled,
            onToggle = { keyboardDockExpanded = !keyboardDockExpanded },
            onSelectPage = ::selectDockPage,
            glassEnabled = keyboardDockGlass,
            frameScene = frameScene,
            compact = compactDock,
            wideRow = singleKeyRow,
            pageProgress = { keyboardPager.currentPage + keyboardPager.currentPageOffsetFraction }
        ) {
        HorizontalPager(state = keyboardPager, userScrollEnabled = true, modifier = Modifier.fillMaxWidth(),
            beyondViewportPageCount = 1, verticalAlignment = Alignment.CenterVertically) { page ->
            if (page == 1) {
                Column(Modifier.fillMaxWidth().heightIn(min = 96.dp)
                    .drawBehind {
                        val x = size.width / 2f
                        drawLine(ui.muted.copy(alpha = .22f),
                            androidx.compose.ui.geometry.Offset(x, 6.dp.toPx()),
                            androidx.compose.ui.geometry.Offset(x, size.height - 6.dp.toPx()),
                            strokeWidth = 1.dp.toPx())
                    }.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp)) {
                    // Measure both headings on one row so the actions align even when text wraps.
                    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top) {
                        Text("Extra keys", color = ui.muted, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f).padding(horizontal = 2.dp))
                        Text("Pinned commands", color = ui.muted, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f).padding(horizontal = 2.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        KlyroTerminalKeyRow(keyCount = 2) { pageUpKey(); pageDownKey() }
                        KlyroTerminalKeyRow(keyCount = 2) { findKey(); pasteKey() }
                    }
                    Column(Modifier.weight(1f)) {
                KlyroPinnedCommandBar(
                    store = pinnedStore, workspaceId = pinnedWorkspaceId,
                    workspaceName = pinnedWorkspaceName, compact = false, splitDock = true,
                    canExecute = canSendKeys && session.emulator?.isAlternateBufferActive != true &&
                        pendingMultilinePaste == null && nativePasteRequest == null &&
                        tabJobActivity[activeTabId]?.sample?.hasForegroundJob() != true,
                    targetSessionId = activeTabId,
                    onExecute = execute@{ item ->
                        val emulator = session.emulator
                        val expected = activeTabId
                        if (expected == null || expected in finishedTabIds || currentSessionId() != expected || !session.isRunning() ||
                            emulator == null || emulator.isAlternateBufferActive ||
                            pendingMultilinePaste != null || nativePasteRequest != null ||
                            tabJobActivity[expected]?.sample?.hasForegroundJob() == true ||
                            (item.workspaceId != null && item.workspaceId != pinnedWorkspaceId) ||
                            pinnedStore.commands.none { it == item }) {
                            Toast.makeText(context, "Return to the current Bash prompt first.", Toast.LENGTH_SHORT).show()
                            return@execute
                        }
                        val accepted = if (item.runImmediately)
                            TerminalActionPolicy.runCommandIfCurrent(expected, currentSessionId(),
                                currentSessionId() == expected && session.isRunning(),
                                item.command) { emulator.submitPasteWithResult(it) }
                        else emulator.insertPinnedCommandWithResult(item.command)
                        if (!accepted) {
                            Toast.makeText(context, if (item.runImmediately) "Command could not be queued. Try again."
                                else "Not inserted. Multiline or tabbed commands need bracketed paste; check your Bash prompt.",
                                Toast.LENGTH_SHORT).show()
                        } else if (!item.runImmediately) {
                            Toast.makeText(context, "Command inserted; press Enter to run", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                    }
                    }
                }
            } else if (singleKeyRow) {
                KlyroTerminalKeyRow(keyCount = 14) {
                    firstRow()
                    secondRow()
                }
            } else {
                Column(Modifier.fillMaxWidth().heightIn(min = 96.dp), verticalArrangement = Arrangement.Center) {
                    KlyroTerminalKeyRow(keyCount = 7) { firstRow() }
                    KlyroTerminalKeyRow(keyCount = 7) { secondRow() }
                }
            }
        }
        }
    }

    if (showSshProfiles && onLaunchSsh != null) {
        KopaSshProfileSheet(launching = launchingBash, onDismiss = { showSshProfiles = false }, onConnect = onLaunchSsh)
    }

    KlyroSessionDrawer(
        open = showSessionDrawer && terminalLayout.sessionDrawerEnabled,
        tabs = scopedTabs,
        activeTabId = activeTabId,
        finishedTabIds = finishedTabIds,
        unreadTabIds = tabsWithUnreadOutput,
        onSelectTab = onSelectTab,
        onNewTerminal = onNewTab,
        canCreateSession = canStartSession,
        onDismiss = { showSessionDrawer = false }
    )

    }

    KlyroTranscriptExportDialog(transcriptExport)
    visibleTerminalLinks?.let { links ->
        KlyroTerminalLinksDialog(links, onDismiss = { visibleTerminalLinks = null }) { url ->
            visibleTerminalLinks = null
            if (!viewClient.openVisibleWebLink(session, url)) {
                Toast.makeText(context, R.string.terminal_link_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // The native More item opens this in-app Select all action.
    // Selection is performed on a native read-only text surface, without
    // accidentally sending selected content to the running Bash session.
    selectedOutput?.let { output ->
        val truncated = selectedOutputTruncated
        val canCopySession = TerminalActionPolicy.canCopySession(output, truncated)
        val pages = remember(output) { TerminalActionPolicy.selectionPages(output) }
        val selectionPageIndex = selectedOutputPage.coerceIn(0, maxOf(0, pages.lastIndex))
        val visibleOutput = remember(output, selectionPageIndex) {
            pages.getOrNull(selectionPageIndex)?.let { output.substring(it.start, it.end) }.orEmpty()
        }
        fun goToPage(index: Int) {
            if (index !in pages.indices) return
            selectedOutputPage = index
        }
        fun closeSelection() {
            selectedOutput = null
            selectedOutputTruncated = false
        }
        fun copySession() {
            if (!canCopySession) return
            val copied = runCatching {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                    as? ClipboardManager ?: error("Clipboard unavailable")
                clipboard.setPrimaryClip(ClipData.newPlainText("Klyro terminal", output))
            }.isSuccess
            Toast.makeText(context,
                if (copied) context.getString(R.string.terminal_selection_session_copied)
                else context.getString(R.string.terminal_selection_clipboard_unavailable),
                Toast.LENGTH_SHORT
            ).show()
            if (copied) closeSelection()
        }
        KlyroModalTheme {
        KlyroDialog(

            containerColor = ui.sheet,
            onDismissRequest = { closeSelection() },
            title = { Text("Select terminal output") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (truncated) {
                        Text(
                            "Only the latest 2 million UTF-16 characters are selectable; older output is omitted for memory safety.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!canCopySession && visibleOutput.isNotEmpty()) {
                        Text(
                            stringResource(R.string.terminal_selection_session_too_large),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (visibleOutput.isEmpty()) {
                        Text("No output available to select.")
                    } else {
                        if (pages.size > 1) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { goToPage(selectionPageIndex + 1) },
                                    enabled = selectionPageIndex < pages.lastIndex) { Text("Older") }
                                Text("${selectionPageIndex + 1} / ${pages.size}",
                                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium)
                                TextButton(onClick = { goToPage(selectionPageIndex - 1) },
                                    enabled = selectionPageIndex > 0) { Text("Newer") }
                            }
                        }
                        key(selectionPageIndex) {
                        AndroidView(
                            modifier = Modifier.fillMaxWidth().height(244.dp)
                                .semantics { testTag = "terminal-selection-page" },
                            factory = { activityContext ->
                                KlyroSelectionPreview(activityContext).apply {
                                    textView.setText(visibleOutput, TextView.BufferType.SPANNABLE)
                                    textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                                    textView.typeface = android.graphics.Typeface.MONOSPACE
                                }
                            },
                            update = { view ->
                                // Theme changes do not replace the transcript or its selection.
                                view.setInk(ui.terminalInk.toArgb())
                                view.textView.setBackgroundColor(ui.terminal.toArgb())
                            }
                        )
                        }
                    }
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(
                    enabled = canCopySession,
                    onClick = { copySession() },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.terminal_selection_copy_session)) }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { closeSelection() },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Close") }
            }
        )
        }
    }

    if (showTerminalSettings) {
        KlyroSettingsSheet(
            initialSection = initialSettingsSection,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            accentId = accentId,
            onAccentIdChange = onAccentIdChange,
            fontSizeSp = terminalFontSp,
            fontFamilyId = terminalFontId,
            onFontFamilyChange = { id ->
                terminalFontId = KlyroTerminalFonts.normalize(id)
                fontPreferences.edit().putString("font_family", terminalFontId).apply()
            },
            onFontChange = ::changeTerminalFont,
            onResetFont = {
                terminalFontSp = KlyroTerminalFonts.DEFAULT_SIZE
                fontPreferences.edit().remove("font_size_sp").apply()
            },
            onResetModifiers = viewClient::releaseModifiers,
            activeModifiers = buildSet {
                if (controlActive) add("Ctrl")
                if (altActive) add("Alt")
                if (shiftActive) add("Shift")
                if (fnActive) add("Fn")
            },
            onSetupStorage = onSetupStorage,
            onSetupSharedStorage = onSetupSharedStorage,
            onImportStorageFolder = onImportStorageFolder,
            onImportFile = onImportFile,
            onExportFile = onExportFile,
            diagnosticReport = diagnosticReport,
            onRecheckEnvironment = onRecheck,
            healthPhase = healthPhase,
            lastEnvironmentCheck = lastEnvironmentCheck,
            onCopyDiagnostic = {
                val copied = runCatching {
                    val clipboard = clipboardManager ?: error("Clipboard unavailable")
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText("Klyro health snapshot", diagnosticReport)
                    )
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
                val shared = runCatching {
                    context.startActivity(Intent.createChooser(send, "Share Klyro report"))
                }.isSuccess
                if (!shared) {
                    Toast.makeText(context, "No sharing app available", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showTerminalSettings = false }
        )
    }

    pendingMultilinePaste?.let { review ->
        KlyroModalTheme {
        KlyroDialog(

            containerColor = ui.sheet,
            onDismissRequest = { pendingMultilinePaste = null },
            title = { Text("Review terminal paste") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pasting multiple lines may execute commands in the terminal.")
                    Text("${review.lineCount} lines • ${review.utf8ByteCount} UTF-8 bytes",
                        style = MaterialTheme.typography.labelMedium)
                    Text(
                        review.preview,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (review.isPreviewTruncated) {
                        Text(
                            "Only the first ${review.preview.length} of ${review.text.length} characters are shown. The entire script will be pasted.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    } else {
                        Text("Complete clipboard text shown above.",
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                KlyroModalPrimaryButton(onClick = {
                    val requested = pendingMultilinePaste
                    pendingMultilinePaste = null
                    val emulator = session.emulator
                    if (!session.isRunning() || emulator == null) {
                        Toast.makeText(context, "Terminal unavailable; paste cancelled",
                            Toast.LENGTH_SHORT).show()
                    } else if (requested == null || !requested.sendIfCurrent(activeTabId, currentSessionId(), session.isRunning()) {
                            emulator.pasteWithResult(it)
                        }) {
                        Toast.makeText(context, "Paste not sent — session changed or input busy",
                            Toast.LENGTH_SHORT).show()
                    }
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Paste all ${review.lineCount} lines") }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { pendingMultilinePaste = null },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
            }
        )
        }
    }

    sessionSheetId?.let { id ->
        val name = scopedTabs.firstOrNull { it.first == id }?.second
        if (name != null) {
            KlyroSessionSheet(
                sessionId = id,
                sessionName = name,
                isActive = id == activeTabId,
                sessionRunning = id !in finishedTabIds,
                activityStatus = activityLabel(id),
                activityDetail = when {
                    id in finishedTabIds -> "The process has exited. Output remains available until you close the tab."
                    tabJobActivity[id]?.sample?.hasForegroundJob() == true ->
                        "A different process group owns the foreground PTY. Elapsed time is approximate."
                    tabJobActivity[id]?.sample?.state == KlyroJobProbe.State.UNAVAILABLE ->
                        "Android did not provide a readable foreground process group."
                    else -> "Recent terminal output does not necessarily mean a job is running."
                },
                onDismiss = { sessionSheetId = null },
                onRename = {
                    sessionSheetId = null
                    renameDialogId = id
                },
                onNewTerminal = {
                    sessionSheetId = null
                    // Bash is the only verified shell in Klyro's private runtime;
                    // don't insert an extra one-item sheet before creating it.
                    if (canStartSession) onNewTab()
                },
                canCreateSession = canStartSession,
                launchingBash = launchingBash,
                onActivate = {
                    sessionSheetId = null
                    onSelectTab(id)
                },
                onCloseSession = {
                    sessionSheetId = null
                    onCloseTab(id)
                }
            )
        }
    }
    renameDialogId?.let { id ->
        val name = scopedTabs.firstOrNull { it.first == id }?.second
        if (name != null) {
            KlyroRenameSessionDialog(
                name = name,
                onSave = { newName ->
                    onRenameTab(id, newName)
                    renameDialogId = null
                },
                onDismiss = { renameDialogId = null }
            )
        }
    }
    if (showTranscriptSearch) {
        val findContentMax = if (LocalConfiguration.current.screenHeightDp < 700)
            KlyroUiMetrics.findDialogCompactMax else KlyroUiMetrics.findDialogContentMax
        val emulator = session.emulator
        val snapshot = searchSnapshot
        val matches = if (searchingTranscript) emptyList<TranscriptSearch.Occurrence>()
            else snapshot?.newest.orEmpty()
        val position = if (matches.isEmpty()) 0 else searchIndex.coerceIn(0, matches.lastIndex)
        val selectedMatch = matches.getOrNull(position)
        fun goToMatch(index: Int) {
            if (currentSessionId() != activeTabId) return
            val match = matches.getOrNull(index) ?: return
            val currentEmulator = session.emulator ?: return
            activeTerminalView?.takeIf { it.isAttachedToWindow && it.getCurrentSession() === session }?.let { view ->
                view.setTopRow(TranscriptSearch.topRow(
                    match.row, currentEmulator.mRows, currentEmulator.screen.activeTranscriptRows
                ))
                view.invalidate()
            }
        }
        KlyroModalTheme {
        KlyroDialog(

            containerColor = ui.sheet,
            onDismissRequest = { showTranscriptSearch = false },
            title = { Text("Find in terminal", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = findContentMax)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        shape = KlyroUiMetrics.inputFieldShape,
                        value = transcriptQuery,
                        onValueChange = {
                            transcriptQuery = com.oryn.terminal.core.KlyroTextLimit.takeCodePoints(it, 128)
                            searchIndex = 0
                            searchPage = 0
                            searchSnapshot = null
                        },
                        label = { Text("Find text") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        singleLine = true,
                        trailingIcon = {
                            if (transcriptQuery.isNotEmpty()) {
                                TextButton(onClick = {
                                    transcriptQuery = ""
                                    searchIndex = 0
                                    searchPage = 0
                                    searchSnapshot = null
                                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                    Text("Clear")
                                }
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = KlyroUiMetrics.minTouch)
                            .toggleable(value = findMatchCase, role = Role.Checkbox) {
                                findMatchCase = it
                                searchIndex = 0
                                searchPage = 0
                                searchSnapshot = null
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = findMatchCase, onCheckedChange = null)
                        Text("Match case", fontSize = 13.sp, color = ui.foreground)
                    }
                    Text(
                        when {
                            transcriptQuery.isBlank() -> "Enter text to search"
                            searchingTranscript -> "Searching terminal output…"
                            emulator == null -> "Terminal output unavailable"
                            snapshot == null -> "Searching terminal output…"
                            snapshot.totalCount == 0 -> "No matches"
                            else -> "Match ${snapshot.firstOrdinal + position + 1} of ${snapshot.totalCount}"
                        },
                        color = ui.foreground,
                        fontSize = 12.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    if (snapshot?.limited == true && !searchingTranscript) {
                        Text(
                            "Showing ${snapshot.firstOrdinal + 1}–${snapshot.firstOrdinal + matches.size} " +
                                "of ${snapshot.totalCount} · Page ${snapshot.pageFromNewest + 1}/${snapshot.pageCount} from newest",
                            color = ui.muted, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (selectedMatch != null) {
                        val preview = buildAnnotatedString {
                            val context = selectedMatch.preview
                            if (selectedMatch.logicalOffset > selectedMatch.highlightStart) append("…")
                            append(context.substring(0, selectedMatch.highlightStart))
                            withStyle(SpanStyle(
                                color = ui.onAccent,
                                background = ui.accent,
                                fontWeight = FontWeight.Bold
                            )) {
                                append(context.substring(
                                    selectedMatch.highlightStart, selectedMatch.highlightEnd))
                            }
                            append(context.substring(selectedMatch.highlightEnd))
                        }
                        Surface(
                            color = ui.tile,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.controlCorner)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (selectedMatch.row < 0) "History row ${-selectedMatch.row}"
                                    else "Visible screen row ${selectedMatch.row + 1}",
                                    color = ui.muted, style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = preview,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 3,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                TextButton(
                                    onClick = {
                                        val copied = runCatching {
                                            clipboardManager?.setPrimaryClip(
                                                ClipData.newPlainText("Klyro search excerpt", selectedMatch.preview))
                                            clipboardManager != null
                                        }.getOrDefault(false)
                                        Toast.makeText(context,
                                            if (copied) "Search excerpt copied" else "Clipboard unavailable",
                                            Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                ) { Text("Copy excerpt") }
                            }
                        }
                    }
                    if (matches.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                                onClick = {
                                    searchIndex = TranscriptSearch.nextIndex(position, -1, matches.size)
                                    goToMatch(searchIndex)
                                }
                            ) { Text("Previous") }
                            TextButton(
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                                onClick = {
                                    searchIndex = TranscriptSearch.nextIndex(position, 1, matches.size)
                                    goToMatch(searchIndex)
                                }
                            ) { Text("Next") }
                            TextButton(
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                                onClick = {
                                    if (searchPage > 0) {
                                        searchPage = 0
                                        searchIndex = Int.MAX_VALUE
                                        searchSnapshot = null
                                    } else {
                                        searchIndex = matches.lastIndex
                                        goToMatch(searchIndex)
                                    }
                                }
                            ) { Text("Latest") }
                        }
                    }
                    if (snapshot != null && snapshot.pageCount > 1 &&
                        !searchingTranscript) {
                        Row(modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(
                                enabled = searchPage < snapshot.pageCount - 1,
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                                onClick = {
                                    searchPage += 1
                                    searchIndex = 0
                                    searchSnapshot = null
                                }
                            ) { Text("Older matches") }
                            TextButton(
                                enabled = searchPage > 0,
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                                onClick = {
                                    searchPage -= 1
                                    searchIndex = 0
                                    searchSnapshot = null
                                }
                            ) { Text("Newer matches") }
                        }
                    }
                    if (transcriptQuery.isNotBlank() && !searchingTranscript &&
                        snapshot?.totalCount == 0) {
                        TextButton(onClick = {
                            transcriptQuery = ""; searchIndex = 0
                            searchPage = 0; searchSnapshot = null
                        }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Clear search") }
                    }
                    if (com.oryn.terminal.core.KlyroTextLimit.codePointCount(transcriptQuery) >= 128) {
                        Text("Search text limit reached (128 characters)",
                            color = ui.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = selectedMatch ?: return@Button
                        // Snapshot the selected physical match before IME animation.
                        pendingSearchQuery = transcriptQuery
                        pendingSearchCase = findMatchCase
                        pendingSearchOffset = chosen.logicalOffset
                        pendingSearchPage = searchPage
                        pendingSearch = chosen.row
                        keyboard?.hide()
                        showTranscriptSearch = false
                    },
                    enabled = selectedMatch != null && !searchingTranscript,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.controlCorner)
                ) { Text("Go to line") }
            },
            dismissButton = {
                KlyroModalQuietButton(onClick = { showTranscriptSearch = false },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
            }
        )
        }
    }

    if (showWorkspaceSheet) {
        KlyroWorkspaceSheet(
            entries = workspaces,
            selectedId = selectedWorkspaceId,
            tabs = tabs,
            finishedTabIds = finishedTabIds,
            tabWorkspaces = tabWorkspaces,
            activeTabId = activeTabId,
            onSelectProject = onSelectWorkspace,
            onCreateProject = onCreateWorkspace,
            onRenameProject = onRenameWorkspace,
            onDeleteProject = onDeleteWorkspace,
            onAssignCurrentTab = onAssignWorkspace,
            onSwitchTab = onSelectTab,
            onRenameTab = onRenameTab,
            onReorderWorkspaceSessions = onReorderWorkspaceSessions,
            onCloseWorkspaceSessions = onCloseWorkspaceSessions,
            onDismiss = { showWorkspaceSheet = false }
        )
    }

    if (showCommandPalette) {
        val privateRoot = remember(context) {
            runCatching {
                OrynPaths(context.filesDir,
                    File(context.applicationInfo.nativeLibraryDir))
            }.getOrNull()
        }
        val privatePrefix = privateRoot?.prefix
        val privateHome = privateRoot?.home
        val pluginManager = remember(context) { KlyroPluginManager(context) }
        val devToolStore = remember(context) { KlyroDevToolsStore(context) }
        val devToolFavoritesStore = remember(context) { KlyroDevToolFavoritesStore(context) }
        var devToolRevision by remember(devToolStore) { mutableStateOf(0) }
        var devToolEntries by remember(devToolStore) { mutableStateOf(devToolStore.allEntries()) }
        var devToolAvailableIds by remember(devToolStore) { mutableStateOf<Set<String>>(emptySet()) }
        var devToolError by remember(devToolStore) { mutableStateOf<String?>(null) }
        LaunchedEffect(devToolStore, devToolRevision, privatePrefix, privateHome) {
            val computed = withContext(Dispatchers.IO) {
                runCatching {
                    val discovery = KlyroDevToolsDiscovery.discoverKlyroPrivateHome(privateHome, privatePrefix)
                    val baseEntries = devToolStore.allEntries()
                    val baseIds = baseEntries.mapTo(hashSetOf()) { it.id }
                    val entries = baseEntries + discovery.commands.filter { it.id !in baseIds }
                    val prefixes = listOfNotNull(privatePrefix, privateHome)
                    val available = entries.filter { entry ->
                        KlyroDevToolsCatalog.isAvailable(entry, prefixes, discovery.availableCommandNames)
                    }.map { it.id }.toSet()
                    Triple(entries, available, discovery.warnings + listOfNotNull(devToolStore.lastError))
                }
            }
            computed.onSuccess { (entries, available, warnings) ->
                devToolEntries = entries
                devToolAvailableIds = available
                // Skipped paths are expected during safe discovery, not a catalog failure.
                devToolError = devToolStore.lastError ?: warnings.firstOrNull {
                    !it.startsWith("Ignored ") && !it.endsWith("availability not claimed")
                }?.take(240)
                if (warnings.isNotEmpty()) android.util.Log.d("KlyroDevTools", "Discovery notices: ${warnings.size}")
            }.onFailure { e ->
                devToolEntries = devToolStore.allEntries()
                devToolAvailableIds = emptySet()
                devToolError = (e.message ?: "Developer-tool discovery failed").take(240)
            }
        }

        val pluginScope = rememberCoroutineScope()
        var pluginRevision by remember(pluginManager) { mutableStateOf(0) }
        var activePluginCommands by remember(pluginManager) { mutableStateOf<List<KlyroPluginCommand>>(emptyList()) }
        var pluginRegistryNotice by remember(pluginManager) { mutableStateOf<String?>("Loading plugins…") }
        var pluginRegistryFailed by remember(pluginManager) { mutableStateOf(false) }
        DisposableEffect(pluginManager) {
            val stopObserving = pluginManager.observeRegistry {
                pluginScope.launch { pluginRevision += 1 }
            }
            // Register before reading to avoid missing a concurrent registry update.
            pluginRevision += 1
            onDispose { stopObserving() }
        }
        LaunchedEffect(pluginManager, pluginRevision) {
            val result = withContext(Dispatchers.IO) { runCatching { pluginManager.activeCommands() } }
            activePluginCommands = result.getOrDefault(emptyList())
            pluginRegistryFailed = result.isFailure
            pluginRegistryNotice = if (result.isFailure) "Saved plugins could not be loaded. Built-in commands remain available." else null
        }
        KlyroCommandPalette(
            installedPrefix = privatePrefix,
            pluginCommands = activePluginCommands,
            pluginRegistryNotice = pluginRegistryNotice,
            pluginRegistryFailed = pluginRegistryFailed,
            onRetryPlugins = { pluginRevision += 1 },
isPluginCommandActive = pluginManager::isActiveCommand,
            devToolEntries = devToolEntries,
            devToolAvailableIds = devToolAvailableIds,
            devToolFavoriteIds = devToolFavoritesStore.favorites.global.toSet(),
            devToolWorkspaceFavoriteIds = devToolFavoritesStore.favorites.workspace[pinnedWorkspaceId].orEmpty().toSet(),
            devToolWorkspaceId = pinnedWorkspaceId,
            devToolWorkspaceName = pinnedWorkspaceName,
            onToggleDevToolFavorite = { id, scope ->
                val ok = devToolFavoritesStore.toggle(id, scope, pinnedWorkspaceId)
                if (!ok) Toast.makeText(context, "Could not save developer-tool favorite.", Toast.LENGTH_SHORT).show()
            },
            onDevToolUnavailableFeedback = { entry ->
                Toast.makeText(context,
                    "${entry.template.substringBefore(' ')} was not found in Klyro. A command definition is not an installed executable.",
                    Toast.LENGTH_LONG).show()
            },
            onInsertDevTool = { entry, argument ->
                val snippet = entry.buildCommand(argument)
                val emulator = session.emulator
                val promptAvailable = session.isRunning() && activeTabId !in finishedTabIds &&
                    emulator != null && !emulator.isAlternateBufferActive &&
                    pendingMultilinePaste == null && nativePasteRequest == null &&
                    tabJobActivity[activeTabId]?.sample?.hasForegroundJob() != true
                if (snippet != null && KlyroDevToolsCatalog.isSafeTemplate(entry.template) &&
                    entry.id in devToolAvailableIds && promptAvailable) {
                    TerminalActionPolicy.insertCommandIfCurrent(activeTabId, currentSessionId(), promptAvailable, snippet) {
                        emulator.insertPinnedCommandWithResult(it)
                    }
                } else {
                    Toast.makeText(context,
                        "Not inserted: command unavailable, invalid, or Bash prompt not ready.",
                        Toast.LENGTH_SHORT).show()
                    false
                }
            },
            onRunDevTool = { entry, argument ->
                val snippet = entry.buildCommand(argument)
                val emulator = session.emulator
                val promptAvailable = session.isRunning() && activeTabId !in finishedTabIds &&
                    emulator != null && !emulator.isAlternateBufferActive &&
                    pendingMultilinePaste == null && nativePasteRequest == null &&
                    tabJobActivity[activeTabId]?.sample?.hasForegroundJob() != true
                if (snippet != null && KlyroDevToolsCatalog.isSafeTemplate(entry.template) &&
                    entry.id in devToolAvailableIds && promptAvailable) {
                    val accepted = TerminalActionPolicy.runCommandIfCurrent(activeTabId, currentSessionId(), promptAvailable, snippet) {
                        emulator.submitPasteWithResult(it)
                    }
                    if (!accepted) Toast.makeText(context, "Command could not be queued. Nothing was executed.", Toast.LENGTH_SHORT).show()
                    accepted
                } else {
                    Toast.makeText(context,
                        "Cannot run: command unavailable, invalid, or terminal not at a ready prompt.",
                        Toast.LENGTH_LONG).show()
                    false
                }
            },
            onImportDevTools = { uri ->
                try {
                    val imported = devToolStore.importManifest(context, uri)
                    devToolRevision += 1
                    Toast.makeText(context, "Imported ${imported.size} developer commands.", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    devToolError = e.message?.take(240) ?: "Import failed; existing commands were not changed."
                    Toast.makeText(context, devToolError, Toast.LENGTH_LONG).show()
                }
            },
            onExportDevTools = { uri ->
                try {
                    devToolStore.exportCustom(context, uri)
                    Toast.makeText(context, "Custom commands exported.", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    devToolError = e.message?.take(240) ?: "Export failed."
                    Toast.makeText(context, devToolError, Toast.LENGTH_LONG).show()
                }
            },
            devToolReadFailed = devToolStore.readFailed,
            devToolErrorMessage = devToolError,
            onRetryDevTools = {
                devToolError = null
                devToolRevision += 1
            },
            onInsert = { snippet ->
                // A curated command is pasted, never submitted with Enter.
                // Full-screen applications retain their own keyboard focus.
                val emulator = session.emulator
                val promptAvailable = session.isRunning() && activeTabId !in finishedTabIds &&
                    emulator != null && !emulator.isAlternateBufferActive &&
                    pendingMultilinePaste == null && nativePasteRequest == null &&
                    tabJobActivity[activeTabId]?.sample?.hasForegroundJob() != true
                if (promptAvailable) {
                    TerminalActionPolicy.insertCommandIfCurrent(activeTabId, currentSessionId(), promptAvailable, snippet) {
                        emulator.insertPinnedCommandWithResult(it)
                    }
                } else {
                    Toast.makeText(context,
                        "Return to the Bash prompt before inserting a command.",
                        Toast.LENGTH_SHORT).show()
                    false
                }
            },
            onDismiss = { showCommandPalette = false }
        )
    }

    if (showEndSessionConfirmation) {
        val targetName = scopedTabs.firstOrNull { it.first == endSessionTargetId }?.second ?: "session"
        KlyroCloseSessionDialog(
            sessionName = targetName,
            sessionRunning = session.isRunning(),
            onDismiss = { endSessionTargetId = null },
            onConfirm = {
                val expected = endSessionTargetId
                endSessionTargetId = null
                if (expected != null && expected == currentSessionId() && scopedTabs.any { it.first == expected }) {
                    onCloseTab(expected)
                } else {
                    Toast.makeText(context, "Session changed; close cancelled", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

}

internal enum class ShortcutState { ACTIVE, HOLD, INACTIVE, DEFAULT }

@Composable
internal fun KlyroTerminalRuntimeWarningBanner(
    onReviewDiagnostics: () -> Unit,
    onDismiss: () -> Unit
) {
    val ui = LocalKlyroColors.current
    val largeText = LocalDensity.current.fontScale >= 1.5f
    Surface(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                testTag = "terminal-runtime-warning"
            },
        color = ui.warningContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.cardCorner),
        border = BorderStroke(1.dp, ui.warningInk.copy(alpha = 0.16f))
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 380.dp || largeText
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KlyroTerminalWarningCopy(Modifier.fillMaxWidth())
                    KlyroTerminalWarningActions(
                        onReviewDiagnostics = onReviewDiagnostics,
                        onDismiss = onDismiss,
                        stacked = largeText,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KlyroTerminalWarningCopy(Modifier.weight(1f))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Dismiss", color = ui.foreground) }
                    KlyroTerminalDiagnosticsButton(
                        onClick = onReviewDiagnostics
                    )
                }
            }
        }
    }
}

@Composable
private fun KlyroTerminalWarningCopy(modifier: Modifier = Modifier) {
    val ui = LocalKlyroColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            "Environment checks need attention",
            color = ui.warningInk,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "One or more shell checks need a closer look.",
            color = ui.warningInk,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun KlyroTerminalWarningActions(
    onReviewDiagnostics: () -> Unit,
    onDismiss: () -> Unit,
    stacked: Boolean,
    modifier: Modifier = Modifier
) {
    if (stacked) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            KlyroTerminalDiagnosticsButton(
                onClick = onReviewDiagnostics,
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
            ) { Text("Dismiss") }
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
            ) { Text("Dismiss") }
            KlyroTerminalDiagnosticsButton(
                onClick = onReviewDiagnostics
            )
        }
    }
}

@Composable
private fun KlyroTerminalDiagnosticsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = LocalKlyroColors.current
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.controlCorner),
        colors = ButtonDefaults.buttonColors(
            containerColor = ui.accent,
            contentColor = ui.onAccent
        )
    ) { Text("Review diagnostics") }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TerminalExtraKey(
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    description: String? = null,
    labelSize: androidx.compose.ui.unit.TextUnit = 11.sp,
    glyph: Int? = null,
    modifier: Modifier = Modifier.width(52.dp),
    darkChrome: Boolean = true,
    longClickDescription: String? = null,
    iconCaption: String? = null,
    tone: KlyroShortcutTone = KlyroShortcutTone.NEUTRAL,
    cautionOnPress: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val tooltipOffset = with(LocalDensity.current) { (-60).dp.roundToPx() }
    val interaction = remember { MutableInteractionSource() }
    val held by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    var activation by remember { mutableStateOf(0) }
    var recentPress by remember { mutableStateOf(false) }
    LaunchedEffect(activation) {
        if (activation == 0) return@LaunchedEffect
        delay(150)
        recentPress = false
    }
    var holdHint by remember { mutableStateOf(false) }
    LaunchedEffect(held, enabled) {
        holdHint = false
        if (held && enabled) {
            delay(400)
            holdHint = true
        }
    }
    val engaged = held || recentPress
    val keyState = when {
        !enabled -> ShortcutState.INACTIVE
        engaged -> ShortcutState.HOLD
        active -> ShortcutState.ACTIVE
        else -> ShortcutState.DEFAULT
    }
    val spokenState = when (keyState) {
        ShortcutState.ACTIVE -> "Active"
        ShortcutState.HOLD -> "Pressed"
        ShortcutState.INACTIVE -> "Unavailable"
        ShortcutState.DEFAULT -> when (tone) {
            KlyroShortcutTone.SELECT -> "Selection available"
            KlyroShortcutTone.PASTE -> "Clipboard available"
            KlyroShortcutTone.NEUTRAL -> "Ready"
        }
    }
    // Only persistent modifier states receive accent; actions remain neutral.
    val restingKeyState = when {
        !enabled -> ShortcutState.INACTIVE
        active -> ShortcutState.ACTIVE
        else -> ShortcutState.DEFAULT
    }
    val visuals = KlyroShortcutTonePolicy.resolve(colors, tone, restingKeyState)
    val flat = LocalTerminalDockFlat.current
    val motion = LocalTerminalDockMotion.current
    val baseKeyBackground = if (flat && (!enabled || !active)) Color.Transparent else visuals.background
    val cautionHeld = cautionOnPress && held && holdHint && enabled
    val stateInk by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            cautionHeld -> colors.warningInk
            !enabled -> colors.muted.copy(alpha = .52f)
            active -> colors.accent
            else -> visuals.ink
        },
        animationSpec = if (motion && !cautionHeld) androidx.compose.animation.core.tween(140)
            else androidx.compose.animation.core.snap(), label = "keyInk"
    )
    val stateBackground by androidx.compose.animation.animateColorAsState(
        targetValue = if (cautionHeld) colors.warningContainer
            else if (enabled && engaged) colors.foreground.copy(alpha = KLYRO_TOUCH_PRESS_ALPHA)
                .compositeOver(baseKeyBackground)
            else baseKeyBackground,
        animationSpec = if (motion && !cautionHeld) androidx.compose.animation.core.tween(140) else androidx.compose.animation.core.snap(),
        label = "keyTone"
    )
    val keyScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (motion && held && enabled) .98f else 1f,
        animationSpec = if (motion && !held) androidx.compose.animation.core.spring(dampingRatio = .82f, stiffness = 750f)
            else androidx.compose.animation.core.snap(), label = "keyPress"
    )
    val stateBorder = if (focused && enabled) BorderStroke(1.dp, colors.accent) else null
    val keyContents: @Composable () -> Unit = {
        if (glyph != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Icon(
                    painter = painterResource(glyph),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = stateInk
                )
                if (iconCaption != null) {
                    Text(iconCaption, fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1, color = stateInk)
                }
            }
        } else {
            Text(label, color = stateInk, fontSize = labelSize, fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    Box(modifier.heightIn(min = KlyroUiMetrics.minTouch), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = KlyroUiMetrics.minTouch)
                .clip(shape)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = description ?: label,
                    onLongClickLabel = longClickDescription,
                    onLongClick = onLongClick,
                    onClick = {
                        // A quick tap must be perceptible even when the press arrives and ends
                        // before the next rendered frame. This is acknowledgment, not success.
                        if (enabled) {
                            recentPress = true
                            activation++
                            onClick()
                        }
                    }
                )
                .semantics {
                    contentDescription = description ?: label
                    stateDescription = spokenState
                }
                .padding(vertical = if (flat) 2.dp else 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = if (flat) 32.dp else 40.dp)
                    .graphicsLayer { scaleX = keyScale; scaleY = keyScale },
                shape = shape, color = stateBackground,
                contentColor = stateInk, border = stateBorder
            ) {
                Box(Modifier.padding(horizontal = 1.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center) {
                    keyContents()
                    if (active && enabled) {
                        Box(Modifier.align(Alignment.BottomCenter).size(width = 10.dp, height = 2.dp)
                            .background(colors.accent, androidx.compose.foundation.shape.RoundedCornerShape(50)))
                    }
                }
            }
        }
    // A brief, visible action hint helps sighted users discover shortcuts.
    // Non-focusable popup does not interrupt the held touch gesture or PTY.
    if (held && enabled && holdHint) {
        Popup(
            alignment = Alignment.TopCenter,
            offset = IntOffset(0, tooltipOffset),
            properties = PopupProperties(focusable = false)
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(
                    KlyroUiMetrics.controlCorner),
                color = colors.sheet,
                contentColor = colors.foreground
            ) {
                Text(longClickDescription ?: description ?: label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 12.sp, maxLines = 2)
            }
        }
    }
    }
}

private fun Modifier.sessionAddCutout(surface: Color) = drawWithContent {
    drawContent()
    // Softly mask just the trailing edge, following the chrome in both themes.
    val width = 12.dp.toPx().coerceAtMost(size.width)
    if (width > 0f) {
        val rtl = layoutDirection == LayoutDirection.Rtl
        val left = if (rtl) 0f else size.width - width
        drawRect(
            brush = Brush.horizontalGradient(
                if (rtl) listOf(surface, Color.Transparent) else listOf(Color.Transparent, surface),
                startX = left, endX = left + width
            ),
            topLeft = Offset(left, 0f),
            size = androidx.compose.ui.geometry.Size(width, size.height)
        )
    }
}

private fun writeToRunningSession(session: TerminalSession, value: String) {
    // Buttons may race PTY exit after the last Compose recomposition.
    if (value.isEmpty() || !session.isRunning() || session.emulator == null) return
    val bytes = value.toByteArray(StandardCharsets.UTF_8)
    session.write(bytes, 0, bytes.size)
}

private fun sendCodePointToRunningSession(session: TerminalSession, codePoint: Int) {
    if (!session.isRunning() || session.emulator == null) return
    session.writeCodePoint(false, codePoint)
}

// This ornament neither consumes gestures nor changes terminal geometry while scrolling.
private fun Modifier.sessionOverflowIndicator(scroll: ScrollState, ink: Color): Modifier = drawBehind {
    val maxValue = scroll.maxValue
    val inset = KlyroUiMetrics.spaceSm.toPx()
    val track = size.width - 2 * inset
    if (maxValue in 1 until Int.MAX_VALUE && track > 0f) {
        val thumb = (track * size.width / (size.width + maxValue))
            .coerceIn(minOf(KlyroUiMetrics.spaceXl.toPx(), track), track)
        val fraction = (scroll.value.toFloat() / maxValue).coerceIn(0f, 1f)
        val position = if (layoutDirection == LayoutDirection.Rtl) 1f - fraction else fraction
        val y = size.height - 1.5.dp.toPx()
        val left = inset + (track - thumb) * position
        drawLine(ink.copy(alpha = 0.62f), Offset(left, y), Offset(left + thumb, y),
            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
internal fun KlyroReturnToLiveButton(tint: Color, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(KlyroUiMetrics.minTouch).testTag("terminal-return-to-live")
    ) {
        Icon(
            painterResource(R.drawable.hugeicons_arrow_down_02),
            contentDescription = stringResource(R.string.terminal_latest_output),
            modifier = Modifier.size(KlyroUiMetrics.glyphSmall),
            tint = tint
        )
    }
}
