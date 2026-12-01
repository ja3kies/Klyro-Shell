package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FinishedSessionUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun sessionSheetCreatesBashDirectlyWithoutAOneChoiceShellPage() {
        var starts = 0
        ui.setContent {
            MaterialTheme {
                KlyroSessionSheet(sessionId = 7, sessionName = "Build", isActive = true,
                    onDismiss = {}, onRename = {}, onNewSession = { starts++ },
                    onActivate = {}, onCloseSession = {})
            }
        }

        ui.onNodeWithText("New Bash terminal").assertExists().performClick()
        ui.runOnIdle { assertEquals(1, starts) }
        ui.onNodeWithText("Choose shell").assertDoesNotExist()
    }

    @Test fun sessionSheetExplainsBashLimitAndDoesNotDispatchWhenAtCapacity() {
        var starts = 0
        ui.setContent {
            MaterialTheme {
                KlyroSessionSheet(sessionId = 7, sessionName = "Build", isActive = true,
                    onDismiss = {}, onRename = {}, onNewSession = { starts++ },
                    canCreateSession = false, onActivate = {}, onCloseSession = {})
            }
        }

        ui.onNodeWithText("New Bash terminal").assertExists().performClick()
        ui.runOnIdle { assertEquals(0, starts) }
        ui.onNodeWithText("Maximum 8 sessions").assertExists()
    }

    @Test fun sessionRenameAccepts32UnicodeCodePointsAndSavesTheWholeName() {
        val name = "x".repeat(31) + "😀"
        var saved: String? = null
        ui.setContent {
            MaterialTheme {
                KlyroRenameSessionDialog(name = "Build", onSave = { saved = it }, onDismiss = {})
            }
        }

        ui.onNode(hasSetTextAction()).performTextInput(name)
        ui.onNode(hasSetTextAction()).assertTextEquals(name)
        ui.onNode(hasSetTextAction()).performTextInput("y")
        ui.onNode(hasSetTextAction()).assertTextEquals(name)
        ui.onNodeWithText("Save").performClick()
        ui.runOnIdle { assertEquals(name, saved) }
    }

    @Test fun renameDoneClosesWhenTrimmedNameHasNoChange() {
        var saved: String? = null
        var dismissed = 0
        ui.setContent {
            MaterialTheme {
                KlyroRenameSessionDialog(name = "Build", onSave = { saved = it },
                    onDismiss = { dismissed++ })
            }
        }

        ui.onNode(hasSetTextAction()).performTextReplacement("Build ")
        ui.onNode(hasSetTextAction()).performImeAction()

        ui.runOnIdle {
            assertEquals(null, saved)
            assertEquals(1, dismissed)
        }
    }

    @Test fun finishedTabRemovalExplainsTranscriptLossAndRequiresConfirmation() {
        var removals = 0
        ui.setContent {
            MaterialTheme {
                KlyroSessionSheet(sessionId = 7, sessionName = "Finished", isActive = true,
                    sessionRunning = false, onDismiss = {}, onRename = {}, onNewSession = {},
                    onActivate = {}, onCloseSession = { removals++ })
            }
        }
        ui.onNodeWithContentDescription("Close terminal").performClick()
        ui.onNodeWithText("This removes the retained output. Its process has already exited. Other sessions remain open.")
            .assertExists()
        ui.onNodeWithText("Keep session").performClick()
        ui.runOnIdle { assertEquals(0, removals) }
        ui.onNodeWithContentDescription("Close terminal").performClick()
        ui.onNodeWithText("Close session").performClick()
        ui.runOnIdle { assertEquals(1, removals) }
    }
}
