package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KlyroTerminalKeyDockTest {
    @get:Rule val ui = createComposeRule()

    @Test fun collapseRemovesKeysAndPageSelectionRestoresDock() {
        ui.setContent {
            var expanded by remember { mutableStateOf(true) }
            var page by remember { mutableStateOf(0) }
            MaterialTheme {
                KlyroTerminalKeyDock(
                    expanded, page, false,
                    onToggle = { expanded = !expanded },
                    onSelectPage = { page = it; expanded = true }
                ) { Text(if (page == 0) "Fixture key" else "Fixture pin") }
            }
        }
        ui.onNodeWithText("Fixture key").assertExists()
        ui.onNodeWithTag("terminal-dock-toggle").performClick()
        ui.onNodeWithText("Fixture key").assertDoesNotExist()
        ui.onNodeWithContentDescription("Expand terminal keys").assertExists()
        ui.onNodeWithTag("terminal-dock-page-1").performClick()
        ui.onNodeWithText("Fixture pin").assertExists()
        ui.onNodeWithContentDescription("Collapse terminal keys").assertExists()
        ui.onNodeWithTag("terminal-dock-page-0").performClick()
        ui.onNodeWithText("Fixture key").assertExists()
    }
}
