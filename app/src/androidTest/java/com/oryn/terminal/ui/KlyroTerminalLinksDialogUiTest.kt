package com.oryn.terminal.ui

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import com.oryn.terminal.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroTerminalLinksDialogUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @SdkSuppress(minSdkVersion = 29)
    @Test fun exposedLinkCanBeFocusedAndActivatedWithEnter() {
        compose.activityRule.scenario.onActivity { activity -> activity.prepareForegroundInputTest() }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // The modal has its own Android window. Switch out of touch mode and
        // send a real key through the window instead of to a test root.
        instrumentation.setInTouchMode(false)
        try {
            val link = "https://example.test/docs"
            val opened = mutableListOf<String>()
            compose.setContent {
                KlyroTerminalLinksDialog(listOf("https://example.test/other", link), onDismiss = {}) {
                    opened.add(it)
                }
            }
            awaitDialogText(link)
            val destination = compose.onNodeWithText(link).assertIsDisplayed().assertHasClickAction()
            // Nodes can be visible in Compose before the platform transfers key focus.
            // Inspect the app-owned dialog window itself, not the accessibility text cache.
            compose.waitUntil(10_000) {
                compose.runOnIdle {
                    WindowInspector.getGlobalWindowViews().any(::containsFocusedComposeDialog)
                }
            }
            destination.performSemanticsAction(SemanticsActions.RequestFocus)
            destination.assertIsFocused()
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_A)
            compose.runOnIdle { assertEquals(emptyList<String>(), opened) }
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
            compose.runOnIdle { assertEquals(listOf(link), opened) }
        } finally {
            instrumentation.resetInTouchMode()
        }
    }

    private fun containsFocusedComposeDialog(view: View): Boolean {
        if (view is DialogWindowProvider && view.window.decorView.hasWindowFocus()) return true
        return view is ViewGroup && (0 until view.childCount).any { index ->
            containsFocusedComposeDialog(view.getChildAt(index))
        }
    }

    private fun awaitDialogText(label: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    @Test fun emptyListClearlyReportsNoLinks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val shown = mutableStateOf(true)
        var dismissals = 0
        compose.setContent {
            if (shown.value) KlyroTerminalLinksDialog(emptyList(), onDismiss = {
                dismissals++
                shown.value = false
            }) {}
        }
        val emptyLabel = context.getString(R.string.terminal_visible_links_empty)
        awaitDialogText(emptyLabel)
        compose.onNodeWithText(emptyLabel).assertIsDisplayed()
        compose.onNodeWithTag("klyro-modal-sheet").performTouchInput {
            swipe(start = Offset(center.x, 12f), end = Offset(center.x, height + 300f), durationMillis = 350)
        }
        compose.onNodeWithTag("klyro-modal-sheet").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, dismissals) }
    }
}
