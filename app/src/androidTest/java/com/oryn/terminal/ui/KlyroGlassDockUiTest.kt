package com.oryn.terminal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class KlyroGlassDockUiTest {
    @get:Rule val ui = createComposeRule()

    @Test
    @SdkSuppress(minSdkVersion = 31)
    fun sameAnimatedSceneShowsThroughOptionalGlassButNotOpaqueDock() {
        val glass = mutableStateOf(false)
        val phase = mutableFloatStateOf(0f)
        val colors = KlyroColors.create(false, "orchid")
        val scene = TerminalFrameScene(
            TerminalFrameMotif.CIRCLES, phase, colors.accent, colors.background,
            mutableStateOf<Rect?>(null)
        )
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides colors) {
                Box(
                    Modifier.width(320.dp).height(160.dp).background(colors.background)
                        .onGloballyPositioned(scene::onPositioned).terminalFrameBackdrop(scene),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    KlyroTerminalKeyDock(
                        expanded = false, selectedPage = 0, motionEnabled = false,
                        onToggle = {}, onSelectPage = {}, glassEnabled = glass.value, frameScene = scene
                    ) {}
                }
            }
        }
        fun capture() = ui.onNodeWithTag("terminal-key-dock").captureToImage().toPixelMap()
        fun differingPixels(a: PixelMap, b: PixelMap): Int {
            assertEquals(a.width, b.width)
            assertEquals(a.height, b.height)
            var changed = 0
            // Ignore rounded/surface boundaries and measure the actual material.
            for (y in a.height / 4 until a.height * 3 / 4 step 2)
                for (x in a.width / 4 until a.width * 3 / 4 step 2)
                    if (a[x, y] != b[x, y]) changed++
            return changed
        }
        val opaque = capture()
        ui.runOnIdle { phase.floatValue = 5f }
        assertEquals(0, differingPixels(opaque, capture()))
        ui.runOnIdle { glass.value = true; phase.floatValue = 0f }
        val frosted = capture()
        assertTrue(differingPixels(opaque, frosted) > 10)
        ui.runOnIdle { phase.floatValue = 5f }
        assertTrue("Pattern continues moving through the glass", differingPixels(frosted, capture()) > 10)
        ui.onNodeWithTag("terminal-dock-toggle").assertHasClickAction()
    }
}
