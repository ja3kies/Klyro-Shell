package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KlyroAdaptiveTerminalUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun drawerHandleSupportsTapAndSwipeWithoutOpeningTwice() {
        var opens = 0
        ui.setContent { MaterialTheme { KlyroSessionDrawerHandle { opens++ } } }
        val handle = ui.onNodeWithTag("terminal-session-drawer-handle")
        handle.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        ui.runOnIdle { assertEquals(1, opens) }
        handle.performTouchInput { swipeRight(startX = 0f, endX = width.toFloat() - 1f) }
        ui.runOnIdle { assertEquals(2, opens) }
    }

    @Test fun adaptiveDockHasOneRowAndSwipeNeverSendsKey() {
        var taps = 0
        ui.setContent {
            MaterialTheme {
                val pager = rememberPagerState(pageCount = { 6 })
                val scope = rememberCoroutineScope()
                Box(Modifier.width(360.dp)) {
                    KlyroTerminalKeyDock(true, pager.currentPage, false, {},
                        onSelectPage = { scope.launch { pager.scrollToPage(it) } },
                        singleRowKeyCount = 4, pageCount = 6,
                        pageProgress = { pager.currentPage + pager.currentPageOffsetFraction }) {
                        HorizontalPager(pager, modifier = Modifier.fillMaxWidth().height(48.dp)
                            .testTag("adaptive-fixture-pager")) { page ->
                            KlyroTerminalKeyRow(4) {
                                repeat(4) { index ->
                                    TerminalExtraKey("K${page * 4 + index}",
                                        modifier = Modifier.weight(1f), onClick = { taps++ })
                                }
                            }
                        }
                    }
                }
            }
        }
        ui.onNodeWithTag("terminal-dock-adaptive-row").assertHeightIsEqualTo(48.dp)
        ui.onNodeWithTag("adaptive-fixture-pager").performTouchInput { swipeLeft() }
        ui.onNodeWithText("K4").assertIsDisplayed()
        ui.runOnIdle { assertEquals(0, taps) }
        ui.onNodeWithTag("terminal-dock-page-track").performClick()
        ui.onNodeWithText("K8").assertIsDisplayed()
        ui.runOnIdle { assertEquals(0, taps) }
    }
}
