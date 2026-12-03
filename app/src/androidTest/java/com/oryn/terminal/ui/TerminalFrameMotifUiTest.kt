package com.oryn.terminal.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TerminalFrameMotifUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun pickerSelectsAndPersistsSnowAndCanRestoreSolid() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("klyro_terminal_frame", Context.MODE_PRIVATE)
        val key = "terminal_frame_motif"
        val previous = prefs.getString(key, null)
        val solid = context.getString(R.string.terminal_frame_solid)
        val snow = context.getString(R.string.terminal_frame_snow)
        fun status(motif: String) = context.getString(R.string.terminal_frame_current, motif)
        prefs.edit().remove(key).commit()
        try {
            ui.setContent { MaterialTheme { TerminalFrameMotifPicker() } }
            ui.onNodeWithText(status(solid)).performClick()
            ui.onNodeWithText(solid).assertIsSelected()
            ui.onNodeWithText(snow).performClick()
            ui.onNodeWithText(status(snow)).performClick()
            ui.onNodeWithText(snow).assertIsSelected()
            ui.runOnIdle { assertEquals("snow", prefs.getString(key, null)) }
            ui.onNodeWithText(solid).performClick()
            ui.onNodeWithText(status(solid)).assertExists()
            ui.runOnIdle { assertEquals("off", prefs.getString(key, null)) }
        } finally {
            prefs.edit().putString(key, previous).commit()
        }
    }
}
