package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.oryn.terminal.plugins.KlyroDevToolArgumentKind
import com.oryn.terminal.plugins.KlyroDevToolEntry
import com.oryn.terminal.plugins.KlyroDevToolExecution
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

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

        ui.onNodeWithTag("devtool-entry-custom-tool").performClick()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("release build")
        ui.onNodeWithText("Continue").performClick()
        ui.onNodeWithTag("devtool-confirm-cancel").performClick()

        // The picker stays open with the argument intact, so the user can
        // review or retry without retyping it.
        ui.onNodeWithTag("devtool-argument-input").assertTextContains("release build")
    }

    @Test fun emptyReadFailureShowsOneWorkingRetryAction() {
        var retries = 0
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = emptySet(),
                        availableOnly = true,
                        readFailed = true,
                        onRetry = { retries++ },
                        onInsertCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onAllNodesWithText("Retry", useUnmergedTree = true).assertCountEquals(1)
        ui.onNodeWithText("Retry").performClick()
        ui.runOnIdle { assertEquals(1, retries) }
    }
}
