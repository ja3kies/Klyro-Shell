package com.oryn.terminal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance

internal class KlyroMascotPalette(accent: Color, hasError: Boolean = false) {
    // The error owns all folds; the obsidian backing gives both palettes a stable contrast surface.
    private val base = if (hasError) Color(0xFFFF687A) else accent
    private val light = readable(blend(base, Color.White, .24f), Color(0xFF252E3D))
    private val shadow = blend(Color.Black, light, .12f)
    // #4B5B1D is the lightest fill in the prompt panel; its green channel is 91.
    val promptPanel = blend(shadow, light, 91f / 255f)
    val rest = readable(blend(light, Color.White, .42f), promptPanel)
    val greeting = readable(blend(rest, Color.White, .54f), promptPanel)
    val error = readable(Color(0xFFFFB5BA), promptPanel)

    /** Map the source's green channel to accent shades; alpha and fold geometry are untouched. */
    fun bodyMatrix() = ColorMatrix(floatArrayOf(
        0f, light.red - shadow.red, 0f, 0f, shadow.red * 255f,
        0f, light.green - shadow.green, 0f, 0f, shadow.green * 255f,
        0f, light.blue - shadow.blue, 0f, 0f, shadow.blue * 255f,
        0f, 0f, 0f, 1f, 0f
    ))

    private fun readable(color: Color, panel: Color): Color {
        var ink = color
        repeat(32) {
            if ((ink.luminance() + .05f) / (panel.luminance() + .05f) >= 4.5f) return ink
            ink = blend(ink, Color.White, .10f)
        }
        return Color.White
    }

    private fun blend(a: Color, b: Color, fraction: Float) = Color(
        a.red + (b.red - a.red) * fraction,
        a.green + (b.green - a.green) * fraction,
        a.blue + (b.blue - a.blue) * fraction
    )
}
