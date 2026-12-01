package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class KlyroPinnedCommandRunReviewUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private lateinit var store: KlyroPinnedCommandStore

    @Before fun seedRunNowCommand() {
        store = KlyroPinnedCommandStore(ui.activity)
        store.save(listOf(KlyroPinnedCommand("pwd", "Project", "pwd", null, runImmediately = true)))
    }

    @Test fun runNowRequiresReviewAndCancelLeavesCommandUnsent() {
        var executions = 0
        showBar { executions++ }

        ui.onNodeWithTag("pinned-command-pwd").performClick()
        ui.onNodeWithText(
            "Klyro cannot detect text already entered at the Bash prompt. The command may join it and run."
        ).assertExists()
        ui.runOnIdle { assertEquals(0, executions) }
        ui.onNodeWithText("Cancel").performClick()
        ui.runOnIdle { assertEquals(0, executions) }
    }

    @Test fun reviewedRunNowDispatchesOnce() {
        var executions = 0
        showBar { executions++ }

        ui.onNodeWithTag("pinned-command-pwd").performClick()
        ui.onNodeWithText("Run command").performClick()
        ui.runOnIdle { assertEquals(1, executions) }
    }

    @Test fun changingSessionClosesStaleRunReview() {
        var executions = 0
        lateinit var changeSession: (Long) -> Unit
        ui.setContent {
            MaterialTheme {
                val target = remember { mutableLongStateOf(7L) }
                changeSession = { target.longValue = it }
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(true, "cyan")) {
                    KlyroPinnedCommandBar(store, "general", "General", compact = false,
                        canExecute = true, targetSessionId = target.longValue) { executions++ }
                }
            }
        }

        ui.onNodeWithTag("pinned-command-pwd").performClick()
        ui.onNodeWithText("Run command").assertExists()
        ui.runOnIdle { changeSession(8L) }
        ui.onAllNodesWithText("Run command").assertCountEquals(0)
        ui.runOnIdle { assertEquals(0, executions) }
    }

    private fun showBar(onExecute: (KlyroPinnedCommand) -> Unit) {
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(true, "cyan")) {
                    KlyroPinnedCommandBar(store, "general", "General", compact = false,
                        canExecute = true, targetSessionId = 7L, onExecute = onExecute)
                }
            }
        }
    }
}
