package com.oryn.terminal.ui

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeGreetingCompositionTest {
    @get:Rule val ui = createComposeRule()

    @Test fun greetingAllowsLaunchAndDoesNotReplayOnInternalNavigation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = homeIllustrationPrefs(context)
        prefs.edit().putBoolean("welcomed", true)
            .putLong("last_use", System.currentTimeMillis() - HomeGreetingPolicy.ABSENCE_MS).commit()
        val open = mutableStateOf(true)
        val label = context.getString(R.string.home_welcome_back)
        var launches = 0
        ui.mainClock.autoAdvance = false
        ui.setContent {
            val greeting = rememberHomeGreeting(open.value, true)
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "cyan")) {
                if (open.value) HomeSessionSurface(40.dp, true, greeting) {
                    Button(onClick = { launches++; open.value = false }) { Text("Launch") }
                }
            }
        }
        ui.mainClock.advanceTimeBy(200)
        ui.onNodeWithText(label).assertExists()
        ui.onNodeWithText("Launch").performClick()
        ui.mainClock.advanceTimeBy(100)
        ui.runOnIdle { open.value = true }
        ui.mainClock.advanceTimeBy(100)
        ui.onNodeWithText(label).assertDoesNotExist()
        ui.runOnIdle { assertEquals(1, launches) }
    }
}
