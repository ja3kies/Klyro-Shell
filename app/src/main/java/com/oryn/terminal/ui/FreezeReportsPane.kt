package com.oryn.terminal.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import com.oryn.terminal.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.dp
import com.oryn.terminal.diagnostics.FreezeRecorder
import com.oryn.terminal.diagnostics.FreezeEvents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FreezeReportsPane(
    onStabilityTestStarted: () -> Unit = {},
    storeProvider: () -> com.oryn.terminal.diagnostics.FreezeReportStore = FreezeRecorder::repository,
    showHeading: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) }
    var status by remember { mutableStateOf("Loading reports…") }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(revision) {
        FreezeRecorder.event(FreezeEvents.Code.REPORTS)
        try {
            reports = withContext(Dispatchers.IO) {
                val store = storeProvider()
                FreezeRecorder.snapshotStabilityTimeline(store)
                store.list().asReversed().map { it to store.preview(it) }
            }
            status = if (reports.isEmpty()) "No recorded incidents. This does not prove that no freeze occurred." else "Local heuristics are not official Android ANRs. An unfinished report means recovery was not observed."
        } catch (e: Exception) { status = "Unable to load diagnostics (${e.javaClass.simpleName}). Retry." }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null && !busy) scope.launch {
            busy = true
            status = "Exporting ZIP…"
            try {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri, "w")
                        ?: throw java.io.IOException("Destination unavailable")
                    output.use {
                        val store = storeProvider()
                        FreezeRecorder.snapshotStabilityTimeline(store)
                        store.exportZip(it)
                    }
                }
                status = "Diagnostic ZIP exported."
            } catch (e: Exception) { status = "Export failed (${e.javaClass.simpleName}); destination may be incomplete." }
            finally { busy = false }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showHeading) Text("Freeze reports", style = MaterialTheme.typography.titleLarge)
        Text(status, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        FreezeRecorder.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        KlyroSettingsChoiceGrid(columns = 2, selectionGroup = false) {
            KlyroSecondaryButton(onClick = { revision++ }, enabled = !busy, accentAction = false,
                modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)) { Text("Refresh") }
            KlyroSecondaryButton(onClick = { export.launch("klyro-freeze-diagnostics.zip") },
                enabled = !busy && reports.isNotEmpty(), accentAction = false,
                modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)) { Text("Export ZIP") }
        }
        for ((id, body) in reports) {
            FreezeReportCard(id, body, selected == id, busy,
                onToggle = { selected = if (selected == id) null else id },
                onDelete = { deleteTarget = id })
        }
        if (com.oryn.terminal.BuildConfig.DEBUG) FreezeStabilityControls(onStabilityTestStarted)
    }
    deleteTarget?.let { target ->
        val ui = LocalKlyroColors.current
        var deleteError by remember(target) { mutableStateOf<String?>(null) }
        var deleting by remember(target) { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { if (!deleting) deleteTarget = null },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = ui.sheet,
            title = { Text("Delete this diagnostic?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Only this report will be removed. Terminal files and sessions are preserved.")
                    if (deleting) Text("Deleting report…",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    deleteError?.let { KlyroInlineNotice(it, isError = true) }
                }
            },
            confirmButton = { TextButton(enabled = !busy && !deleting, onClick = {
                if (deleting) return@TextButton
                deleting = true
                deleteError = null
                scope.launch {
                    busy = true
                    try {
                        withContext(Dispatchers.IO) { storeProvider().delete(target) }
                        deleteTarget = null
                        revision++
                    } catch (e: Exception) {
                        deleteError = "Delete failed (${e.javaClass.simpleName}). The report is still here; try again."
                    } finally {
                        busy = false
                        deleting = false
                    }
                }
            }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                Text(if (deleting) "Deleting…" else "Delete report", color = ui.danger)
            } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }, enabled = !deleting,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Keep report") } })
    }
}

@Composable
private fun FreezeReportCard(
    id: String, body: String, expanded: Boolean, busy: Boolean,
    onToggle: () -> Unit, onDelete: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val date = remember(id) {
        id.substringBefore('-').toLongOrNull()?.let {
            java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                .format(java.util.Date(it))
        } ?: "Diagnostic report"
    }
    val state = remember(body) {
        val raw = body.lineSequence().firstOrNull { it.startsWith("summary_state=") }?.removePrefix("summary_")
            ?: body.lineSequence().lastOrNull { it.startsWith("state=") }
        when (raw?.substringAfter('=')?.substringBefore(' ')) {
            "UI_RECOVERED" -> "Interface recovered"
            "UI_FREEZE_DETECTED" -> "Freeze recorded · recovery unconfirmed"
            else -> "Recovery unconfirmed"
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    val (focus, restoreFocus) = rememberKlyroMenuFocusReturn()
    fun closeMenu() {
        menuOpen = false
        restoreFocus()
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("freeze-report-$id"),
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(Modifier.padding(KlyroUiMetrics.spaceSm)) {
            Row {
                Box(Modifier.weight(1f)) {
                    KlyroSettingsControl(date, modifier = Modifier.testTag("freeze-details-$id"),
                        summary = state, icon = R.drawable.hugeicons_file_01, expanded = expanded, onClick = onToggle)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = !busy,
                        modifier = Modifier.focusRequester(focus).testTag("freeze-actions-$id")
                            .size(KlyroUiMetrics.minTouch)) {
                        Icon(painterResource(R.drawable.hugeicons_more_vertical),
                            contentDescription = "Actions for report on $date", tint = colors.muted)
                    }
                    KlyroAnchoredMenu("Report actions", menuOpen, ::closeMenu) {
                        KlyroMenuItem("Delete report", R.drawable.hugeicons_trash, destructive = true, enabled = !busy) {
                            closeMenu()
                            onDelete()
                        }
                    }
                }
            }
            if (expanded) Text(body, style = MaterialTheme.typography.bodySmall, color = colors.foreground,
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState())
                    .padding(KlyroUiMetrics.spaceSm))
        }
    }
}

@Composable
internal fun FreezeRecoveryNotice() {
    val notice by FreezeRecorder.notice.collectAsState()
    val requested by FreezeRecorder.openReports.collectAsState()
    val inSettings by FreezeRecorder.settingsVisible.collectAsState()
    if (requested && !inSettings) {
        KlyroModalTheme {
            KlyroSheet(onDismissRequest = { FreezeRecorder.openReports.value = false }) {
                Column(Modifier.fillMaxWidth().heightIn(max = KlyroUiMetrics.sheetContentMax)
                    .verticalScroll(rememberScrollState()).padding(20.dp)) {
                    TextButton(onClick = { FreezeRecorder.openReports.value = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Close diagnostics") }
                    FreezeReportsPane(
                        onStabilityTestStarted = {
                            FreezeRecorder.openReports.value = false
                        }
                    )
                }
            }
        }
    } else notice?.let { id ->
        val ui = LocalKlyroColors.current
        KlyroModalTheme {
            AlertDialog(onDismissRequest = { FreezeRecorder.acknowledgeNotice(id) },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = ui.sheet,
                title = { Text("Klyro stopped responding") },
                text = { Text("Klyro was unresponsive for several seconds, or Android recorded an ANR. A local diagnostic is available. This is not a root-cause determination.") },
                confirmButton = { TextButton(onClick = {
                    FreezeRecorder.acknowledgeNotice(id); FreezeRecorder.openReports.value = true
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("View / Export diagnostic") } },
                dismissButton = { TextButton(onClick = { FreezeRecorder.acknowledgeNotice(id) },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Later") } })
        }
    }
}

/** Compose may provide a themed ContextWrapper rather than MainActivity directly. */
private fun Context.klyroActivityOrNull(): com.oryn.terminal.MainActivity? {
    var current: Context = this
    repeat(16) {
        if (current is com.oryn.terminal.MainActivity) return current
        val wrapped = current as? ContextWrapper ?: return null
        val base = wrapped.baseContext
        if (base === current) return null
        current = base
    }
    return null
}

@Composable
private fun FreezeStabilityControls(onStabilityTestStarted: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var launching by remember { mutableStateOf(false) }
    var blockSeconds by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var strictIo by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { FreezeRecorder.setStrictIo(false) } }
    Row {
        Text("Check UI I/O (debug)")
        Switch(checked = strictIo, onCheckedChange = { strictIo = it; FreezeRecorder.setStrictIo(it) })
    }
    Text("Stability test (diagnostic build)", style = MaterialTheme.typography.titleMedium)
    Text("Creates a separate Bash tab, waits 3 seconds, then prints 1,500 lines. Go Home, open another app, then return. Keep the test tab until you inspect the END marker; close it explicitly when finished. Existing sessions receive no commands.")
    TextButton(onClick = {
        // Guard at touch dispatch too: recomposition can lag behind rapid taps.
        if (launching) return@TextButton
        launching = true
        feedback = "Preparing isolated test…"
        scope.launch {
            try {
                val result = context.klyroActivityOrNull()?.startDiagnosticStress()
                feedback = result?.message ?: "Activity unavailable; test not started."
                if (result?.started == true) onStabilityTestStarted()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                feedback = "Test not started (${error.javaClass.simpleName}); try again."
            } finally { launching = false }
        }
    }, enabled = !launching) {
        Text(if (launching) "Preparing…" else "Start isolated 1,500-line test")
    }
    Text(feedback, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    val hasSessions = com.oryn.terminal.KlyroSessionRuntime.sessions.hasOpenSessions()
    Text("Artificial UI stalls can trigger Android termination. Available only with no open sessions.")
    var durationOpen by remember { mutableStateOf(false) }
    val (durationFocus, restoreDurationFocus) = rememberKlyroMenuFocusReturn()
    fun closeDurationMenu() {
        durationOpen = false
        restoreDurationFocus()
    }
    Box {
        KlyroSettingsControl("Test an artificial stall",
            modifier = Modifier.focusRequester(durationFocus),
            summary = "Choose 6 or 11 seconds",
            expanded = durationOpen, enabled = !hasSessions, onClick = { durationOpen = true })
        KlyroAnchoredMenu("Stall duration", durationOpen, ::closeDurationMenu) {
            listOf(6, 11).forEach { seconds ->
                DropdownMenuItem(text = { Text("$seconds seconds") }, enabled = !hasSessions, onClick = {
                    closeDurationMenu()
                    blockSeconds = seconds
                })
            }
        }
    }
    if (blockSeconds != 0) {
        val ui = LocalKlyroColors.current
        KlyroModalTheme {
            AlertDialog(onDismissRequest = { blockSeconds = 0 },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = ui.sheet,
                title = { Text("Block the interface for $blockSeconds seconds?") },
                text = { Text("This deliberate test may cause Android to terminate Klyro. No sessions may be open. The independent recorder should capture before recovery.") },
                confirmButton = { TextButton(onClick = {
                    val seconds = blockSeconds; blockSeconds = 0
                    if (!com.oryn.terminal.KlyroSessionRuntime.sessions.hasOpenSessions())
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            if (!com.oryn.terminal.KlyroSessionRuntime.sessions.hasOpenSessions() && FreezeRecorder.lifecycle == "RESUMED")
                                android.os.SystemClock.sleep(seconds * 1000L)
                        }, 1500)
                }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    colors = ButtonDefaults.textButtonColors(contentColor = ui.danger)) {
                    Text("Run deliberate test", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                } },
                dismissButton = { TextButton(onClick = { blockSeconds = 0 },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") } })
        }
    }
}
