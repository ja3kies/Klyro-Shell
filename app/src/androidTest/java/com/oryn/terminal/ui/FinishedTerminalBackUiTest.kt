package com.oryn.terminal.ui

import android.accessibilityservice.AccessibilityService
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Real TerminalPane and Android Back over an isolated emulator; no PTY is launched. */
class FinishedTerminalBackUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun backReturnsHomeWithoutRemovingRetainedOutput() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = OrynTerminalSessionClient(context, null)
        val viewClient = OrynTerminalViewClient(context)
        val session = TerminalSession("/system/bin/sh", "/", arrayOf("sh"), emptyArray(), 100, client)
        val emulator = TerminalEmulator(session, 80, 24, 100, client)
        TerminalSession::class.java.getDeclaredField("mEmulator").apply { isAccessible = true }.set(session, emulator)
        var removals = 0
        val visible = mutableStateOf(true)
        try {
            ui.setContent {
                MaterialTheme {
                    if (!visible.value) Text("Home with retained session") else TerminalPane(
                        session=session, darkChrome=true, themeMode="dark", accentId="mint",
                        onAccentIdChange={}, onThemeModeChange={}, title="Finished",
                        tabs=listOf(7L to "Finished"), activeTabId=7L, outputRevision=0,
                        launchingBash=false,
                        workspaces=listOf(KlyroWorkspaceCatalog.Entry("general","General")),
                        selectedWorkspaceId="general", tabWorkspaces=mapOf(7L to "general"),
                        tabsWithUnreadOutput=emptySet(), finishedTabIds=setOf(7L),
                        jobSessions=mapOf(7L to session), lastOutputElapsedMs=emptyMap(),
                        onSelectWorkspace={}, onCreateWorkspace={true}, onRenameWorkspace={_,_->true},
                        onDeleteWorkspace={ true }, onAssignWorkspace={_,_->}, diagnosticReport="Fixture",
                        onRecheck={}, currentSessionId={7L}, onSelectTab={}, onRenameTab={_,_->},
                        onCloseTab={id -> assertEquals(7L,id);removals++},
                        onNewTab={}, onReturnHome={visible.value=false}, onImportFile={}, onExportFile={},
                        onSetupStorage={}, onImportStorageFolder={}, sessionClient=client,
                        viewClient=viewClient, sessionFailureMessage=null,
                        nativePasteRequest=null, onNativePasteConsumed={}, onClose={})
                }
            }
            ui.runOnIdle {
                androidx.core.view.WindowCompat.getInsetsController(ui.activity.window, ui.activity.window.decorView)
                    .hide(androidx.core.view.WindowInsetsCompat.Type.ime())
            }
            ui.waitUntil(5000) {
                androidx.core.view.ViewCompat.getRootWindowInsets(ui.activity.window.decorView)
                    ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) != true
            }
            InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            ui.waitForIdle()
            ui.onNodeWithText("Home with retained session").assertExists()
            ui.runOnIdle { assertEquals(0,removals) }
        } finally { client.dispose() }
    }
    @Test fun compactToolsStayVisibleWhenSelectedTabScrollsIntoView() = withTerminalFixture { fixture ->
        ui.setContent {
            MaterialTheme {
                fixture.Pane(
                    tabs = (0L..7).map { it to "Terminal tab number ${it + 1}" },
                    modifier = Modifier.size(width = 250.dp, height = 270.dp)
                )
            }
        }
        ui.onNodeWithContentDescription("Terminal tab number 8, workspace General").assertIsDisplayed()
        ui.onNodeWithContentDescription("More actions").assertIsDisplayed().performClick()
        ui.onNodeWithText("Command Palette").assertIsDisplayed()
    }

    @Test fun environmentWarningLinksDirectlyToDiagnostics() = withTerminalFixture { fixture ->
        ui.setContent {
            MaterialTheme {
                fixture.Pane(listOf(7L to "Finished"), runtimeHasWarnings = true)
            }
        }
        ui.onNodeWithText("Review diagnostics").performClick()
        ui.onNodeWithText("Recheck environment").assertExists()
    }

    private fun withTerminalFixture(test: (TerminalFixture) -> Unit) {
        val fixture = TerminalFixture()
        try {
            test(fixture)
        } finally {
            fixture.client.dispose()
        }
    }

    private class TerminalFixture {
        private val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = OrynTerminalSessionClient(context, null)
        private val viewClient = OrynTerminalViewClient(context)
        private val session = TerminalSession("/system/bin/sh", "/", arrayOf("sh"), emptyArray(), 100, client)
        init {
            val emulator = TerminalEmulator(session, 80, 24, 100, client)
            TerminalSession::class.java.getDeclaredField("mEmulator").apply { isAccessible = true }.set(session, emulator)
        }

        @Composable
        fun Pane(
            tabs: List<Pair<Long, String>>,
            modifier: Modifier = Modifier,
            runtimeHasWarnings: Boolean = false,
            onCloseTab: (Long) -> Unit = {}
        ) {
            TerminalPane(
                session = session, darkChrome = true, themeMode = "dark", accentId = "mint",
                onAccentIdChange = {}, onThemeModeChange = {}, title = "Finished",
                tabs = tabs, activeTabId = 7L, outputRevision = 0, launchingBash = false,
                workspaces = listOf(KlyroWorkspaceCatalog.Entry("general", "General")),
                selectedWorkspaceId = "general", tabWorkspaces = mapOf(7L to "general"),
                tabsWithUnreadOutput = emptySet(), finishedTabIds = if (runtimeHasWarnings) emptySet() else setOf(7L),
                jobSessions = mapOf(7L to session), lastOutputElapsedMs = emptyMap(),
                onSelectWorkspace = {}, onCreateWorkspace = { true }, onRenameWorkspace = { _, _ -> true },
                onDeleteWorkspace = { true }, onAssignWorkspace = { _, _ -> }, diagnosticReport = "Fixture",
                onRecheck = {}, currentSessionId = { 7L }, onSelectTab = {}, onRenameTab = { _, _ -> },
                onCloseTab = onCloseTab, onNewTab = {}, onReturnHome = {}, onImportFile = {}, onExportFile = {},
                onSetupStorage = {}, onImportStorageFolder = {}, sessionClient = client,
                viewClient = viewClient, sessionFailureMessage = null,
                nativePasteRequest = null, onNativePasteConsumed = {}, onClose = {},
                runtimeHasWarnings = runtimeHasWarnings, modifier = modifier
            )
        }
    }
}
