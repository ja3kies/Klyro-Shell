package com.oryn.terminal.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.filters.SdkSuppress
import com.oryn.terminal.LocalKlyroMotionEnabled
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = 29)
class KlyroWorkProgressUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun delayedMotionRemainsBesideTheNextPhaseAndDoesNotInventProgress() {
        val phase = mutableStateOf("Vérification")
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(LocalKlyroMotionEnabled provides true) {
                KlyroWorkProgress(phase.value)
            }
        }
        val dots = ui.onNodeWithTag("klyro_work_activity")
        ui.mainClock.advanceTimeBy(800)
        dots.assertDoesNotExist()
        ui.runOnIdle { phase.value = "Installation" }
        ui.mainClock.advanceTimeBy(400)
        val before = dots.captureToImage().toPixelMap()
        ui.mainClock.advanceTimeBy(450)
        val after = dots.captureToImage().toPixelMap()
        assertTrue("The dot pulse should change the drawn pixels", different(before, after))
        ui.onNodeWithText("Installation").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate
        ))
    }

    @Test fun reducedMotionKeepsTheGlyphStaticAndMeasuredProgressSeparate() {
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(LocalKlyroMotionEnabled provides false) {
                KlyroWorkProgress("Téléchargement", fraction = .4f)
            }
        }
        ui.mainClock.advanceTimeBy(1_200)
        val dots = ui.onNodeWithTag("klyro_work_activity")
        val before = dots.captureToImage().toPixelMap()
        ui.mainClock.advanceTimeBy(450)
        val after = dots.captureToImage().toPixelMap()
        assertFalse("Reduced motion should hold a single frame", different(before, after))
        ui.onNode(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(.4f, 0f..1f)
        )).assertExists()
    }

    private fun different(first: PixelMap, second: PixelMap): Boolean =
        (0 until first.height).any { y -> (0 until first.width).any { x -> first[x, y] != second[x, y] } }
}
