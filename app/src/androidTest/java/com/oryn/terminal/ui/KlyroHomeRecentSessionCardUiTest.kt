package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.oryn.terminal.HomeRecentSession
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class KlyroHomeRecentSessionCardUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun activeSessionSummaryIsInformationalNotASecondResumeAction() {
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalKlyroColors provides KlyroColors.create(true, "cyan")
                ) {
                    KlyroHomeRecentSessionCard(
                        HomeRecentSession(7, "Build", "General", finished = true), "~/project"
                    )
                }
            }
        }

        val summary = ui.onNodeWithTag("home-current-session-summary").fetchSemanticsNode()
        assertFalse(summary.config.contains(SemanticsActions.OnClick))
        ui.onNodeWithText("Current session").assertExists()
        ui.onNodeWithText("Build").assertExists()
        ui.onNodeWithText("~/project").assertExists()
        ui.onNodeWithText("Output retained").assertExists()
    }
}
