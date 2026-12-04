package com.oryn.terminal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.oryn.terminal.ui.KlyroColors
import com.oryn.terminal.ui.LocalKlyroColors
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = 29)
class HomeLineWaveUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun renderedSwellTravelsAcrossTheBanner() {
        val phase = mutableStateOf(0f)
        ui.setContent {
            Box(Modifier.width(220.dp).height(160.dp).testTag("travelling-wave")
                .homeLineWave(Color.Black, Color.White, Color.White, phase))
        }
        fun capture() = ui.onNodeWithTag("travelling-wave").captureToImage().toPixelMap()
        fun inkCenter(frame: PixelMap, position: Float): Float {
            val left = (frame.width * (position - .035f)).toInt()
            val right = (frame.width * (position + .035f)).toInt()
            var ink = 0f
            var moment = 0f
            for (y in 0 until frame.height) for (x in left..right) {
                val weight = frame[x, y].red
                ink += weight
                moment += weight * y
            }
            assertTrue("There should be visible strands at each sample", ink > 0f)
            return moment / ink / frame.height
        }
        val start = capture()
        ui.runOnIdle { phase.value = 180f }
        val next = capture()
        assertTrue(inkCenter(start, .22f) - inkCenter(next, .22f) > .25f)
        assertTrue(inkCenter(next, .72f) - inkCenter(start, .72f) > .25f)
    }

    @Test fun migratedPatternKeepsAReadableStaticWaveInNarrowLightAndDarkCovers() {
        val theme = mutableStateOf(KlyroColors.create(false, "cyan"))
        ui.mainClock.autoAdvance = false
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroColors provides theme.value,
                LocalKlyroMotionEnabled provides false
            ) {
                Box(Modifier.width(180.dp).testTag("line-wave-cover")) {
                    KlyroHomePixelCover(
                        220.dp, theme.value.chrome, animate = true,
                        illustration = HomeIllustrationSettings(HomeIllustration.fromStored("GRADIENT"))
                    )
                }
            }
        }
        fun capture() = ui.onNodeWithTag("line-wave-cover").captureToImage().toPixelMap()
        for (dark in listOf(false, true)) {
            val palette = KlyroColors.create(dark, "cyan")
            ui.runOnIdle { theme.value = palette }
            ui.mainClock.advanceTimeBy(64)
            val still = capture()
            val background = palette.chrome.toArgb()
            val y = (still.height * .45f).toInt()
            val linePixels = (0 until still.width).count { x -> still[x, y].toArgb() != background }
            assertTrue("The wave should be visible but preserve gaps on dark=$dark", linePixels in 5 until still.width / 2)
            for (x in 0 until still.width step 5) {
                assertEquals(background, still[x, 0].toArgb())
                assertEquals(background, still[x, still.height - 1].toArgb())
            }
            ui.mainClock.advanceTimeBy(1800)
            val after = capture()
            for (row in 0 until still.height step 7) for (x in 0 until still.width step 3)
                assertEquals("Reduced motion should hold a frame", still[x, row], after[x, row])
        }
    }
}
