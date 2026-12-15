package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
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
        ui.onNodeWithContentDescription("Close session").performClick()
        ui.onNodeWithText("Close Finished?").assert(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        )
        ui.onNodeWithText("Clears this session’s retained output. Other sessions stay open.")
            .assertExists()
        ui.onNodeWithText("Keep session").performClick()
        ui.runOnIdle { assertEquals(0, removals) }
        ui.onNodeWithContentDescription("Close session").performClick()
        ui.onNode(hasText("Close session") and !hasContentDescription("Close session"))
            .assertIsDisplayed().performClick()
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

    @Test fun workspaceBulkCloseUsesOneConfirmationAndNeverIncludesNewSessions() {
        val tabs = mutableStateOf(listOf(7L to "Build", 8L to "Logs"))
        val closes = mutableListOf<Pair<String, List<Long>>>()
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(KlyroWorkspaceCatalog.Entry(KlyroWorkspaceCatalog.GENERAL, "General")),
                    selectedId = KlyroWorkspaceCatalog.GENERAL, tabs = tabs.value,
                    finishedTabIds = setOf(8L), tabWorkspaces = emptyMap(), activeTabId = 7L,
                    onSelectProject = {}, onCreateProject = { false },
                    onRenameProject = { _, _ -> false }, onDeleteProject = { false },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = {},
                    onCloseWorkspaceSessions = { workspace, ids -> closes += workspace to ids; true },
                    onDismiss = {}
                )
            }
        }

        ui.onNodeWithContentDescription("Edit session Build").assertDoesNotExist()
        ui.onNodeWithText("Close").performScrollTo().performClick()
        ui.onNodeWithText("Close selected").performScrollTo().assertIsNotEnabled()
        ui.onNodeWithText("Build").performScrollTo().performClick()
        ui.onNodeWithText("1 selected").assertExists()
        ui.onNodeWithText("Select all").performScrollTo().performClick()
        ui.onNodeWithText("Deselect all").performScrollTo().performClick()
        ui.onNodeWithText("0 selected").assertExists()
        ui.onNodeWithText("Select all").performScrollTo().performClick()
        ui.onNodeWithText("Close selected").performScrollTo().performClick()
        ui.onNodeWithText("Close 2 sessions?").assertIsDisplayed()
        ui.onNodeWithText(
            "Running shells and child commands will stop. Retained output from finished sessions will be discarded. Other sessions remain open."
        ).assertExists()
        ui.onNodeWithText("Keep sessions").performClick()
        ui.runOnIdle { assertEquals(emptyList<Pair<String, List<Long>>>(), closes) }
        ui.onNodeWithText("Close selected").performScrollTo().performClick()
        ui.runOnIdle { tabs.value = tabs.value + (9L to "New") }
        ui.onNodeWithText("Close 2 sessions?").assertIsDisplayed()
        ui.onNodeWithText("Confirm close").performClick()
        ui.runOnIdle { assertEquals(listOf(KlyroWorkspaceCatalog.GENERAL to listOf(7L, 8L)), closes) }
        ui.onNodeWithText("Close 2 sessions?").assertDoesNotExist()
    }

    @Test fun workspaceCloseDisablesConfirmationWhenAReviewedSessionDisappears() {
        val tabs = mutableStateOf(listOf(7L to "Build", 8L to "Logs"))
        var closeCalls = 0
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(KlyroWorkspaceCatalog.Entry(KlyroWorkspaceCatalog.GENERAL, "General")),
                    selectedId = KlyroWorkspaceCatalog.GENERAL, tabs = tabs.value,
                    tabWorkspaces = emptyMap(), activeTabId = 7L,
                    onSelectProject = {}, onCreateProject = { false },
                    onRenameProject = { _, _ -> false }, onDeleteProject = { false },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = {},
                    onCloseWorkspaceSessions = { _, _ -> closeCalls++; true }, onDismiss = {}
                )
            }
        }

        ui.onNodeWithText("Close").performScrollTo().performClick()
        ui.onNodeWithText("Select all").performScrollTo().performClick()
        ui.onNodeWithText("Close selected").performScrollTo().performClick()
        ui.runOnIdle { tabs.value = listOf(7L to "Build") }
        ui.onNodeWithText("Confirm close").assertIsNotEnabled()
        ui.onNodeWithText("Keep sessions").performClick()
        ui.runOnIdle { assertEquals(0, closeCalls) }
    }

    @Test fun editModeReordersLocallyUntilDoneAndCancelDiscardsChanges() {
        val reorder = mutableListOf<Pair<String, List<Long>>>()
        ui.setContent {
            MaterialTheme {
                KlyroWorkspaceSheet(
                    entries = listOf(KlyroWorkspaceCatalog.Entry(KlyroWorkspaceCatalog.GENERAL, "General")),
                    selectedId = KlyroWorkspaceCatalog.GENERAL, tabs = listOf(7L to "Build", 8L to "Logs"),
                    tabWorkspaces = emptyMap(), activeTabId = 7L,
                    onSelectProject = {}, onCreateProject = { false },
                    onRenameProject = { _, _ -> false }, onDeleteProject = { false },
                    onAssignCurrentTab = { _, _ -> false }, onSwitchTab = {},
                    onReorderWorkspaceSessions = { workspace, ids -> reorder += workspace to ids; true },
                    onDismiss = {}
                )
            }
        }

        ui.onNodeWithText("Edit").performScrollTo().performClick()
        val actions = ui.onNodeWithContentDescription("Reorder Logs")
            .performScrollTo().fetchSemanticsNode().config[SemanticsActions.CustomActions]
        ui.runOnIdle { check(actions.single { it.label == "Move up" }.action()) }
        ui.runOnIdle { assertEquals(emptyList<Pair<String, List<Long>>>(), reorder) }
        ui.onNodeWithText("Cancel").performScrollTo().performClick()
        ui.onNodeWithText("Edit").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Reorder Logs").performScrollTo().performTouchInput {
            down(center)
            advanceEventTime(700)
            moveTo(center - Offset(0f, height * .92f), delayMillis = 64)
            up()
        }
        ui.onNodeWithText("Done").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(listOf(KlyroWorkspaceCatalog.GENERAL to listOf(8L, 7L)), reorder) }
        ui.onNodeWithContentDescription("Reorder Logs").assertDoesNotExist()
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
