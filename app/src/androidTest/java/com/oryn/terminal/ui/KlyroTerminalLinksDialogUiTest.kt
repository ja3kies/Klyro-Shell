package com.oryn.terminal.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
class KlyroTerminalLinksDialogUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun exposedLinkCanBeFocusedAndActivatedWithEnter() {
        val link = "https://example.test/docs"
        var opened: String? = null
        compose.setContent {
            KlyroTerminalLinksDialog(listOf(link), onDismiss = {}) { opened = it }
        }
        val destination = compose.onNodeWithText(link).assertIsDisplayed().assertHasClickAction()
        destination.performSemanticsAction(SemanticsActions.RequestFocus)
        destination.performKeyInput { pressKey(Key.Enter) }
        compose.runOnIdle { assertEquals(link, opened) }
    }

    @Test fun emptyListClearlyReportsNoLinks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { KlyroTerminalLinksDialog(emptyList(), onDismiss = {}) {} }
        compose.onNodeWithText(context.getString(R.string.terminal_visible_links_empty)).assertIsDisplayed()
    }
}
