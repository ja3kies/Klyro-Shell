package com.oryn.terminal.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TerminalPasteDialogTest {
    @get:Rule val ui = createComposeRule()

    @Test fun switchingSessionsDuringLongPasteReviewCannotWriteToEitherSession() {
        val text = "x".repeat(3100) + "\necho tail"
        val review = TerminalPasteReview(7L, text)
        var currentTab = 7L
        val writes = mutableListOf<String>()
        ui.setContent {
            TerminalPasteDialog(review, onDismiss = {}) {
                review.sendIfCurrent(currentTab, currentTab, true) { writes.add(it) }
            }
        }
        val confirm = ui.onNodeWithText("Paste all 2 lines")
        confirm.assertIsNotEnabled()
        ui.onNodeWithText("Show complete text").performClick()
        ui.onNodeWithText(text).assertExists()
        ui.runOnIdle { currentTab = 8L }
        confirm.performClick()
        ui.runOnIdle { assertEquals(emptyList<String>(), writes) }
    }
}
