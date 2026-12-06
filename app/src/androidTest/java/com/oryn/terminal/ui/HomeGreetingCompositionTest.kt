package com.oryn.terminal.ui

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeGreetingCompositionTest {
    @get:Rule val ui = createComposeRule()

    @Test fun portraitAndLaunchCoexistAtDoubleFontScale() {
        val mascot = mutableStateOf(true)
        var launches = 0
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, 2f),
                LocalKlyroColors provides KlyroColors.create(false, "cyan")
            ) {
                HomeSessionSurface(100.dp, mascot.value, HomeGreeting.WELCOME) {
                    Button(onClick = { launches++ }) { Text("Launch") }
                }
            }
        }
        ui.onNodeWithTag("home-mascot-avatar")
            .assertIsDisplayed().assertWidthIsEqualTo(96.dp).assertHeightIsEqualTo(96.dp)
        ui.onNodeWithText("@Klyroshell").assertIsDisplayed()
        ui.onNodeWithText("Launch").performClick()
        ui.runOnIdle {
            assertEquals(1, launches)
            mascot.value = false
        }
        ui.onNodeWithText("@Klyroshell").assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-avatar").assertDoesNotExist()
        ui.onNodeWithText("Launch").assertIsDisplayed()
    }

    @Test fun ribbonGreetsOnceAndStaysStillWhenMotionIsOff() {
        val enabled = mutableStateOf(true)
        val greeting = mutableStateOf<HomeGreeting?>(null)
        val hasError = mutableStateOf(false)
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroMotionEnabled provides enabled.value,
                LocalKlyroColors provides KlyroColors.create(false, "cyan")
            ) {
                HomeSessionSurface(100.dp, true, greeting.value, hasError = hasError.value) {}
            }
        }
        ui.onNodeWithTag("home-mascot-resting").assertIsDisplayed()
        ui.runOnIdle { greeting.value = HomeGreeting.WELCOME }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-greeting").assertIsDisplayed()
        ui.mainClock.advanceTimeBy(800)
        ui.onNodeWithTag("home-mascot-greeting").assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-resting").assertIsDisplayed()
        ui.runOnIdle {
            enabled.value = false
            greeting.value = HomeGreeting.RETURN
        }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-greeting").assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-resting").assertIsDisplayed()
        val welcomeBack = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(R.string.home_welcome_back)
        ui.runOnIdle { hasError.value = true }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-error").assertIsDisplayed()
        ui.onNodeWithText(welcomeBack).assertDoesNotExist()
        ui.runOnIdle {
            greeting.value = null
            hasError.value = false
        }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-resting").assertIsDisplayed()
    }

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
