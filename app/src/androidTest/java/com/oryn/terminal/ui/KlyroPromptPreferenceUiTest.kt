package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import com.oryn.terminal.commands.PromptEditorSessions
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KlyroPromptPreferenceUiTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun resetBefore() {
        PromptEditorSessions.setEnabled(context, false)
        PromptEditorSessions.clear(context)
    }

    @After fun resetAfter() {
        PromptEditorSessions.setEnabled(context, false)
        PromptEditorSessions.clear(context)
    }

    @Test fun staysOffUntilExplicitOptInAndAsksBeforeClearingOnlySuggestions() {
        rule.setContent { MaterialTheme { KlyroPromptPreference(motionEnabled = false) } }
        val label = context.getString(R.string.prompt_suggestions_label)
        rule.onNodeWithText(label).assertIsOff().performClick()
        rule.waitUntil(5_000) { PromptEditorSessions.isEnabled(context) }
        rule.onNodeWithText(label).assertIsOn()
        rule.onNodeWithText(context.getString(R.string.prompt_suggestions_clear)).performClick()
        rule.onNodeWithText(context.getString(R.string.prompt_suggestions_clear_help)).assertExists()
        rule.onNodeWithText(context.getString(android.R.string.cancel)).assertExists()
    }
}
