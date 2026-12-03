package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oryn.terminal.HomeRecentSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KlyroHomeRecentSessionCardUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun currentSessionCardIsTheSingleAccessibleResumeAction() {
        var resumed = 0
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalKlyroColors provides KlyroColors.create(true, "cyan")
                ) {
                    KlyroHomeRecentSessionCard(
                        HomeRecentSession(7, "Build", "General", finished = true), "~/project"
                    ) { resumed++ }
                }
            }
        }

        val summary = ui.onNodeWithTag("home-current-session-summary").fetchSemanticsNode()
        assertTrue(summary.config.contains(SemanticsActions.OnClick))
        assertEquals("Return to terminal", summary.config[SemanticsActions.OnClick].label)
        assertEquals(Role.Button, summary.config[SemanticsProperties.Role])
        ui.onNodeWithText("Return to terminal").assertExists()
        ui.onNodeWithText("Build").assertExists()
        ui.onNodeWithText("General").assertExists()
        ui.onNodeWithText("~/project").assertExists()
        ui.onNodeWithText("Output retained").assertExists()
        ui.onNodeWithTag("home-current-session-summary").performClick()
        ui.runOnIdle { assertEquals(1, resumed) }
    }
    @Test fun chosenWorkspaceAndRuntimeRootAreNotRepeatedInTheResumeCard() {
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalKlyroColors provides KlyroColors.create(false, "cyan")
                ) {
                    KlyroHomeRecentSessionCard(
                        HomeRecentSession(7, "Build", "General", finished = false),
                        directory = "/",
                        selectedWorkspace = "General"
                    ) {}
                }
            }
        }

        ui.onNodeWithText("Build").assertExists()
        ui.onNodeWithText("Return to terminal").assertExists()
        ui.onNodeWithText("General").assertDoesNotExist()
        ui.onNodeWithText("/").assertDoesNotExist()
    }
}
