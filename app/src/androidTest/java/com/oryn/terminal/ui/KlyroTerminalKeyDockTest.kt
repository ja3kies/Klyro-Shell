package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
        ui.onNodeWithTag("terminal-dock-pins").performClick()
        ui.onNodeWithText("Fixture pin").assertExists()
        ui.onNodeWithContentDescription("Collapse terminal keys").assertExists()
        ui.onNodeWithTag("terminal-dock-pins").performClick()
        ui.onNodeWithText("Fixture key").assertExists()
    }

    @Test fun narrowDockKeepsEveryKeyReachableAt48Dp() {
        ui.setContent {
            MaterialTheme {
                Box(Modifier.width(300.dp)) {
                    KlyroTerminalKeyRow(7) {
                        repeat(7) { index ->
                            TerminalExtraKey("K$index", modifier = Modifier.weight(1f),
                                description = "Fixture key $index", onClick = {})
                        }
                    }
                }
            }
        }
        ui.onNodeWithContentDescription("Fixture key 0").assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        ui.onNodeWithContentDescription("Fixture key 6").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
    }

    @Test fun pinsAndOverflowHaveAccessibleTargets() {
        ui.setContent {
            MaterialTheme {
                KlyroTerminalKeyDock(true, 1, false, {}, {}) { Text("Fixture content") }
            }
        }
        ui.onNodeWithTag("terminal-dock-pins").assertIsSelected().assertHeightIsAtLeast(48.dp)
        ui.onNodeWithTag("terminal-dock-more").assertHeightIsAtLeast(48.dp)
        ui.onNodeWithTag("terminal-dock-toggle").assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test fun toolbeltIsCenteredAndNarrowerThanItsContainer() {
        ui.setContent {
            MaterialTheme {
                Box(Modifier.width(390.dp)) {
                    KlyroTerminalKeyDock(true, 0, false, {}, {},
                        moreContent = { dismiss ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Fixture action") }, onClick = dismiss)
                        }) { Text("Fixture content") }
                }
            }
        }
        ui.onNodeWithTag("terminal-key-dock").assertWidthIsEqualTo(350.dp)
        ui.onNodeWithTag("terminal-dock-more").performClick()
        ui.onNodeWithText("Fixture action").performClick()
        ui.onNodeWithText("Fixture action").assertDoesNotExist()
    }
}
