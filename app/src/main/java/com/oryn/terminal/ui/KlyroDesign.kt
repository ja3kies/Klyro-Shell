package com.oryn.terminal.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Klyro-only visual tokens. One source of truth for the status/navigation bars,
 * session pills, shortcuts, settings, search and rename dialogs.
 *
 * Base surfaces are neutral and independent from the selected accent.
 * Accent and semantic colors communicate actions and states without tinting chrome.
 */
data class KlyroColors(
    val dark: Boolean,
    val accentId: String,
    val background: Color,
    val chrome: Color,
    val terminal: Color,
    val key: Color,
    val sheet: Color,
    val tile: Color,
    val foreground: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color
) {
    // Terminal canvas can differ from application chrome (Contrast uses black on white).
    val terminalInk: Color get() = if (accentId == "mono-contrast") Color.White else foreground
    val terminalPrompt: Color get() = if (accentId == "mono-contrast") Color.White else accent

    // Semantic statuses used by every screen, regardless of current accent.
    val readyInk: Color get() = if (dark) Color(0xFFACF3BE) else Color(0xFF12603E)
    val warningInk: Color get() = if (dark) Color(0xFFF2CD8F) else Color(0xFF885017)
    val warningContainer: Color get() = lerp(sheet, warningInk, .12f)
    val dangerContainer: Color get() = lerp(sheet, danger, .12f)

    companion object {
        /** The persisted appearance contract includes every selectable monochrome scheme. */
        val themeModes = setOf("system", "light", "dark",
            "mono-contrast", "mono-black", "mono-paper")
        fun normalizedThemeMode(id: String?): String =
            id?.takeIf { it in themeModes } ?: "system"

        /**
         * Application palette only. Monochrome terminal schemes are terminal
         * packs (see KlyroTerminalPacks), never app themes; legacy mono modes
         * still resolve to their closest light/dark app palette here.
         */
        fun resolve(themeMode: String?, accentId: String?, systemDark: Boolean): KlyroColors {
            val mode = normalizedThemeMode(themeMode)
            val dark = mode == "dark" || mode == "mono-black" || mode == "mono-contrast" ||
                (mode == "system" && systemDark)
            return create(dark, accentId)
        }

        /** Distinct primary hues and intentionally darker light-mode counterparts. */
        data class AccentOption(
            val id: String,
            val label: String,
            val darkHex: String,
            val lightHex: String,
            val sourceHex: String = darkHex
        )

        // The persisted slot ID remains compatible with existing installs.
        const val ELECTRIC_BLUE_HEX = "#0007FF"
        val primary = listOf(
            AccentOption("lime", "Electric blue", "#8690FF", ELECTRIC_BLUE_HEX, ELECTRIC_BLUE_HEX),
            AccentOption("cyan", "Cyan", "#00F0FF", "#006779"),
            AccentOption("coral", "Coral", "#F57C41", "#A33C11"),
            AccentOption("orchid", "Orchid", "#CA5DEC", "#77349B"),
            // Adaptive monochrome accent: black in light mode, white in dark.
            AccentOption("black", "Black", "#FFFFFF", "#000000")
        )
        val extended = listOf(
            AccentOption("wine", "Wine", "#FF7894", "#8D0826", "#8D0826"),
            AccentOption("citron", "Citron", "#EBEF7E", "#626900"),
            AccentOption("berry", "Berry", "#FF73B1", "#A40052", "#DB0A71")
        )
        val accents: List<String> = primary.map { it.id } + extended.map { it.id }
        private val all = primary + extended
        private val customPattern = Regex("^custom:#[0-9A-Fa-f]{8}$")

        /** Preserve older installed accent selections without exposing redundant hues. */
        fun normalizedAccent(id: String?): String = when (id) {
            "mint" -> "lime"
            "teal" -> "coral"
            "violet" -> "orchid"
            else -> when {
                id in accents -> id!!
                id != null && customPattern.matches(id) -> id.uppercase().replace("CUSTOM:", "custom:")
                else -> "lime"
            }
        }

        fun customId(argb: Int): String = "custom:#%08X".format(argb)
        fun selectedOption(id: String?): AccentOption? =
            all.firstOrNull { it.id == normalizedAccent(id) }

        private fun hex(input: String): Color =
            Color((0xFF000000L or input.removePrefix("#").toLong(16)).toInt())

        private fun lum(color: Color): Double {
            fun linear(v: Float): Double {
                val channel = v.toDouble()
                return if (channel <= .04045) channel / 12.92
                else Math.pow((channel + .055) / 1.055, 2.4)
            }
            return .2126 * linear(color.red) + .7152 * linear(color.green) +
                .0722 * linear(color.blue)
        }
        private fun contrast(a: Color, b: Color): Double {
            val lighter = maxOf(lum(a), lum(b))
            val darker = minOf(lum(a), lum(b))
            return (lighter + .05) / (darker + .05)
        }
        /** Retains hue as much as possible while ensuring AA label contrast. */
        private fun accessibleAccent(input: Color, dark: Boolean, controlSurface: Color): Color {
            val ink = if (dark) Color(0xFF101719) else Color.White
            var result = input.copy(alpha = 1f)
            val target = if (dark) Color.White else Color.Black
            var steps = 0
            while (minOf(contrast(result, ink), contrast(result, controlSurface)) < 4.5 && steps++ < 50) {
                result = lerp(result, target, .055f)
            }
            return result
        }

        /** Three monochrome schemes share the same semantic surfaces as colored Klyro. */
        fun monochrome(mode: String): KlyroColors {
            val black = Color(0xFF000000)
            val white = Color(0xFFFFFFFF)
            val ink = Color(0xFF101010)
            return when (mode) {
                "mono-contrast" -> KlyroColors(
                    false, mode, white, white, black, Color(0xFFF0F0F0),
                    white, Color(0xFFF4F4F4), ink, Color(0xFF555555),
                    ink, white, Color(0xFF9C3030))
                "mono-paper" -> KlyroColors(
                    false, mode, white, white, white, Color(0xFFF0F0F0),
                    white, Color(0xFFF6F6F6), ink, Color(0xFF555555),
                    ink, white, Color(0xFF9C3030))
                else -> KlyroColors(
                    true, "mono-black", black, black, black, Color(0xFF1D1D1D),
                    Color(0xFF101010), Color(0xFF191919), white,
                    Color(0xFFBFBFBF), white, black, Color(0xFFFFB5BA))
            }
        }

        fun create(dark: Boolean, accentId: String?): KlyroColors {
            val id = normalizedAccent(accentId)
            val option = all.firstOrNull { it.id == id }
            val canvas = if (dark) Color(0xFF101010) else Color(0xFFFAFAFA)
            val keySurface = if (dark) Color(0xFF313131) else Color(0xFFE7E7E7)
            val raw = if (option != null) hex(if (dark) option.darkHex else option.lightHex)
                else Color(id.removePrefix("custom:#").toLong(16).toInt())
            // Alpha is supported in custom picker values. Flatten it against
            // the current theme to avoid invisible ink in native TerminalView.
            val opaque = lerp(canvas, raw.copy(alpha = 1f), raw.alpha)
            val accent = accessibleAccent(opaque, dark, keySurface)
            return if (dark) KlyroColors(
                dark = true, accentId = id,
                background = Color(0xFF131313),
                chrome = Color(0xFF1E1E1E),
                terminal = canvas,
                key = keySurface,
                sheet = Color(0xFF191919),
                tile = Color(0xFF252525),
                foreground = Color(0xFFF3F3F3),
                muted = Color(0xFFB8B8B8),
                accent = accent, onAccent = Color(0xFF101719),
                danger = Color(0xFFFFB5BA)
            ) else KlyroColors(
                dark = false, accentId = id,
                background = Color(0xFFF5F5F5),
                chrome = Color(0xFFEFEFEF),
                terminal = canvas,
                key = keySurface,
                sheet = Color.White,
                tile = Color(0xFFF3F3F3),
                foreground = Color(0xFF151515),
                muted = Color(0xFF565656),
                accent = accent, onAccent = Color.White,
                danger = Color(0xFF90343B)
            )
        }
    }
}

/** Cross-screen geometry: one place to adjust every Klyro modal and action. */
object KlyroUiMetrics {
    val modalCorner = 24.dp
    val modalOutlineWidth = 1.dp
    val pickerCorner = 29.dp
    val modalFooterCorner = 26.dp
    val sheetCorner = 28.dp
    val cardCorner = 22.dp
    val controlCorner = 14.dp
    // Boxed text input follows the control radius, not the surrounding container.
    val inputFieldShape = RoundedCornerShape(controlCorner)
    val minTouch = 48.dp
    val sheetGutter = 16.dp
    val cardPadding = 12.dp
    val spaceXs = 4.dp
    val spaceSm = 8.dp
    val spaceMd = 12.dp
    val spaceLg = 16.dp
    val spaceXl = 24.dp
    val compactRow = 52.dp
    val optionRow = 48.dp
    val sectionGap = 12.dp
    val selectedCorner = 16.dp
    val selectedBorder = 1.5.dp
    val glyphSmall = 20.dp
    val glyphMedium = 24.dp
    val accentSwatch = 36.dp
    val iconWell = 40.dp
    val bentoMinHeight = 86.dp
    val bentoInnerPadding = 12.dp
    val bentoGridGap = 8.dp
    val iosSliderTrack = 4.dp
    val iosSliderThumb = 24.dp
    val iosSliderBorder = 1.dp
    val workspaceRow = 56.dp
    val sheetContentMax = 620.dp
    val paletteListMax = 420.dp
    // Responsive FIND dialog viewport: action buttons remain outside this scroll.
    val findDialogContentMax = 440.dp
    val findDialogCompactMax = 310.dp
    val menuWidth = 246.dp
    val sheetContentWidth = 540.dp
}

val LocalKlyroColors = compositionLocalOf { KlyroColors.create(true, "lime") }

fun klyroColorScheme(colors: KlyroColors, dark: Boolean): androidx.compose.material3.ColorScheme {
    val base = if (dark) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme()
    return base.copy(
        primary = colors.accent, onPrimary = colors.onAccent,
        primaryContainer = colors.tile, onPrimaryContainer = colors.foreground,
        // Explicit neutral roles keep secondary actions and supporting elements from competing.
        secondary = colors.foreground, onSecondary = colors.sheet,
        secondaryContainer = colors.tile, onSecondaryContainer = colors.foreground,
        tertiary = colors.muted, onTertiary = colors.sheet,
        tertiaryContainer = colors.tile, onTertiaryContainer = colors.muted,
        background = colors.sheet, onBackground = colors.foreground,
        surface = colors.sheet, onSurface = colors.foreground,
        surfaceVariant = colors.tile, onSurfaceVariant = colors.muted,
        surfaceContainer = colors.tile, surfaceContainerLow = colors.sheet, surfaceContainerHigh = colors.tile,
        surfaceContainerLowest = colors.sheet, surfaceContainerHighest = colors.tile,
        surfaceDim = colors.sheet, surfaceBright = colors.tile, surfaceTint = Color.Transparent,
        error = colors.danger, onError = colors.sheet,
        errorContainer = colors.dangerContainer, onErrorContainer = colors.danger,
        outline = colors.muted, outlineVariant = colors.muted.copy(alpha = .35f),
        scrim = androidx.compose.ui.graphics.Color.Black.copy(alpha = .45f),
        inverseSurface = colors.foreground, inverseOnSurface = colors.sheet, inversePrimary = colors.accent
    )
}

@Composable
fun KlyroModalTheme(
    colors: KlyroColors = LocalKlyroColors.current,
    content: @Composable () -> Unit
) {
    val scheme = klyroColorScheme(colors, colors.dark)
    CompositionLocalProvider(LocalKlyroColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content
        )
    }
}
