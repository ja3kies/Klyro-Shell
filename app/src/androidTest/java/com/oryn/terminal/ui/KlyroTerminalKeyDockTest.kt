package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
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
        ui.onNodeWithTag("terminal-dock-page-track").performClick()
        ui.onNodeWithText("Fixture pin").assertExists()
        ui.onNodeWithContentDescription("Collapse terminal keys").assertExists()
        ui.onNodeWithTag("terminal-dock-page-track").performClick()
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

    @Test fun pageTrackAndKeyboardHaveAccessibleTargets() {
        ui.setContent {
            MaterialTheme {
                KlyroTerminalKeyDock(true, 1, false, {}, {}) { Text("Fixture content") }
            }
        }
        ui.onNodeWithTag("terminal-dock-page-track").assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp).assertContentDescriptionEquals("Show main terminal keys")
        ui.onNodeWithTag("terminal-dock-toggle").assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test fun toolbeltUsesWidthToRemoveSeparateHeader() {
        ui.setContent {
            MaterialTheme {
                Box(Modifier.width(390.dp)) {
                    KlyroTerminalKeyDock(true, 0, false, {}, {}) { Box(Modifier.fillMaxWidth().height(96.dp)) }
                }
            }
        }
        ui.onNodeWithTag("terminal-key-dock").assertWidthIsEqualTo(388.dp).assertHeightIsEqualTo(96.dp)
        ui.onNodeWithTag("terminal-dock-side-rail").assertExists()
        ui.onNodeWithTag("terminal-dock-pins").assertDoesNotExist()
        ui.onNodeWithTag("terminal-dock-more").assertDoesNotExist()
    }

    @Test fun swipeMovesToSecondaryPageWithoutSendingAKey() {
        var taps = 0
        ui.setContent {
            MaterialTheme {
                val pager = rememberPagerState(pageCount = { 2 })
                val scope = rememberCoroutineScope()
                Box(Modifier.width(390.dp)) {
                    KlyroTerminalKeyDock(true, pager.currentPage, false, {},
                        onSelectPage = { page -> scope.launch { pager.scrollToPage(page) } },
                        pageProgress = { pager.currentPage + pager.currentPageOffsetFraction }) {
                        HorizontalPager(pager, modifier = Modifier.fillMaxWidth().height(116.dp)
                            .testTag("fixture-pager"), userScrollEnabled = true) { page ->
                            if (page == 0) {
                                KlyroTerminalKeyRow(7) {
                                    repeat(7) { index ->
                                        TerminalExtraKey("K$index", modifier = Modifier.weight(1f),
                                            onClick = { taps++ })
                                    }
                                }
                            } else Text("Extra keys and pins fixture")
                        }
                    }
                }
            }
        }
        ui.onNodeWithTag("fixture-pager").performTouchInput { swipeLeft() }
        ui.onNodeWithText("Extra keys and pins fixture").assertIsDisplayed()
        ui.onNodeWithTag("terminal-dock-page-track").assertContentDescriptionEquals("Show main terminal keys")
        ui.runOnIdle { assertEquals(0, taps) }
        ui.onNodeWithTag("fixture-pager").performTouchInput { swipeRight() }
        ui.onNodeWithTag("terminal-dock-page-track").assertContentDescriptionEquals("Show extra keys and pinned commands")
        ui.runOnIdle { assertEquals(0, taps) }
    }
}
