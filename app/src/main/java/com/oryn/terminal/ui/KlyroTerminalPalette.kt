package com.oryn.terminal.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.oryn.terminal.plugins.KlyroTerminalPacks
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalSession
import com.termux.terminal.TextStyle
import java.util.Properties

/**
 * Synchronizes the native Termux emulator with Klyro's Compose palette.
 * Custom OSC-set colors are preserved when they differ from prior defaults.
 */
object KlyroTerminalPalette {
    private fun rgb(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

    private fun readableGreen(value: String, background: Color, dark: Boolean): String {
        val color = Color((0xFF000000L or value.drop(1).toLong(16)).toInt())
        val bg = Color(background.toArgb()).luminance()
        val target = if (dark) Color.White else Color.Black
        for (step in 0..20) {
            val adjusted = Color(lerp(color, target, step / 20f).toArgb())
            val ink = adjusted.luminance()
            if ((maxOf(ink, bg) + .05f) / (minOf(ink, bg) + .05f) >= 7f) return rgb(adjusted)
        }
        return rgb(target)
    }

    internal fun canvas(colors: KlyroColors, packId: String?): Color =
        KlyroTerminalPacks.theme(packId)?.let { Color(android.graphics.Color.parseColor(it.background)) }
            ?: colors.terminal

    internal fun properties(colors: KlyroColors, packId: String? = null): Properties {
        val installed = KlyroTerminalPacks.theme(packId)
        if (installed != null) return Properties().apply {
            setProperty("foreground", installed.foreground)
            setProperty("background", installed.background)
            setProperty("cursor", installed.cursor)
            installed.ansi.forEachIndexed { index, color -> setProperty("color$index", color) }
        }
        return defaultProperties(colors)
    }

    private fun defaultProperties(colors: KlyroColors): Properties = Properties().apply {
        // Contrast is a white application with a BLACK terminal. Native ANSI
        // colours must follow the terminal canvas, not the system-bar theme.
        val blackTerminal = colors.accentId == "mono-contrast"
        val terminalIsDark = colors.dark || blackTerminal
        val terminalAccent = rgb(colors.terminalPrompt)
        setProperty("foreground", rgb(colors.terminalInk))
        setProperty("background", rgb(colors.terminal))
        setProperty("cursor", terminalAccent)
        val ansi = if (colors.accentId.startsWith("mono-")) {
            val foreground = if (terminalIsDark) "#FFFFFF" else "#101010"
            val background = if (terminalIsDark) "#000000" else "#FFFFFF"
            val secondary = if (terminalIsDark) "#BFBFBF" else "#555555"
            listOf(
                background, foreground, foreground, secondary,
                secondary, foreground, secondary, foreground,
                secondary, foreground, foreground, secondary,
                secondary, foreground, secondary, foreground
            )
        } else if (colors.dark) listOf(
            "#182528", "#FF6677", "#8FE8AA", "#D3BF71",
            "#84B3EE", "#B6A1F2", "#71CDD8", "#DFEDF0",
            "#87999E", "#FF8A97", "#B5F8C7", "#E6D38B",
            "#ABC9FF", "#D5BEFF", "#96E7E9", "#FFFFFF"
        ) else listOf(
            "#28363D", "#A13D4A", "#105C38", "#91641D",
            "#2F5DA1", "#7553A0", "#14717D", "#34414B",
            "#66757D", "#B64C59", "#176640", "#977323",
            "#3566AC", "#815BA9", "#197B85", "#17262D"
        )
        ansi.forEachIndexed { i, value ->
            val ink = if (i == 2 || i == 10) readableGreen(value, colors.terminal, terminalIsDark) else value
            setProperty("color$i", ink)
        }
        // Bash uses ANSI 36 (palette color6) for the prompt; selected
        // accent remains readable on both light and dark terminal canvases.
        setProperty("color6", terminalAccent)
    }

    fun apply(colors: KlyroColors, sessions: Iterable<TerminalSession> = emptyList(), packId: String? = null) {
        val scheme = TerminalColors.COLOR_SCHEME
        val previous = scheme.mDefaultColors.clone()
        scheme.updateWith(properties(colors, packId))
        val indices = (0..15).toList() + listOf(
            TextStyle.COLOR_INDEX_FOREGROUND,
            TextStyle.COLOR_INDEX_BACKGROUND,
            TextStyle.COLOR_INDEX_CURSOR
        )
        sessions.forEach { session ->
            val current = session.emulator?.mColors?.mCurrentColors ?: return@forEach
            for (index in indices) {
                if (current[index] == previous[index]) {
                    current[index] = scheme.mDefaultColors[index]
                }
            }
        }
    }
}
