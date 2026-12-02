package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.termux.terminal.TerminalSession
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/** Tap the real key while a private Android PTY has an unsubmitted line. */
class TerminalClearLiveUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun clearRearmsOnOutputAndPreservesThePendingLine() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = OrynTerminalSessionClient(context, null)
        val viewClient = OrynTerminalViewClient(context)
        val revision = mutableLongStateOf(0L)
        client.setOutputObserver { revision.longValue++ }
        val marker = File.createTempFile("clear-child-", ".probe", context.cacheDir)
        var launchedPid = -1
        val child = """printf started > "${'$'}KLYRO_FIXTURE_MARKER"
            test -t 0 || { echo NO_TTY; exit 1; }
            echo READY
            read -r first
            seq 240
            echo INPUT
            read -r answer
            echo "received:<${'$'}answer>"
            read -r finish""".trimIndent()
        val session = TerminalSession("/system/bin/sh", context.filesDir.absolutePath, arrayOf("sh", "-c", child),
            arrayOf("PATH=/system/bin", "TERM=xterm-256color", "KLYRO_PTY_STARTUP_PROBE=1", "KLYRO_FIXTURE_MARKER=" + marker.absolutePath), 1000, client)
        fun awaitText(value: String) {
            try {
                ui.waitUntil(10_000) {
                    ui.runOnUiThread { session.emulator?.screen?.transcriptText?.contains(value) == true }
                }
            } catch (timeout: ComposeTimeoutException) {
                // Only this synthetic test shell is ever included in CI evidence.
                val details = ui.runOnUiThread {
                    "pid=${session.pid} exit=${session.exitStatus} read=${session.diagnosticBytesRead} " +
                        "parsed=${session.diagnosticBytesParsed} screen=${session.emulator?.screen?.transcriptText?.takeLast(300)}"
                }
                // Same UID, cwd, shell and environment, without the PTY fork path.
                // This control is evidence only; it cannot satisfy the failed assertion.
                val control = runCatching {
                    val p = ProcessBuilder("/system/bin/sh", "-c", "exit 42")
                        .directory(context.filesDir).apply {
                            environment().clear()
                            environment().putAll(mapOf("PATH" to "/system/bin", "TERM" to "xterm-256color", "KLYRO_PTY_STARTUP_PROBE" to "1",
                                "KLYRO_FIXTURE_MARKER" to marker.absolutePath))
                        }.start()
                    try {
                        if (p.waitFor(3, TimeUnit.SECONDS)) p.exitValue().toString() else "timeout"
                    } finally { p.destroyForcibly() }
                }.getOrElse { it.javaClass.simpleName }
                throw AssertionError("Waiting for '$value': $details launchedPid=$launchedPid " +
                    "shellEntered=${marker.length() > 0} processBuilderControl=$control", timeout)
            }
        }
        try {
            ui.runOnUiThread { session.updateSize(80, 24); launchedPid = session.pid }
            ui.setContent {
                MaterialTheme {
                    TerminalPane(
                        session = session, darkChrome = true, themeMode = "dark", accentId = "mint",
                        onAccentIdChange = {}, onThemeModeChange = {}, title = "Build",
                        tabs = listOf(8L to "Build"),
                        activeTabId = 8L, outputRevision = revision.longValue,
                        launchingBash = false,
                        workspaces = listOf(KlyroWorkspaceCatalog.Entry("general", "General")),
                        selectedWorkspaceId = "general",
                        tabWorkspaces = mapOf(8L to "general"),
                        tabsWithUnreadOutput = emptySet(), finishedTabIds = emptySet(),
                        jobSessions = mapOf(8L to session), lastOutputElapsedMs = emptyMap(),
                        onSelectWorkspace = {}, onCreateWorkspace = { true },
                        onRenameWorkspace = { _, _ -> true }, onDeleteWorkspace = { true },
                        onAssignWorkspace = { _, _ -> }, diagnosticReport = "Fixture", onRecheck = {},
                        currentSessionId = { 8L }, onSelectTab = {}, onRenameTab = { _, _ -> },
                        onCloseTab = {}, onNewTab = {}, onReturnHome = {}, onImportFile = {},
                        onExportFile = {}, onSetupStorage = {}, onImportStorageFolder = {},
                        sessionClient = client, viewClient = viewClient, sessionFailureMessage = null,
                        nativePasteRequest = null, onNativePasteConsumed = {}, onClose = {}
                    )
                }
            }

            val clear = ui.onNodeWithContentDescription("Clear scrollback; preserve current screen and input")
            awaitText("READY")
            clear.assertIsNotEnabled()
            ui.runOnIdle { session.write("start\n") }
            awaitText("INPUT")
            ui.runOnIdle { session.write("partial") }
            awaitText("partial")
            clear.performScrollTo().assertIsEnabled().performClick()
            clear.assertIsNotEnabled()
            ui.runOnIdle {
                assertEquals(0, session.emulator.screen.activeTranscriptRows)
                session.write("-line\n")
            }
            awaitText("received:<partial-line>")
        } finally {
            ui.runOnUiThread { session.finishIfRunning(); client.dispose() }
            marker.delete()
        }
    }
}
