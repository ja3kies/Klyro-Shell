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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroSessionDrawerUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private class RecordingHapticFeedback : HapticFeedback {
        val events = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            events += hapticFeedbackType
        }
    }

    @Test fun switchingSessionsUsesTheSoftTick() {
        val open = mutableStateOf(true)
        val haptics = RecordingHapticFeedback()
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalKlyroColors provides KlyroColors.create(false, "cyan"),
                    LocalHapticFeedback provides haptics
                ) {
                    if (open.value) KlyroSessionDrawer(
                        open = true,
                        tabs = listOf(1L to "shell", 2L to "logs"),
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

        ui.onNodeWithText("logs").performClick()
        ui.runOnIdle {
            assertEquals(listOf(HapticFeedbackType.TextHandleMove), haptics.events)
        }
    }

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
