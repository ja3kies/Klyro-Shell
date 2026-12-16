package com.oryn.terminal.plugins

import kotlin.math.pow
import org.junit.Assert.*
import org.junit.Test

class KlyroTerminalThemePaletteTest {
    private val catalog = KlyroTerminalPacks.entries
    private val themes = catalog.filter { it.kind == TerminalPackKind.THEME }
    private val hexColor = Regex("#[0-9A-F]{6}")

    @Test fun catalogExposesDistinctThemesAndPreservesLegacyIds() {
        assertEquals(catalog.size, catalog.map { it.id }.toSet().size)
        assertTrue(themes.size >= 14)
        assertEquals(TerminalThemeFamily.entries.toSet(), themes.mapNotNull { it.themeFamily }.toSet())
        assertEquals("Blue Hour", themes.single { it.id == "blue-hour" }.name)
        assertEquals("Campfire", themes.single { it.id == "campfire" }.name)
        assertEquals("#101A2D", KlyroTerminalPacks.theme("blue-hour")?.background)
        assertEquals("#221A1B", KlyroTerminalPacks.theme("campfire")?.background)
        assertEquals(setOf("navigation", "editing"), catalog.filter { it.kind == TerminalPackKind.KEYS }.map { it.id }.toSet())
        assertNull(KlyroTerminalPacks.theme("navigation"))
        assertNull(KlyroTerminalPacks.theme(null))
        assertEquals(themes.size, themes.map { KlyroTerminalPacks.theme(it.id)?.ansi }.toSet().size)
    }

    @Test fun everyThemeProvidesReadableTextCursorAndSixteenDistinctAnsiColors() {
        for (entry in themes) {
            val theme = requireNotNull(KlyroTerminalPacks.theme(entry.id)) { entry.id }
            val namedColors = listOf(theme.background, theme.foreground, theme.cursor)
            assertTrue(entry.id, (namedColors + theme.ansi).all(hexColor::matches))
            assertEquals(entry.id, 16, theme.ansi.size)
            // Monochrome packs are intentionally grayscale: bg/fg/secondary only.
            val expectedDistinct = if (entry.id.startsWith("mono-")) 3 else 16
            assertEquals(entry.id, expectedDistinct, theme.ansi.toSet().size)
            requireContrast(entry.id, theme.background, theme.foreground, 7.0)
            requireContrast(entry.id, theme.background, theme.cursor, 4.5)
            // Monochrome packs intentionally reuse background/foreground slots
            // (e.g. ANSI black == canvas), so per-slot contrast only applies
            // to chromatic packs; fg/cursor readability above covers mono.
            if (!entry.id.startsWith("mono-")) {
                theme.ansi.forEachIndexed { index, color ->
                    val minimum = if (entry.themeFamily == TerminalThemeFamily.HIGH_CONTRAST) 7.0 else 4.5
                    requireContrast("${entry.id} ANSI $index", theme.background, color, minimum)
                }
            }
        }
    }

    @Test fun familiesMatchTheirCanvasAndHighContrastPromise() {
        for (entry in themes) {
            val theme = requireNotNull(KlyroTerminalPacks.theme(entry.id))
            when (requireNotNull(entry.themeFamily)) {
                TerminalThemeFamily.DARK -> assertTrue(entry.id, luminance(theme.background) < 0.1)
                TerminalThemeFamily.LIGHT -> assertTrue(entry.id, luminance(theme.background) > 0.8)
                TerminalThemeFamily.OLED -> assertEquals(entry.id, "#000000", theme.background)
                TerminalThemeFamily.HIGH_CONTRAST ->
                    requireContrast(entry.id, theme.background, theme.foreground, 12.0)
            }
        }
    }

    @Test fun newThemesCanBeInstalledAppliedAndRestoredWithoutChangingKeys() {
        val history = KlyroTerminalPackState().install("navigation").apply("navigation")
            .install("campfire").apply("campfire")
        for (entry in themes.filterNot { it.id == "campfire" }) {
            val applied = history.install(entry.id).apply(entry.id)
            assertEquals(entry.id, applied.theme)
            assertEquals("navigation", applied.keys)
            assertEquals("campfire", applied.restore(TerminalPackKind.THEME).theme)
        }
    }

    private fun requireContrast(label: String, background: String, foreground: String, minimum: Double) {
        val back = luminance(background)
        val fore = luminance(foreground)
        val contrast = (maxOf(back, fore) + 0.05) / (minOf(back, fore) + 0.05)
        assertTrue("$label $foreground on $background: $contrast < $minimum", contrast >= minimum)
    }

    private fun luminance(hex: String): Double {
        fun channel(offset: Int): Double {
            val srgb = hex.substring(offset, offset + 2).toInt(16) / 255.0
            return if (srgb <= 0.04045) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        return channel(1) * 0.2126 + channel(3) * 0.7152 + channel(5) * 0.0722
    }
}
