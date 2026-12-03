package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FinishedSessionUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun finishedTabRemovalExplainsTranscriptLossAndRequiresConfirmation() {
        var removals = 0
        ui.setContent {
            MaterialTheme {
                KlyroSessionSheet(sessionId = 7, sessionName = "Finished", isActive = true,
                    sessionRunning = false, onDismiss = {}, onRename = {}, onNewTerminal = {},
                    onActivate = {}, onCloseSession = { removals++ })
            }
        }
        ui.onNodeWithContentDescription("Close terminal").performClick()
        ui.onNodeWithText("The shell has already exited. Closing removes retained output. Other sessions remain open.")
            .assertExists()
        ui.onNodeWithText("Keep session").performClick()
        ui.runOnIdle { assertEquals(0, removals) }
        ui.onNodeWithContentDescription("Close terminal").performClick()
        ui.onNodeWithText("Close session").performClick()
        ui.runOnIdle { assertEquals(1, removals) }
    }

    @Test fun newTerminalStartsDirectlyFromSessionActions() {
        var creations = 0
        ui.setContent {
            MaterialTheme {
                KlyroSessionSheet(sessionId = 7, sessionName = "Build", isActive = true,
                    onDismiss = {}, onRename = {}, onNewTerminal = { creations++ },
                    onActivate = {}, onCloseSession = {})
            }
        }

        ui.onNodeWithContentDescription("New terminal").performClick()
        ui.runOnIdle { assertEquals(1, creations) }
    }

    @Test fun newTerminalActionIsDisabledAtSessionLimit() {
        ui.setContent {
            MaterialTheme {
                KlyroSessionSheet(sessionId = 7, sessionName = "Build", isActive = true,
                    onDismiss = {}, onRename = {}, onNewTerminal = {}, canCreateSession = false,
                    onActivate = {}, onCloseSession = {})
            }
        }

        ui.onNodeWithContentDescription("New terminal. Maximum 8 sessions")
            .assertIsNotEnabled()
    }

    @Test fun workspaceCloseExplainsFinishedOutputWillBeDiscarded() {
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(KlyroWorkspaceCatalog.Entry("general", "General")),
                    selectedId = "general", tabs = listOf(7L to "Build"),
                    finishedTabIds = setOf(7L), tabWorkspaces = emptyMap(), activeTabId = 7L,
                    onSelectProject = {}, onCreateProject = { true },
                    onRenameProject = { _, _ -> true }, onDeleteProject = { true },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = {}, onCloseTab = {}, onDismiss = {}
                )
            }
        }

        ui.onNodeWithText("Sessions").assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        ui.onNodeWithContentDescription("Close session Build").performClick()
        ui.onNodeWithText(
            "The shell has already exited. Closing removes retained output. Other sessions remain open."
        ).assertExists()
    }

    @Test fun workspaceCloseWarnsWhenShellIsStillRunning() {
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(KlyroWorkspaceCatalog.Entry("general", "General")),
                    selectedId = "general", tabs = listOf(7L to "Build"),
                    tabWorkspaces = emptyMap(), activeTabId = 7L,
                    onSelectProject = {}, onCreateProject = { true },
                    onRenameProject = { _, _ -> true }, onDeleteProject = { true },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = {}, onCloseTab = {}, onDismiss = {}
                )
            }
        }

        ui.onNodeWithContentDescription("Close session Build").performClick()
        ui.onNodeWithText(
            "This stops its shell and any running child commands. Other sessions remain open."
        ).assertExists()
    }

    @Test fun generalSessionControlsTargetTheNamedSessionWithoutSwitchingOrBypassingConfirmation() {
        var switched: Long? = null
        var renamed: Pair<Long, String>? = null
        val closed = mutableListOf<Long>()
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(KlyroWorkspaceCatalog.Entry(KlyroWorkspaceCatalog.GENERAL, "General")),
                    selectedId = KlyroWorkspaceCatalog.GENERAL,
                    tabs = listOf(7L to "Build", 8L to "Logs"),
                    tabWorkspaces = emptyMap(), activeTabId = 7L,
                    onSelectProject = {}, onCreateProject = { false },
                    onRenameProject = { _, _ -> false }, onDeleteProject = { false },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = { switched = it },
                    onRenameTab = { id, name -> renamed = id to name },
                    onCloseTab = { closed += it }, onDismiss = {}
                )
            }
        }

        ui.onNodeWithContentDescription("Edit session Build").performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription("Edit session Logs").performScrollTo().performClick()
        ui.onNodeWithText("Rename terminal").assertIsDisplayed()
        ui.onNode(hasSetTextAction()).performTextReplacement("Archived logs")
        ui.onNodeWithText("Save").performClick()
        ui.runOnIdle {
            assertEquals(8L to "Archived logs", renamed)
            assertEquals(null, switched)
        }
        ui.onNodeWithContentDescription("Close session Build").performScrollTo().performClick()
        ui.onNodeWithText("Close Build?").assertIsDisplayed()
        ui.onNodeWithText("Keep session").performClick()
        ui.runOnIdle { assertEquals(emptyList<Long>(), closed) }
        ui.onNodeWithContentDescription("Close session Logs").performScrollTo().performClick()
        ui.onNodeWithText("Close Logs?").assertIsDisplayed()
        ui.onNodeWithText("Close session").performClick()
        ui.runOnIdle {
            assertEquals(listOf(8L), closed)
            assertEquals(null, switched)
        }
    }

    @Test fun failedWorkspaceDeleteKeepsDialogOpenAndAnnouncesRetryGuidance() {
        var attempts = 0
        var deletionSucceeds = false
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(
                        KlyroWorkspaceCatalog.Entry("general", "General"),
                        KlyroWorkspaceCatalog.Entry("project", "Project")
                    ),
                    selectedId = "general", tabs = emptyList(), tabWorkspaces = emptyMap(),
                    activeTabId = null, onSelectProject = {}, onCreateProject = { true },
                    onRenameProject = { _, _ -> true },
                    onDeleteProject = { attempts++; deletionSucceeds },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = {}, onDismiss = {}
                )
            }
        }

        ui.onNodeWithContentDescription("Delete Project").performClick()
        ui.onNodeWithText("Delete", useUnmergedTree = true).performClick()
        val failure = ui.onNodeWithText(
            "Workspace update failed. Check it is still listed before retrying."
        )
        failure.assertExists()
        assertEquals(LiveRegionMode.Polite,
            failure.fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        ui.runOnIdle { assertEquals(1, attempts) }

        deletionSucceeds = true
        ui.onNodeWithText("Delete", useUnmergedTree = true).performClick()
        ui.onAllNodesWithText("Delete Project?").assertCountEquals(0)
        ui.runOnIdle { assertEquals(2, attempts) }
    }
}
