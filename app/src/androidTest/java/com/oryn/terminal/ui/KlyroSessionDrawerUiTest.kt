package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroSessionDrawerUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun dismissScrimRestoresUnderlyingTerminalInteraction() {
        val open = mutableStateOf(true)
        var terminalTaps = 0
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "cyan")) {
                    Box(Modifier.fillMaxSize()) {
                        Button(onClick = { terminalTaps++ }) { Text("Terminal content") }
                        if (open.value) KlyroSessionDrawer(
                            open = true,
                            tabs = listOf(1L to "shell"),
                            activeTabId = 1L,
                            finishedTabIds = emptySet(),
                            unreadTabIds = emptySet(),
                            onSelectTab = {},
                            onNewTerminal = {},
                            onDismiss = { open.value = false }
                        )
                    }
                }
            }
        }

        ui.onNodeWithContentDescription("Dismiss session drawer").performClick()
        ui.onNodeWithText("Sessions").assertDoesNotExist()
        ui.onNodeWithText("Terminal content").performClick()
        ui.runOnIdle { assertEquals(1, terminalTaps) }
    }

    @Test fun fullDrawerDoesNotOfferAnotherSession() {
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "cyan")) {
                    KlyroSessionDrawer(
                        open = true, tabs = (1L..8L).map { it to "Shell $it" }, activeTabId = 1L,
                        finishedTabIds = emptySet(), unreadTabIds = emptySet(),
                        onSelectTab = {}, onNewTerminal = { error("Session limit bypassed") }, onDismiss = {}
                    )
                }
            }
        }
        ui.onNodeWithText("New terminal").assertIsNotEnabled()
    }

    @Test fun newTerminalActionClosesDrawerOnce() {
        val open = mutableStateOf(true)
        var launches = 0
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "cyan")) {
                    if (open.value) KlyroSessionDrawer(
                        open = true,
                        tabs = emptyList(),
                        activeTabId = null,
                        finishedTabIds = emptySet(),
                        unreadTabIds = emptySet(),
                        onSelectTab = {},
                        onNewTerminal = { launches++ },
                        onDismiss = { open.value = false }
                    )
                }
            }
        }

        ui.onNodeWithText("New terminal").performClick()
        ui.onNodeWithText("Sessions").assertDoesNotExist()
        ui.runOnIdle { assertEquals(1, launches) }
    }
}
