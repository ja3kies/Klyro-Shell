package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import java.io.File
import org.junit.Assert.assertTrue
import kotlin.math.abs
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import org.junit.Rule
import org.junit.Test

/** Verifies the visible More-menu route reaches the same active-session sheet. */
class TerminalSessionManagementRouteUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun pinnedMoreMenuRemainsReachableAfterEightTabsScrollToTheActiveSession() = withTerminal {
        ui.onNodeWithContentDescription("More actions").assertIsDisplayed().performClick()
        ui.onNodeWithText("Manage active session").assertIsDisplayed().performClick()
        ui.onNodeWithText("Rename").assertIsDisplayed()
        ui.onNodeWithText("Close terminal").assertIsDisplayed()
    }

    @Test fun centeredRainlineOpensPaletteAndRestoresSearch() = withTerminal {
        val header = ui.onNodeWithContentDescription("Workspace: General").assertIsDisplayed()
        val root = ui.onRoot()
        val screen = root.fetchSemanticsNode().boundsInRoot
        assertTrue("Workspace selector should be centered", abs(header.fetchSemanticsNode().boundsInRoot.center.x - screen.center.x) <= 1f)
        val image = root.captureToImage().asAndroidBitmap()
        val destination = File(ui.activity.cacheDir, "rainline-terminal.png")
        destination.outputStream().use {
            assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        ui.onNodeWithContentDescription("More actions").performClick()
        ui.onNodeWithText("Command Palette").performClick()
        val field = ui.onNode(hasSetTextAction())
        field.assertIsFocused().performTextInput("pwd")
        ui.onNodeWithText("Welcome guide").performClick()
        ui.onNodeWithText("Commands").performClick()
        field.assertIsFocused().assertTextContains("pwd")
    }

    private fun withTerminal(verify: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = OrynTerminalSessionClient(context, null)
        val viewClient = OrynTerminalViewClient(context)
        val session = TerminalSession("/system/bin/sh", "/", arrayOf("sh"), emptyArray(), 100, client)
        val emulator = TerminalEmulator(session, 80, 24, 100, client)
        TerminalSession::class.java.getDeclaredField("mEmulator")
            .apply { isAccessible = true }.set(session, emulator)
        try {
            ui.setContent {
                MaterialTheme {
                    TerminalPane(
                        session = session, darkChrome = true, themeMode = "dark", accentId = "mint",
                        onAccentIdChange = {}, onThemeModeChange = {}, title = "Build",
                        tabs = (1L..8L).map { it to "Terminal $it" },
                        activeTabId = 8L, outputRevision = 0,
                        launchingBash = false,
                        workspaces = listOf(KlyroWorkspaceCatalog.Entry("general", "General")),
                        selectedWorkspaceId = "general",
                        tabWorkspaces = (1L..8L).associateWith { "general" },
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

            verify()
        } finally {
            ui.runOnUiThread { session.finishIfRunning(); client.dispose() }
        }
    }
}
