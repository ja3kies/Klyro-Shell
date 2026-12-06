package com.oryn.terminal.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.HomeIllustration
import com.oryn.terminal.KlyroHomePixelCover
import com.oryn.terminal.R
import com.oryn.terminal.homeIllustrationPrefs
import org.junit.Rule
import org.junit.Test

class HomeTiltMazeCompositionTest {
    @get:Rule val ui = createComposeRule()

    @Test fun selectingIllustrationActivatesMazeWithoutAPlayButton() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = homeIllustrationPrefs(ctx)
        val oldKind = prefs.getString("kind", null)
        val visible = mutableStateOf(true)
        val description = ctx.getString(R.string.home_tilt_maze_description)
        try {
            prefs.edit().putString("kind", HomeIllustration.MAYFLY.name).commit()
            ui.setContent {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "cyan")) {
                    KlyroHomePixelCover(180.dp, Color.Black, animate = false, mazeVisible = visible.value)
                }
            }
            ui.onNodeWithContentDescription(description).assertDoesNotExist()
            ui.runOnIdle { prefs.edit().putString("kind", HomeIllustration.TILT_MAZE.name).apply() }
            ui.onNodeWithContentDescription(description).assertExists()
            ui.runOnIdle { visible.value = false }
            ui.onNodeWithContentDescription(description).assertDoesNotExist()
        } finally {
            prefs.edit().putString("kind", oldKind).commit()
        }
    }
}
