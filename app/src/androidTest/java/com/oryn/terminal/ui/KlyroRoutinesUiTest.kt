package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KlyroRoutinesUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun routinePreviewRequiresExplicitInsertAndSendsOnlyTheCommandText() {
        val inserted = mutableListOf<String>()
        ui.setContent {
            MaterialTheme {
                KlyroCommandPalette(
                    installedPrefix = null,
                    pluginCommands = emptyList(),
                    onInsert = { inserted.add(it) },
                    onDismiss = {}
                )
            }
        }
        ui.onNodeWithText("Routines").performClick()
        ui.onNodeWithTag("routineList").performScrollToNode(hasTestTag("routine:git-check"))
        ui.onNodeWithTag("routine:git-check").performClick()
        val gitCheck = "git status --short && git diff --check && git diff --stat"
        ui.onNodeWithText(gitCheck).assertExists()
        ui.runOnIdle { assertTrue(inserted.isEmpty()) }
        ui.onNodeWithText("Insert", substring = false).performClick()
        ui.runOnIdle { assertEquals(listOf(gitCheck), inserted) }
    }

    @Test fun argumentsAreReviewedAndDuplicateDoesNotInsert() {
        val inserted = mutableListOf<String>()
        ui.setContent {
            MaterialTheme {
                KlyroCommandPalette(installedPrefix = null, pluginCommands = emptyList(),
                    onInsert = { inserted.add(it) }, onDismiss = {})
            }
        }
        ui.onNodeWithText("Routines").performClick()
        val list = ui.onNodeWithTag("routineList")
        list.performScrollToNode(hasTestTag("routine:git-check"))
        ui.onNodeWithTag("routine:git-check").performClick()
        list.performScrollToNode(hasText("Pass an argument"))
        ui.onNodeWithText("Pass an argument").performClick()
        list.performScrollToNode(hasText("Argument", substring = false))
        ui.onNodeWithText("Argument", substring = false).performTextInput("dir's name")
        val preview = "bash -c 'git status --short && git diff --check && git diff --stat' klyro 'dir'\"'\"'s name'"
        list.performScrollToNode(hasText(preview))
        ui.onNodeWithText(preview).assertExists()
        list.performScrollToNode(hasText("Duplicate routine"))
        ui.onNodeWithText("Duplicate routine").performClick()
        list.performScrollToNode(hasText("Review Git changes copy"))
        ui.onNodeWithText("Review Git changes copy").assertExists()
        ui.runOnIdle { assertTrue(inserted.isEmpty()) }
    }
}
