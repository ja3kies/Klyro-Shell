package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.click
import androidx.compose.ui.semantics.SemanticsActions
import com.oryn.terminal.plugins.KlyroDevToolArgumentKind
import com.oryn.terminal.plugins.KlyroDevToolEntry
import com.oryn.terminal.plugins.KlyroDevToolExecution
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse

/** A cancelled confirmation must not consume an argument the user typed. */
class KlyroDevToolsArgumentUiTest {
    @get:Rule val ui = createComposeRule()

    private val entry = KlyroDevToolEntry(
        id = "custom-tool",
        label = "Custom command",
        template = "custom-tool",
        description = "A state-changing command with one argument",
        category = "Custom",
        requiresArgument = true,
        argumentHint = "Value",
        argumentKind = KlyroDevToolArgumentKind.TEXT,
        stateChanging = true,
        execution = KlyroDevToolExecution.CONFIRM_RUN
    )

    @Test fun openingArgumentPickerFocusesInputForImmediateTyping() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithTag("devtool-argument-input").assertIsFocused().performTextInput("release")
        ui.onNodeWithTag("devtool-argument-input").assertTextContains("release")
    }

    @Test fun editingAnArgumentClearsStaleValidationFeedback() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithText("Error: enter a valid argument before continuing.").assertExists()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("release")

        ui.onNodeWithText("Error: enter a valid argument before continuing.").assertDoesNotExist()
    }

    @Test fun cancellingArgumentEntryClearsItsValidationFeedback() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithText("Error: enter a valid argument before continuing.").assertExists()
        ui.onNodeWithText("Cancel").performClick()

        ui.onNodeWithTag("devtool-argument-input").assertIsNotFocused()
        ui.onNodeWithText("Error: enter a valid argument before continuing.").assertDoesNotExist()
    }

    @Test fun fixedChoicePickerUsesOptionsWithoutShowingFreeformInput() {
        val choiceEntry = entry.copy(
            id = "jdk-choice",
            label = "Switch JDK",
            argumentKind = KlyroDevToolArgumentKind.CHOICE,
            argumentChoices = listOf("17", "21")
        )
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(choiceEntry),
                        availableIds = setOf(choiceEntry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onNodeWithText("Switch JDK").performClick()

        ui.onNodeWithText("17").assertExists()
        ui.onNodeWithText("21").assertExists()
        ui.onNodeWithTag("devtool-argument-input").assertDoesNotExist()
        ui.onNodeWithText("17").performClick()
        ui.onNodeWithText("Continue").performClick()
        ui.onNodeWithText("Confirm Switch JDK").assertExists()
    }

    @Test fun cancellingConfirmationKeepsTheTypedArgument() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("release build")
        ui.onNodeWithText("Continue").performClick()
        ui.onNodeWithTag("devtool-confirm-cancel").performClick()

        // The picker stays open with the argument intact, so the user can
        // review or retry without retyping it.
        ui.onNodeWithTag("devtool-argument-input").assertTextContains("release build")
    }

    @Test fun rejectedDispatchKeepsTheTypedArgumentForRetry() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> false },
                        onRunCommand = { _, _ -> false }
                    )
                }
            }
        }

        ui.onNodeWithText("Custom command").performClick()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("release build")
        ui.onNodeWithText("Continue").performClick()
        ui.onNodeWithText("Run command").performClick()

        ui.onNodeWithTag("devtool-argument-input").assertTextContains("release build")
        ui.onNodeWithText("Error: terminal is unavailable or rejected the command. Nothing was executed.")
            .assertExists()
    }

    @Test fun argumentToolAnnouncesTheActionThatWillActuallyHappen() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        val tool = ui.onNodeWithText("Custom command")
        assertEquals("Enter arguments for Custom command",
            tool.fetchSemanticsNode().config[SemanticsActions.OnClick].label)

        tool.performClick()

        ui.onNodeWithTag("devtool-argument-input").assertExists()
        ui.onNodeWithText("Confirm Custom command").assertDoesNotExist()
        assertFalse(tool.fetchSemanticsNode().config.contains(SemanticsActions.OnClick))

        ui.onNodeWithTag("devtool-argument-input").performTextInput("release")
        assertFalse(tool.fetchSemanticsNode().config.contains(SemanticsActions.OnClick))
    }

    @Test fun expandedArgumentRowCannotRunToolWithoutTheContinueButton() {
        val runEntry = entry.copy(
            id = "run-with-argument",
            execution = KlyroDevToolExecution.RUN,
            stateChanging = false
        )
        var dispatches = 0
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(runEntry),
                        availableIds = setOf(runEntry.id),
                        onInsertCommand = { _, _ -> false },
                        onRunCommand = { _, _ -> dispatches++; true }
                    )
                }
            }
        }

        val row = ui.onNodeWithText("Custom command")
        row.performClick()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("release")

        assertFalse(row.fetchSemanticsNode().config.contains(SemanticsActions.OnClick))
        row.performTouchInput { click() }
        ui.runOnIdle { assertEquals(0, dispatches) }
        ui.onNodeWithTag("devtool-argument-submit").performClick()
        ui.runOnIdle { assertEquals(1, dispatches) }
    }

    @Test fun favoriteButtonDoesNotDispatchItsContainingTool() {
        var favorites by mutableStateOf(emptySet<String>())
        var dispatches = 0
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        globalFavoriteIds = favorites,
                        onToggleFavorite = { id, _ -> favorites = favorites + id },
                        onInsertCommand = { _, _ -> dispatches++; true },
                        onRunCommand = { _, _ -> dispatches++; true }
                    )
                }
            }
        }

        ui.onNodeWithContentDescription("Favorite Custom command globally").performClick()

        ui.onNodeWithContentDescription("Remove global favorite Custom command globally").assertExists()
        ui.onNodeWithText("Confirm Custom command").assertDoesNotExist()
        ui.runOnIdle { org.junit.Assert.assertEquals(0, dispatches) }
    }

    @Test fun matchingDeveloperToolDoesNotShowCommandEmptyState() {
        val searchable = entry.copy(
            id = "unique-test-tool",
            label = "Klyro UX Regression QXZ",
            description = "Unique searchable developer tool fixture"
        )
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroCommandPalette(
                        installedPrefix = null,
                        pluginCommands = emptyList(),
                        onInsert = { true },
                        onDismiss = {},
                        devToolEntries = listOf(searchable),
                        devToolAvailableIds = setOf(searchable.id)
                    )
                }
            }
        }

        ui.onNode(hasSetTextAction()).performTextInput("Klyro UX Regression QXZ")

        ui.onNodeWithText("Klyro UX Regression QXZ").assertExists()
        ui.onAllNodesWithText("No matching commands.").assertCountEquals(0)
    }
}
