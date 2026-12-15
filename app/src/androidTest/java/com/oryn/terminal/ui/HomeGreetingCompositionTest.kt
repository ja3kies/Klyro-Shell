package com.oryn.terminal.ui

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        ui.onNodeWithTag("home-mascot-resting", useUnmergedTree = true).assertIsDisplayed()
        ui.runOnIdle { greeting.value = HomeGreeting.WELCOME }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-greeting", useUnmergedTree = true).assertIsDisplayed()
        ui.mainClock.advanceTimeBy(800)
        ui.onNodeWithTag("home-mascot-greeting", useUnmergedTree = true).assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-resting", useUnmergedTree = true).assertIsDisplayed()
        ui.runOnIdle {
            enabled.value = false
            greeting.value = HomeGreeting.RETURN
        }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-greeting", useUnmergedTree = true).assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-resting", useUnmergedTree = true).assertIsDisplayed()
        val welcomeBack = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(R.string.home_welcome_back)
        ui.runOnIdle { hasError.value = true }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-error", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText(welcomeBack).assertDoesNotExist()
        ui.runOnIdle {
            greeting.value = null
            hasError.value = false
        }
        ui.mainClock.advanceTimeBy(300)
        ui.onNodeWithTag("home-mascot-resting", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun tappingPortraitReplaysTheSmileWithoutDismissingTheVisibleBubble() {
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroMotionEnabled provides true,
                LocalKlyroColors provides KlyroColors.create(false, "cyan")
            ) {
                HomeSessionSurface(100.dp, true, null) {}
            }
        }
        val avatar = ui.onNodeWithTag("home-mascot-avatar")
        val bubble = ui.onNodeWithTag("home-mascot-bubble")
        val smile = ui.onNodeWithTag("home-mascot-greeting", useUnmergedTree = true)
        bubble.assertDoesNotExist()
        avatar.assertHasClickAction().performTouchInput { click() }
        ui.mainClock.advanceTimeBy(300)
        bubble.assertIsDisplayed()
        smile.assertIsDisplayed()
        ui.mainClock.advanceTimeBy(1300)
        smile.assertDoesNotExist()
        avatar.performClick()
        ui.mainClock.advanceTimeBy(64)
        bubble.assertIsDisplayed()
        smile.assertIsDisplayed()
        ui.mainClock.advanceTimeBy(5700)
        bubble.assertIsDisplayed()
        ui.mainClock.advanceTimeBy(1500)
        bubble.assertDoesNotExist()
        avatar.performClick()
        ui.mainClock.advanceTimeBy(300)
        bubble.assertIsDisplayed()
        smile.assertIsDisplayed()
    }

    @Test fun rapidTapsRunRightReturnFromLeftAndLeaveTheNextGreetingReady() {
        val hasError = mutableStateOf(false)
        val animate = mutableStateOf(true)
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroMotionEnabled provides animate.value,
                LocalKlyroColors provides KlyroColors.create(false, "cyan")
            ) {
                HomeSessionSurface(100.dp, true, null, hasError = hasError.value) {}
            }
        }
        val avatar = ui.onNodeWithTag("home-mascot-avatar")
        val runner = ui.onNodeWithTag("home-mascot-runner", useUnmergedTree = true)
        val bubble = ui.onNodeWithTag("home-mascot-bubble")
        val center = avatar.getUnclippedBoundsInRoot().let { (it.left + it.right) / 2f }
        fun rapidTaps() = avatar.performTouchInput { repeat(4) { click() } }
        fun runnerCenter() = runner.getUnclippedBoundsInRoot().let { (it.left + it.right) / 2f }

        rapidTaps()
        ui.mainClock.advanceTimeBy(620)
        assertTrue(runnerCenter() > center + 40.dp)
        avatar.assertHasNoClickAction()
        bubble.assertDoesNotExist()
        ui.mainClock.advanceTimeBy(530)
        assertTrue(runnerCenter() < center - 40.dp)
        ui.mainClock.advanceTimeBy(920)
        runner.assertDoesNotExist()
        bubble.assertDoesNotExist()
        avatar.assertHasClickAction().performClick()
        ui.mainClock.advanceTimeBy(350)
        ui.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext
            .getString(R.string.home_welcome)).assertIsDisplayed()

        rapidTaps()
        ui.mainClock.advanceTimeBy(300)
        runner.assertExists()
        ui.runOnIdle { hasError.value = true }
        ui.mainClock.advanceTimeBy(300)
        runner.assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-error", useUnmergedTree = true).assertIsDisplayed()
        ui.runOnIdle { hasError.value = false; animate.value = false }
        ui.mainClock.advanceTimeBy(300)
        rapidTaps()
        ui.mainClock.advanceTimeBy(470)
        runner.assertDoesNotExist()
        bubble.assertIsDisplayed()
    }

    @Test fun greetingKeepsTextVisibleForAndroidAccessibilityTimeout() {
        val longerTimeout = object : AccessibilityManager {
            override fun calculateRecommendedTimeoutMillis(
                originalTimeoutMillis: Long,
                containsIcons: Boolean,
                containsText: Boolean,
                containsControls: Boolean
            ): Long {
                assertEquals(7_000L, originalTimeoutMillis)
                assertEquals(true, containsText)
                assertEquals(false, containsControls)
                return 10_000L
            }
        }
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(
                LocalAccessibilityManager provides longerTimeout,
                LocalKlyroMotionEnabled provides false
            ) {
                HomeSessionSurface(100.dp, true, null) {}
            }
        }
        val bubble = ui.onNodeWithTag("home-mascot-bubble")
        ui.onNodeWithTag("home-mascot-avatar").performClick()
        ui.mainClock.advanceTimeBy(8_500)
        bubble.assertIsDisplayed()
        ui.mainClock.advanceTimeBy(2_000)
        bubble.assertDoesNotExist()
        ui.onNodeWithTag("home-mascot-greeting", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun tappingPortraitRespectsReducedMotionAndNeverHidesAnError() {
        val hasError = mutableStateOf(false)
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroMotionEnabled provides false,
                LocalKlyroColors provides KlyroColors.create(false, "cyan")
            ) {
                HomeSessionSurface(100.dp, true, null, hasError = hasError.value) {}
            }
        }
        val avatar = ui.onNodeWithTag("home-mascot-avatar")
        val bubble = ui.onNodeWithTag("home-mascot-bubble")
        avatar.performClick()
        ui.mainClock.advanceTimeBy(100)
        bubble.assertExists()
        ui.onNodeWithTag("home-mascot-greeting", useUnmergedTree = true).assertDoesNotExist()
        ui.runOnIdle { hasError.value = true }
        ui.mainClock.advanceTimeBy(100)
        bubble.assertDoesNotExist()
        avatar.assertHasNoClickAction()
        ui.onNodeWithTag("home-mascot-error", useUnmergedTree = true).assertIsDisplayed()
        ui.runOnIdle { hasError.value = false }
        ui.mainClock.advanceTimeBy(100)
        bubble.assertDoesNotExist()
        avatar.assertHasClickAction()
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
