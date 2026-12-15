package com.oryn.terminal.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroAnsiContrastTest {
    private fun color(hex: String) = Color((hex.removePrefix("#").toLong(16) or 0xff000000).toInt())

    @Test fun ansiGreenHasAtLeastSevenToOneAgainstEveryBuiltInCanvas() {
        val accents = KlyroColors.accents + listOf(
            "custom:#FF00FF00", "custom:#FF000000", "custom:#FFFFFFFF", "custom:#FF808080"
        )
        val themes = accents.flatMap { listOf(KlyroColors.create(false, it), KlyroColors.create(true, it)) } +
            listOf("mono-black", "mono-paper", "mono-contrast").map { KlyroColors.monochrome(it) }
        for (theme in themes) {
            val props = KlyroTerminalPalette.properties(theme)
            val bg = color(props.getProperty("background")).luminance()
            for (key in listOf("color2", "color10")) {
                val fg = color(props.getProperty(key)).luminance()
                val contrast = (maxOf(bg, fg) + .05f) / (minOf(bg, fg) + .05f)
                assertTrue("${theme.accentId} dark=${theme.dark} $key: $contrast", contrast >= 7f)
            }
        }
    }

    @Test fun promptDirectoryIsReadableAndDistinctFromTheUserColor() {
        val themes = KlyroColors.accents.flatMap {
            listOf(KlyroColors.create(false, it), KlyroColors.create(true, it))
        } + listOf("mono-black", "mono-paper", "mono-contrast").map { KlyroColors.monochrome(it) }
        for (theme in themes) {
            val props = KlyroTerminalPalette.properties(theme)
            val directory = props.getProperty("color3")
            assertTrue(theme.accentId, directory != props.getProperty("color6"))
            val bg = color(props.getProperty("background")).luminance()
            val fg = color(directory).luminance()
            val contrast = (maxOf(bg, fg) + .05f) / (minOf(bg, fg) + .05f)
            assertTrue("${theme.accentId} dark=${theme.dark}: $contrast", contrast >= 4.5f)
        }
    }
}
