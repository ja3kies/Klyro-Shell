package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import org.junit.Rule
import org.junit.Test

/** Verifies menu actions and the separate active-session management route. */
class TerminalSessionManagementRouteUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun longPressOnActiveTabOpensItsSessionManagement() = withTerminal {
        ui.onNodeWithContentDescription("Terminal 8, workspace General")
            .assertIsDisplayed().performTouchInput { longClick() }
        ui.onNodeWithText("Rename").assertIsDisplayed()
        ui.onNodeWithText("Close terminal").assertIsDisplayed()
    }

    @Test fun commandPaletteOpensFromTerminalMoreMenu() = withTerminal {
        ui.onNodeWithContentDescription("More actions").assertIsDisplayed().performClick()
        ui.onNodeWithText("Command Palette").assertIsDisplayed().performClick()
        ui.onNodeWithText("Find a shell command").assertIsDisplayed()
    }

    @Test fun activeTabAndPinnedControlsRemainReachableInTheScrolledRail() = withTerminal {
        ui.onNodeWithContentDescription("Terminal 8, workspace General")
            .assertIsDisplayed()
        ui.onNodeWithContentDescription("Maximum 8 terminal sessions")
            .assertIsDisplayed()
        ui.onNodeWithContentDescription("More actions").assertIsDisplayed()
    }

    @Test fun menuNamesTheActiveContextWithoutDuplicatingPasteOrSessionManagement() = withTerminal {
        ui.onNodeWithContentDescription("More actions").performClick()
        ui.onNodeWithTag("terminal-actions-context").assertIsDisplayed()
        ui.onNodeWithText("Paste clipboard").assertDoesNotExist()
        ui.onNodeWithText("Manage active session").assertDoesNotExist()
    }

    @Test fun lastDestinationRemainsReachableWithLargeText() = withTerminal(fontScale = 1.8f) {
        ui.onNodeWithContentDescription("More actions").performClick()
        ui.onNodeWithText("Home").performScrollTo().assertIsDisplayed()
    }

    private fun withTerminal(fontScale: Float = 1f, checkRoute: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = OrynTerminalSessionClient(context, null)
        val viewClient = OrynTerminalViewClient(context)
        val session = TerminalSession("/system/bin/sh", "/", arrayOf("sh"), emptyArray(), 100, client)
        val emulator = TerminalEmulator(session, 80, 24, 100, client)
        TerminalSession::class.java.getDeclaredField("mEmulator")
            .apply { isAccessible = true }.set(session, emulator)
        try {
            ui.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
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
                        onAssignWorkspace = { _, _ -> false }, diagnosticReport = "Fixture", onRecheck = {},
                        currentSessionId = { 8L }, onSelectTab = {}, onRenameTab = { _, _ -> },
                        onCloseTab = {}, onNewTab = {}, onReturnHome = {}, onImportFile = {},
                        onExportFile = {}, onSetupStorage = {}, onImportStorageFolder = {},
                        sessionClient = client, viewClient = viewClient, sessionFailureMessage = null,
                        nativePasteRequest = null, onNativePasteConsumed = {}, onClose = {}
                    )
                    }
                }
            }

            checkRoute()
        } finally {
            client.dispose()
        }
    }
}
