package com.oryn.terminal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.oryn.terminal.workspace.WorkspaceSessionBatch
import com.oryn.terminal.workspace.WorkspaceSessionFocus
import androidx.compose.runtime.snapshots.Snapshot
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.ui.OrynTerminalViewClient
import com.termux.terminal.TerminalSession

/**
 * Owns independent PTY sessions across Activity recreation.
 * Session callbacks are bound to their originating session, never the selected tab.
 */
class TerminalSessionViewModel : ViewModel(), OrynTerminalSessionClient.Listener {
    data class ShellTab(
        val id: Long,
        val session: TerminalSession,
        val client: OrynTerminalSessionClient,
        val viewClient: OrynTerminalViewClient,
        val title: String = "Bash",
        val customTitle: String? = null,
        val workspaceId: String = KlyroWorkspaceCatalog.GENERAL,
        val exitStatus: Int? = null
    )

    private val tabs = mutableStateListOf<ShellTab>()
    private val unreadActivity = mutableStateMapOf<Long, Boolean>()
    // Native TerminalView draws outside Compose. Notify the smart ALL key when
    // the active terminal transcript changes, including output from child jobs.
    private val outputRevisions = mutableStateMapOf<Long, Long>()
    // Apt/dpkg can deliver thousands of chunks per second. Native TerminalView
    // renders its own emulator state; Compose does not need one state update
    // per chunk. Coalesce bursts into a trailing notification every 120 ms,
    // including the FINAL chunk (so SELECT/OUT cannot remain stale).
    private val outputUiHandler = Handler(Looper.getMainLooper())
    private val publishPendingOutput = OutputUpdateBatch(
        { task -> outputUiHandler.postDelayed(task, 120L) },
        { task -> outputUiHandler.removeCallbacks(task) }
    ) { pending ->
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.BATCH, pending.size.toLong())
        val now = SystemClock.elapsedRealtime()
        pending.forEach { id ->
            if (tabs.any { it.id == id }) {
                outputRevisions[id] = (outputRevisions[id] ?: 0L) + 1L
                lastOutputElapsed[id] = now
                if (activeTabId != id) unreadActivity[id] = true
            }
        }
    }
    private fun queueOutputUpdate(tabId: Long) = publishPendingOutput.mark(tabId)
    // Elapsed timestamps are process-local, never persisted; no terminal text.
    private val lastOutputElapsed = mutableStateMapOf<Long, Long>()
    val lastOutputElapsedMs: Map<Long, Long> get() = lastOutputElapsed.toMap()
    fun outputRevision(tabId: Long?): Long = tabId?.let { outputRevisions[it] } ?: 0L
    val tabsWithUnreadOutput: Set<Long> get() = unreadActivity.keys.toSet()
    val sessions: List<ShellTab> get() = tabs.toList()
    /** Exited PTYs retain their output until the user closes the tab. */
    val finishedTabIds: Set<Long> get() = tabs.filter { it.exitStatus != null }.map { it.id }.toSet()
    private val lastTabByWorkspace = mutableMapOf<String, Long>()
    private var nextId = 1L
    var activeTabId by mutableStateOf<Long?>(null)
        private set

    private val selected: ShellTab? get() = tabs.firstOrNull { it.id == activeTabId }
    val activeSession: TerminalSession? get() = selected?.session
    val sessionClient: OrynTerminalSessionClient? get() = selected?.client
    val viewClient: OrynTerminalViewClient? get() = selected?.viewClient
    val terminalTitle: String get() = selected?.let { displayName(it.id) } ?: "Bash"

    // Stable PTY identifiers never change; user-facing default numbering stays dense.
    fun displayName(id: Long): String? =
        displayTabs.firstOrNull { it.first == id }?.second

    val displayTabs: List<Pair<Long, String>>
        get() = KlyroSessionNames.display(tabs.map { it.id to it.customTitle })

    /** Workspace membership is transient, exactly like its live PTY tab. */
    val tabWorkspaceIds: Map<Long, String>
        get() = tabs.associate { it.id to it.workspaceId }

    fun assignWorkspace(tabId: Long, workspaceId: String): Boolean {
        if (activeTabId != tabId) return false
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index < 0 || workspaceId.isBlank() || tabs[index].workspaceId == workspaceId) return false
        tabs[index] = tabs[index].copy(workspaceId = workspaceId)
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.WORKSPACE, tabId)
        return true
    }

    fun resetWorkspace(workspaceId: String) {
        lastTabByWorkspace.remove(workspaceId)
        tabs.indices.forEach { index ->
            if (tabs[index].workspaceId == workspaceId) {
                tabs[index] = tabs[index].copy(workspaceId = KlyroWorkspaceCatalog.GENERAL)
            }
        }
    }

    var sessionStatus by mutableStateOf("")
        private set
    var sessionFailureMessage by mutableStateOf<String?>(null)
        private set

    data class NativePasteRequest(val tabId: Long, val text: String, val requestId: Long)
    private var nextNativePasteRequestId = 1L
    var pendingNativePaste by mutableStateOf<NativePasteRequest?>(null)
        private set

    /** An old UI acknowledgement must not clear a newer paste from the same tab. */
    fun clearNativePaste(request: NativePasteRequest) {
        if (pendingNativePaste === request) pendingNativePaste = null
    }

    // A newly attached PTY starts only when TerminalView supplies its first size.
    val liveSessionCount: Int get() = tabs.count { it.exitStatus == null }
    fun hasLiveSessions(): Boolean = liveSessionCount > 0
    fun hasOpenSessions(): Boolean = tabs.isNotEmpty()

    /** Process-service hook; no Activity is retained and no terminal text is exposed. */
    private var runningPtyInventoryListener: (() -> Unit)? = null

    fun setRunningPtyInventoryListener(listener: (() -> Unit)?) {
        runningPtyInventoryListener = listener
    }

    private fun notifyRunningPtyInventoryChanged() {
        runningPtyInventoryListener?.invoke()
    }

    /** Include new tabs awaiting their first terminal size; PID is still 0 then. */
    fun runningPtyCount(): Int = tabs.count {
        it.exitStatus == null && (it.session.isRunning() || it.session.getPid() == 0)
    }

    /** Retained failed tabs are inspectable but must not keep a foreground service. */
    fun hasRunningPtys(): Boolean = runningPtyCount() > 0

    fun isSessionActive(id: Long): Boolean =
        activeTabId == id && tabs.any { it.id == id }

    fun listenerFor(tabId: Long): OrynTerminalSessionClient.Listener =
        object : OrynTerminalSessionClient.Listener {
            override fun onOutputActivity() {
                if (tabs.any { it.id == tabId }) queueOutputUpdate(tabId)
            }
            override fun onTitleChanged(title: String?) {
                updateTitle(tabId, title)
            }
            override fun onSessionFinished(session: TerminalSession, exitStatus: Int) {
                finishTab(tabId, session, exitStatus)
            }
            override fun onNativePasteRequiresConfirmation(text: String) {
                if (isSessionActive(tabId) && tabs.any { it.id == tabId && it.exitStatus == null }) {
                    check(nextNativePasteRequestId < Long.MAX_VALUE) { "Native paste request ID space exhausted" }
                    pendingNativePaste = NativePasteRequest(tabId, text, nextNativePasteRequestId++)
                }
            }
            override fun onShellPid(pid: Int) {
                if (pid > 0 && activeTabId == tabId && tabs.any { it.id == tabId && it.exitStatus == null }) {
                    sessionStatus = "Bash session started (PID $pid)."
                }
            }
        }

    fun reserveTabId(): Long {
        check(nextId > 0 && nextId < Long.MAX_VALUE) { "Terminal tab ID space exhausted" }
        return nextId++
    }

    fun attachSession(
        session: TerminalSession,
        client: OrynTerminalSessionClient,
        terminalViewClient: OrynTerminalViewClient,
        tabId: Long = reserveTabId(),
        workspaceId: String = KlyroWorkspaceCatalog.GENERAL,
        foreground: Boolean = true
    ) {
        require(tabs.none { it.id == tabId }) { "Duplicate terminal tab ID" }
        require(tabId > 0 && tabId < Long.MAX_VALUE) { "Terminal tab ID must be positive and reservable" }
        require(tabs.none { it.session === session }) { "Terminal session already attached" }
        nextId = maxOf(nextId, tabId + 1)
        tabs.add(ShellTab(tabId, session, client, terminalViewClient,
            title = "Session $tabId", workspaceId = workspaceId.ifBlank { KlyroWorkspaceCatalog.GENERAL }))
        if (foreground) {
            selectTab(tabId)
            sessionStatus = "Starting private Bash session…"
            sessionFailureMessage = null
        }
        notifyRunningPtyInventoryChanged()
    }

    fun focusWorkspace(workspaceId: String) {
        val members = WorkspaceSessionFocus.visible(tabs.map { it.id }, tabWorkspaceIds, workspaceId)
        val current = activeTabId?.takeIf { it in members }
        changeSelection(WorkspaceSessionFocus.choose(members, current ?: lastTabByWorkspace[workspaceId]))
    }

    fun selectTab(id: Long) {
        if (tabs.any { it.id == id }) changeSelection(id)
    }

    private fun changeSelection(id: Long?) {
        if (activeTabId == id) return
        // Never confirm an old tab's multiline clipboard payload on a new tab.
        pendingNativePaste = null
        selected?.let {
            it.client.attachView(null)
            it.viewClient.attachView(null)
        }
        activeTabId = id
        updateDiagnosticSession()
        if (id != null) {
            selected?.let { lastTabByWorkspace[it.workspaceId] = id }
            unreadActivity.remove(id)
        }
        sessionFailureMessage = selected?.exitStatus?.takeIf { it != 0 }?.let(::exitMessage)
        sessionStatus = if (selected?.exitStatus != null) "Shell finished; output retained for inspection." else ""
    }

    fun renameTab(id: Long, rawName: String): Boolean {
        val name = KlyroWorkspaceCatalog.cleanName(rawName)
        if (name.isBlank()) return false
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0 || tabs[index].customTitle == name) return false
        tabs[index] = tabs[index].copy(customTitle = name)
        return true
    }

    private fun updateDiagnosticSession() {
        com.oryn.terminal.diagnostics.FreezeRecorder.activeSession = activeTabId ?: 0
        com.oryn.terminal.diagnostics.FreezeRecorder.sessionCount = tabs.size
        com.oryn.terminal.diagnostics.FreezeRecorder.terminal = activeSession
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.SESSION, activeTabId ?: 0, tabs.size.toLong())
    }

    fun reorderWorkspaceSessions(workspaceId: String, orderedIds: List<Long>): Boolean {
        val order = WorkspaceSessionBatch.order(tabWorkspaceIds, workspaceId, orderedIds) ?: return false
        val byId = tabs.associateBy { it.id }
        // Keep the slots of other workspaces and avoid intermediate duplicate slots.
        Snapshot.withMutableSnapshot {
            order.forEachIndexed { index, id ->
                if (tabs[index].id != id) tabs[index] = byId.getValue(id)
            }
        }
        return true
    }

    fun closeWorkspaceSessions(workspaceId: String, ids: List<Long>): Boolean {
        if (!WorkspaceSessionBatch.canClose(tabWorkspaceIds, workspaceId, ids)) return false
        closeTabs(ids.toSet())
        return true
    }

    fun closeTab(id: Long) = closeTabs(setOf(id))

    private fun closeTabs(ids: Set<Long>) {
        val closing = tabs.filter { it.id in ids }
        if (closing.isEmpty()) return
        val previousActive = activeTabId
        val activeWorkspace = selected?.workspaceId
        val scope = tabs.filter { it.workspaceId == activeWorkspace }.map { it.id }
        val replacement = WorkspaceSessionBatch.replacement(scope, previousActive, ids)
        lastTabByWorkspace.entries.removeAll { it.value in ids }
        if (pendingNativePaste?.tabId?.let { it in ids } == true) pendingNativePaste = null
        tabs.removeAll { it.id in ids }
        for (entry in closing) {
            unreadActivity.remove(entry.id)
            publishPendingOutput.remove(entry.id)
            outputRevisions.remove(entry.id)
            lastOutputElapsed.remove(entry.id)
            entry.client.dispose()
            entry.viewClient.attachView(null)
            entry.session.finishIfRunning()
        }
        if (previousActive != null && previousActive in ids) {
            activeTabId = null
            sessionFailureMessage = null
            sessionStatus = ""
            replacement?.let(::selectTab)
        }
        updateDiagnosticSession()
        notifyRunningPtyInventoryChanged()
    }

    fun closeSession() {
        activeTabId?.let(::closeTab)
        if (activeTabId == null) sessionStatus = "Bash session closed."
    }

    fun clearSessionFailure() {
        sessionFailureMessage = null
        sessionStatus = ""
    }

    private fun updateTitle(id: Long, title: String?) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index >= 0) {
            val next = TerminalTitlePolicy.safeTitle(title)
            if (tabs[index].title != next) tabs[index] = tabs[index].copy(title = next)
        }
    }

    private fun exitMessage(exitStatus: Int): String =
        "Bash exited unexpectedly (code $exitStatus). Output retained here; inspect or copy it before closing this tab. No automatic retry was run."

    private fun finishTab(id: Long, session: TerminalSession, exitStatus: Int) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val entry = tabs[index]
        if (entry.session !== session || entry.exitStatus != null) return
        val wasActive = activeTabId == id
        // Keep every exited emulator and final screen until explicit close; input stays disabled
        // because TerminalSession.isRunning() now returns false.
        tabs[index] = entry.copy(exitStatus = exitStatus)
        if (pendingNativePaste?.tabId == id) pendingNativePaste = null
        if (!wasActive) unreadActivity[id] = true
        if (wasActive) {
            sessionFailureMessage = if (exitStatus == 0) null else exitMessage(exitStatus)
            sessionStatus = "Shell finished; output retained for inspection."
        }
        notifyRunningPtyInventoryChanged()
    }

    // Legacy interface compatibility; normal sessions use listenerFor(tabId)
    // so each native paste is routed to its owning tab.
    override fun onNativePasteRequiresConfirmation(text: String) {
        // Legacy unscoped callbacks cannot prove which session requested the paste.
        // Production clients always use listenerFor(tabId).
    }

    // Legacy listener compatibility for existing single-session startup.
    override fun onTitleChanged(title: String?) {
        // Never attribute an unscoped OSC title to whichever tab is now active.
    }
    override fun onSessionFinished(session: TerminalSession, exitStatus: Int) {
        tabs.firstOrNull { it.session === session }?.let { finishTab(it.id, session, exitStatus) }
    }
    override fun onShellPid(pid: Int) {
        // Unscoped legacy PID events must not change the active tab's status.
    }

    /** The foreground service, not the Activity, owns the PTY lifetime. */
    fun closeAllSessions() {
        tabs.toList().forEach { closeTab(it.id) }
    }

    override fun onCleared() {
        setRunningPtyInventoryListener(null)
        publishPendingOutput.close()
        super.onCleared()
    }
}
