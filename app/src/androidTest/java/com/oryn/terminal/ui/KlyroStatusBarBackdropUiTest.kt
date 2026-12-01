package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.oryn.terminal.KlyroStatusBarBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KlyroStatusBarBackdropUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun backdropPaintsTheStatusInsetWithTheActiveSurfaceColor() {
        ui.activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val surface = Color(0xFF7890AB)
        ui.setContent {
            Box(Modifier.fillMaxSize()) {
                KlyroStatusBarBackdrop(surface, Modifier.testTag("status-backdrop"))
            }
        }

        ui.waitForIdle()
        val pixels = ui.onNodeWithTag("status-backdrop").captureToImage().toPixelMap()
        assertTrue("status bar inset should have visible height", pixels.height > 0)
        assertEquals(surface, pixels[pixels.width / 2, pixels.height / 2])
    }
}
