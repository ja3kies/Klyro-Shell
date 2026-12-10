package com.oryn.terminal.ui

import android.content.ClipboardManager
import android.content.Context
import android.view.View
import android.view.ViewGroup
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
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import org.junit.Rule
import org.junit.Test

/** Verifies menu actions and the separate active-session management route. */
class TerminalSessionManagementRouteUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun longPressOnActiveTabOpensItsSessionManagement() = withTerminal {
        ui.onNodeWithContentDescription("Terminal 8, workspace General")
            .assertIsDisplayed().performTouchInput { longClick() }
        ui.onNodeWithText("Rename").assertIsDisplayed()
        ui.onNodeWithText("Close session").assertIsDisplayed()
    }

    @Test fun headerDoesNotMixWorkspacesButKeepsTheGlobalSessionLimit() =
        withTerminal(workspace = "beta", assignments = (1L..8L).associateWith {
            if (it >= 7) "beta" else "general"
        }) {
            ui.onNodeWithContentDescription("Terminal 8, workspace Beta").assertIsDisplayed()
            ui.onNodeWithContentDescription("Terminal 7, workspace Beta").assertIsDisplayed()
            for (id in 1..6)
                ui.onNodeWithContentDescription("Terminal $id, workspace General").assertDoesNotExist()
            ui.onNodeWithContentDescription("Maximum 8 terminal sessions").assertIsDisplayed()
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

    @Test fun theFirstTwoSessionsShareTheHeaderBeforeOverflow() =
        withTerminal(tabCount = 2, minWidthDp = 360f) {
            fun sessionTop(id: Int) = ui.onNodeWithContentDescription("Terminal $id, workspace General")
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
            assertEquals(sessionTop(1), sessionTop(2), 1f)
            val addTop = ui.onNodeWithContentDescription("New terminal")
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
            assertEquals(addTop, sessionTop(1), 5f)
        }

    @Test fun thirdSessionMovesAllSessionsToOneRailBelowPlus() =
        withTerminal(tabCount = 3, minWidthDp = 360f) {
            fun sessionTop(id: Int) = ui.onNodeWithContentDescription("Terminal $id, workspace General")
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
            val add = ui.onNodeWithContentDescription("New terminal").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            assertEquals(sessionTop(1), sessionTop(2), 1f)
            assertEquals(sessionTop(2), sessionTop(3), 1f)
            assertTrue(sessionTop(1) >= add.bottom)
        }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun selectOpensAndClosesWithShortTranscript() = withTerminal(outputLines = 5) {
        openSelection()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithTag("terminal-selection-page").assertDoesNotExist()
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun selectSurvivesLongTranscriptAndPageChange() = withTerminal(outputLines = 11_500) {
        openSelection()
        ui.onNodeWithText("Older").assertIsDisplayed().performClick()
        ui.onNodeWithText("Newer").assertIsDisplayed().performClick()
        ui.onNodeWithText("Close").performClick()
        openSelection()
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun copySessionCopiesAllRetainedPagesEvenWhenAnOlderPageIsOpen() = withTerminal(outputLines = 11_500) {
        openSelection()
        ui.onNodeWithText("Older").assertIsDisplayed().performClick()
        ui.onNodeWithText("Copy selection or page").assertDoesNotExist()
        ui.onNodeWithText("Copy").assertIsDisplayed().performClick()
        ui.onNodeWithTag("terminal-selection-page").assertDoesNotExist()
        val clipboard = ui.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        ui.runOnIdle {
            val copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
            assertTrue(copied.startsWith("KLYRO_1\n"))
            assertTrue(copied.endsWith("KLYRO_11500"))
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun copyIsDisabledWhenTheRetainedSessionExceedsTheClipboardLimit() = withTerminal(outputLines = 25_000) {
        openSelection()
        ui.onNodeWithText("Copy").assertIsNotEnabled()
        ui.onNodeWithText("This session is too large to copy at once. Touch and hold the text to select and copy part of it.")
            .assertIsDisplayed()
    }

    @Test fun liveOutputRemainsOneTapAwayWithoutStealingHistory() =
        withTerminal(tabCount = 1, minWidthDp = 390f, outputLines = 220) {
            fun terminal(view: View): TerminalView? =
                if (view is TerminalView) view else if (view is ViewGroup)
                    (0 until view.childCount).firstNotNullOfOrNull { terminal(view.getChildAt(it)) }
                else null
            val button = ui.onNodeWithTag("terminal-return-to-live")
            button.assertDoesNotExist()
            val view = ui.runOnIdle { checkNotNull(terminal(ui.activity.window.decorView)) }
            ui.runOnIdle {
                val emulator = view.getCurrentSession().emulator
                emulator.clearScrollCounter()
                check(emulator.screen.activeTranscriptRows > 60)
                view.setTopRow(-25)
                val before = emulator.screen.getSelectedText(0, view.topRow, emulator.mColumns - 1, view.topRow)
                val output = "LATER\r\n".encodeToByteArray()
                emulator.append(output, output.size)
                view.onScreenUpdated()
                assertEquals(-26, view.topRow)
                assertEquals(before, emulator.screen.getSelectedText(0, view.topRow, emulator.mColumns - 1, view.topRow))
            }
            button.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
            ui.runOnIdle { assertEquals(0, view.topRow) }
            button.assertDoesNotExist()
        }

    private fun openSelection() {
        ui.onNodeWithContentDescription("Select terminal output").performClick()
        ui.onNodeWithTag("terminal-selection-page").assertIsDisplayed()
    }

    @Test fun pluginsOpensFromTerminalMoreMenu() {
        var opens = 0
        withTerminal(onOpenPlugins = { opens++ }) {
            ui.onNodeWithContentDescription("More actions").performClick()
            ui.onNodeWithText("Plugins").performScrollTo().assertIsDisplayed().performClick()
            ui.onNodeWithTag("terminal-actions-menu").assertDoesNotExist()
            ui.onNodeWithContentDescription("Terminal 8, workspace General").assertIsDisplayed()
            ui.runOnIdle { assertEquals(1, opens) }
        }
    }

    private fun withTerminal(
        fontScale: Float = 1f, tabCount: Int = 8, minWidthDp: Float = 0f,
        outputLines: Int = 0, onOpenPlugins: (() -> Unit)? = null,
        workspace: String = "general", assignments: Map<Long, String> = emptyMap(), checkRoute: () -> Unit
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = OrynTerminalSessionClient(context, null)
        val viewClient = OrynTerminalViewClient(context)
        val session = TerminalSession("/system/bin/sh", "/", arrayOf("sh"), emptyArray(), 100, client)
        val emulator = TerminalEmulator(session, 80, 24, maxOf(100, outputLines + 24), client)
        if (outputLines > 0) {
            val bytes = buildString {
                repeat(outputLines) { append("KLYRO_").append(it + 1).append("\r\n") }
            }.encodeToByteArray()
            emulator.append(bytes, bytes.size)
        }
        val fixtures = (1L..8L).map { it to "Terminal $it" }.take(tabCount)
        val activeId = fixtures.last().first
        TerminalSession::class.java.getDeclaredField("mEmulator")
            .apply { isAccessible = true }.set(session, emulator)
        try {
            ui.setContent {
                val scale = LocalDensity.current
                val width = ui.activity.resources.displayMetrics.widthPixels
                val forcedDensity = if (minWidthDp > 0f)
                    minOf(scale.density, width / (minWidthDp + 24f)) else scale.density
                CompositionLocalProvider(LocalDensity provides Density(forcedDensity, fontScale)) {
                    MaterialTheme {
                    TerminalPane(
                        session = session, darkChrome = true, themeMode = "dark", accentId = "mint",
                        onAccentIdChange = {}, onThemeModeChange = {}, title = "Build",
                        tabs = fixtures,
                        activeTabId = activeId, outputRevision = 0,
                        launchingBash = false,
                        workspaces = listOf(KlyroWorkspaceCatalog.Entry("general", "General"),
                            KlyroWorkspaceCatalog.Entry("beta", "Beta")),
                        selectedWorkspaceId = workspace,
                        tabWorkspaces = assignments,
                        tabsWithUnreadOutput = emptySet(), finishedTabIds = emptySet(),
                        jobSessions = mapOf(activeId to session), lastOutputElapsedMs = emptyMap(),
                        onSelectWorkspace = {}, onCreateWorkspace = { true },
                        onRenameWorkspace = { _, _ -> true }, onDeleteWorkspace = { true },
                        onAssignWorkspace = { _, _ -> false }, diagnosticReport = "Fixture", onRecheck = {},
                        currentSessionId = { activeId }, onSelectTab = {}, onRenameTab = { _, _ -> },
                        onCloseTab = {}, onNewTab = {}, onReturnHome = {}, onOpenPlugins = onOpenPlugins, onImportFile = { true },
                        onExportFile = { true }, onSetupStorage = { true }, onImportStorageFolder = { true },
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
