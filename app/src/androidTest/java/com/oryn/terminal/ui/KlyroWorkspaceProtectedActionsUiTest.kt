package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import com.oryn.terminal.LocalKlyroMotionEnabled
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class KlyroWorkspaceProtectedActionsUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun editAndDeleteAreDirectAndDeletionRequiresConfirmation() {
        val entries = mutableStateOf(listOf(
            KlyroWorkspaceCatalog.Entry(KlyroWorkspaceCatalog.GENERAL, "General"),
            KlyroWorkspaceCatalog.Entry("fixture", "projects/Oryn")
        ))
        var deleteCalls = 0
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroWorkspaceSheet(
                        entries = entries.value,
                        selectedId = "fixture",
                        tabs = emptyList(),
                        tabWorkspaces = emptyMap(),
                        activeTabId = null,
                        onSelectProject = {},
                        onCreateProject = { false },
                        onRenameProject = { id, name ->
                            entries.value = entries.value.map {
                                if (it.id == id) KlyroWorkspaceCatalog.Entry(id, name) else it
                            }
                            true
                        },
                        onDeleteProject = { id ->
                            deleteCalls++
                            entries.value = entries.value.filterNot { it.id == id }
                            true
                        },
                        onAssignCurrentTab = { _, _ -> false },
                        onSwitchTab = {},
                        onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithContentDescription("Edit General").assertDoesNotExist()
        ui.onNodeWithContentDescription("Delete General").assertDoesNotExist()
        ui.onNodeWithText("Oryn").assertIsDisplayed()
        ui.onNodeWithText("projects/Oryn").assertDoesNotExist()
        ui.onNodeWithContentDescription("Edit Oryn").assertIsDisplayed().performClick()
        ui.onNodeWithText("projects/Oryn").assertIsDisplayed()
        ui.onNode(hasSetTextAction()).performTextReplacement("Renamed")
        ui.onNodeWithText("Save").performClick()
        ui.onNodeWithContentDescription("Delete Renamed").assertIsDisplayed().performClick()
        ui.onNodeWithText("Delete Renamed?").assertIsDisplayed()
        ui.onNodeWithText("Cancel").performClick()
        ui.runOnIdle { assertEquals(0, deleteCalls) }
        ui.onNodeWithContentDescription("Delete Renamed").performClick()
        ui.onNodeWithText("Delete", substring = false).performClick()
        ui.runOnIdle {
            assertEquals(1, deleteCalls)
            assertEquals(listOf(KlyroWorkspaceCatalog.GENERAL), entries.value.map { it.id })
        }
    }

    @Test fun longPressOpensTheSameEditorWithReducedMotionButGeneralCannotBeEdited() {
        var selectCalls = 0
        val hasLongClick = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroColors provides KlyroColors.create(false, "lime"),
                LocalKlyroMotionEnabled provides false
            ) {
                MaterialTheme {
                    KlyroWorkspaceSheet(
                        entries = listOf(
                            KlyroWorkspaceCatalog.Entry(KlyroWorkspaceCatalog.GENERAL, "General"),
                            KlyroWorkspaceCatalog.Entry("fixture", "Project")
                        ),
                        selectedId = KlyroWorkspaceCatalog.GENERAL,
                        tabs = emptyList(),
                        tabWorkspaces = emptyMap(),
                        activeTabId = null,
                        onSelectProject = { selectCalls++ },
                        onCreateProject = { false },
                        onRenameProject = { _, _ -> false },
                        onDeleteProject = { false },
                        onAssignCurrentTab = { _, _ -> false },
                        onSwitchTab = {},
                        onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithText("General").assert(!hasLongClick)
        ui.onNodeWithText("Project").assert(hasLongClick)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        ui.onNodeWithText("Rename workspace").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Cancel").performScrollTo().performClick()
        ui.onNodeWithText("Rename workspace").assertDoesNotExist()
        ui.onNodeWithContentDescription("Edit Project").performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription("Delete Project").performScrollTo().assertIsDisplayed()
        ui.runOnIdle { assertEquals(0, selectCalls) }
    }

    @Test fun movingUsesTheVisibleTabAndReportsRejectedRequests() {
        var requested: Pair<Long, String>? = null
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroWorkspaceSheet(
                        entries = listOf(KlyroWorkspaceCatalog.Entry("fixture", "Project")),
                        selectedId = "fixture",
                        tabs = listOf(7L to "Bash"),
                        tabWorkspaces = mapOf(7L to KlyroWorkspaceCatalog.GENERAL),
                        activeTabId = 7L,
                        onSelectProject = {},
                        onCreateProject = { false },
                        onRenameProject = { _, _ -> false },
                        onDeleteProject = { false },
                        onAssignCurrentTab = { tabId, workspaceId ->
                            requested = tabId to workspaceId
                            false
                        },
                        onSwitchTab = {},
                        onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithText("Move current session here").performScrollTo().performClick()
        ui.onNodeWithText("Session or workspace changed. Try again.").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Current terminal moved to Project.").assertDoesNotExist()
        ui.runOnIdle { assertEquals(7L to "fixture", requested) }
    }

    @Test fun reorderActionsAnnouncePositionAndStopAtBoundaries() {
        var saved: List<Long>? = null
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroColors provides KlyroColors.create(false, "lime"),
                LocalKlyroMotionEnabled provides false
            ) {
                MaterialTheme {
                    KlyroWorkspaceSheet(
                        entries = listOf(KlyroWorkspaceCatalog.Entry("fixture", "Project")),
                        selectedId = "fixture",
                        tabs = listOf(1L to "Bash", 2L to "Fish", 3L to "Zsh"),
                        tabWorkspaces = mapOf(1L to "fixture", 2L to "fixture", 3L to "fixture"),
                        activeTabId = 1L,
                        onSelectProject = {},
                        onCreateProject = { false },
                        onRenameProject = { _, _ -> false },
                        onDeleteProject = { false },
                        onAssignCurrentTab = { _, _ -> false },
                        onSwitchTab = {},
                        onReorderWorkspaceSessions = { _, order -> saved = order; true },
                        onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithText("Edit", substring = false).performScrollTo().performClick()
        val handle = ui.onNodeWithContentDescription("Reorder Bash").performScrollTo()
        handle.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Position 1 of 3"))
        val actions = handle.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move down"), actions.map { it.label })
        ui.runOnIdle { assertTrue(actions.single().action()) }
        handle.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Position 2 of 3"))
        assertEquals(listOf("Move up", "Move down"),
            handle.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label })
        ui.onNodeWithText("Done").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(listOf(2L, 1L, 3L), saved) }
    }

    @Test fun sessionEditRenamesWithoutSwitchingAndLeavesCloseBehindConfirmation() {
        val tabs = mutableStateOf(listOf(1L to "Bash", 2L to "Fish"))
        var switchCalls = 0
        var closeCalls = 0
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroColors provides KlyroColors.create(false, "lime"),
                LocalKlyroMotionEnabled provides false
            ) {
                MaterialTheme {
                    KlyroWorkspaceSheet(
                        entries = listOf(KlyroWorkspaceCatalog.Entry("fixture", "Project")),
                        selectedId = "fixture",
                        tabs = tabs.value,
                        tabWorkspaces = mapOf(1L to "fixture", 2L to "fixture"),
                        activeTabId = 1L,
                        onSelectProject = {},
                        onCreateProject = { false },
                        onRenameProject = { _, _ -> false },
                        onDeleteProject = { false },
                        onAssignCurrentTab = { _, _ -> false },
                        onSwitchTab = { switchCalls++ },
                        onRenameTab = { id, name -> tabs.value = tabs.value.map {
                            if (it.first == id) id to name else it
                        } },
                        onCloseWorkspaceSessions = { _, _ -> closeCalls++; true },
                        onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithContentDescription("Edit session Fish").assertDoesNotExist()
        ui.onNodeWithText("Edit", substring = false).performScrollTo().performClick()
        ui.onNodeWithText("Done", substring = false).assertIsDisplayed()
        ui.onNodeWithContentDescription("Edit session Fish").performScrollTo().performClick()
        ui.onNodeWithText("Rename terminal").assertIsDisplayed()
        ui.onNode(hasSetTextAction()).assertIsFocused().performTextReplacement("Build")
        ui.onNodeWithText("Save", substring = false).performClick()
        ui.onNodeWithContentDescription("Edit session Build").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Done", substring = false).performScrollTo().performClick()
        ui.onNodeWithContentDescription("Edit session Build").assertDoesNotExist()
        ui.onNodeWithText("Close", substring = false).performScrollTo().performClick()
        ui.onNodeWithText("Build", substring = false).performScrollTo().performClick()
        ui.onNodeWithText("Close selected", substring = false).performScrollTo().performClick()
        ui.onNodeWithText("Close 1 session?").assertIsDisplayed()
        ui.onNodeWithText("Keep sessions").performClick()
        ui.runOnIdle {
            assertEquals(0, switchCalls)
            assertEquals(0, closeCalls)
            assertEquals(listOf(1L to "Bash", 2L to "Build"), tabs.value)
        }
    }

    @Test fun bulkCloseCheckboxReportsAllThreeStatesBeforeConfirming() {
        var closed: List<Long>? = null
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroColors provides KlyroColors.create(false, "lime"),
                LocalKlyroMotionEnabled provides false
            ) {
                MaterialTheme {
                    KlyroWorkspaceSheet(
                        entries = listOf(KlyroWorkspaceCatalog.Entry("fixture", "Project")),
                        selectedId = "fixture",
                        tabs = listOf(1L to "Bash", 2L to "Fish"),
                        tabWorkspaces = mapOf(1L to "fixture", 2L to "fixture"),
                        activeTabId = 1L,
                        onSelectProject = {},
                        onCreateProject = { false },
                        onRenameProject = { _, _ -> false },
                        onDeleteProject = { false },
                        onAssignCurrentTab = { _, _ -> false },
                        onSwitchTab = {},
                        onCloseWorkspaceSessions = { _, ids -> closed = ids; true },
                        onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithText("Close", substring = false).performScrollTo().performClick()
        val selectAll = ui.onNodeWithText("Select all", substring = false).performScrollTo()
        selectAll.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        ui.onNodeWithText("Close selected", substring = false).assertIsNotEnabled()
        ui.onNodeWithText("Fish", substring = false).performScrollTo().performClick()
        selectAll.performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
            .performClick()
        ui.onNodeWithText("Deselect all", substring = false)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        ui.onNodeWithText("Close selected", substring = false).performScrollTo().performClick()
        ui.onNodeWithText("Close 2 sessions?").assertIsDisplayed()
        ui.runOnIdle { assertNull(closed) }
        ui.onNodeWithText("Confirm close", substring = false).performClick()
        ui.runOnIdle { assertEquals(listOf(1L, 2L), closed) }
    }
}
