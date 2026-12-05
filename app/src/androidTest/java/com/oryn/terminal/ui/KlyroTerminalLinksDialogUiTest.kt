package com.oryn.terminal.ui

import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroTerminalLinksDialogUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun exposedLinkCanBeFocusedAndActivatedWithEnter() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // The modal has its own Android window. Switch out of touch mode and
        // send a real key through the window instead of to a test root.
        instrumentation.setInTouchMode(false)
        try {
            val link = "https://example.test/docs"
            var opened: String? = null
            compose.setContent {
                KlyroTerminalLinksDialog(listOf(link), onDismiss = {}) { opened = it }
            }
            val destination = compose.onNodeWithText(link).assertIsDisplayed().assertHasClickAction()
            destination.performSemanticsAction(SemanticsActions.RequestFocus)
            destination.assertIsFocused()
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
            compose.runOnIdle { assertEquals(link, opened) }
        } finally {
            instrumentation.resetInTouchMode()
        }
    }

    @Test fun emptyListClearlyReportsNoLinks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { KlyroTerminalLinksDialog(emptyList(), onDismiss = {}) {} }
        compose.onNodeWithText(context.getString(R.string.terminal_visible_links_empty)).assertIsDisplayed()
    }
}
