package com.oryn.terminal.plugins

internal enum class TerminalPackKind { THEME, KEYS }
internal enum class TerminalThemeFamily { DARK, LIGHT, OLED, HIGH_CONTRAST }
internal enum class TerminalPackKey(val text: String) {
    ESC("ESC"), TAB("TAB"), CTRL("CTRL"), ALT("ALT"), HOME("HOME"), END("END"), SELECT("SELECT"),
    SHIFT("SHIFT"), FN("FN"), LEFT("←"), UP("↑"), DOWN("↓"), RIGHT("→"), CLEAR("CLEAR")
}

internal data class TerminalPackEntry(
    val id: String,
    val name: String,
    val description: String,
    val kind: TerminalPackKind,
    val themeFamily: TerminalThemeFamily? = null
)

internal data class TerminalColorPreset(
    val background: String,
    val foreground: String,
    val cursor: String,
    val ansi: List<String>
)

internal object KlyroTerminalPacks {
    private data class ThemePack(val entry: TerminalPackEntry, val colors: TerminalColorPreset)

    private fun themePack(
        id: String, name: String, description: String, family: TerminalThemeFamily, colors: TerminalColorPreset
    ) = ThemePack(TerminalPackEntry(id, name, description, TerminalPackKind.THEME, family), colors)

    // ANSI order: black, red, green, yellow, blue, magenta, cyan, white, then the
    // same eight slots at greater contrast against the canvas (darker on light themes).
    private val themePacks = listOf(
        themePack("blue-hour", "Blue Hour", "Deep navy canvas with icy syntax colors.",
            TerminalThemeFamily.DARK, TerminalColorPreset("#101A2D", "#E0EDFF", "#A9D4FF", listOf(
                "#90A9C6", "#FF9DAA", "#94DBC3", "#FFD697", "#9FC7FF", "#D5B6FF", "#A9D4FF", "#E0EDFF",
                "#A0B4CF", "#FFBBC3", "#BBF0DC", "#FFE6BB", "#BDD8FF", "#E3CCFF", "#C6E9FF", "#FFFFFF"
            ))),
        themePack("campfire", "Campfire", "Warm charcoal with gold and coral syntax colors.",
            TerminalThemeFamily.DARK, TerminalColorPreset("#221A1B", "#FFF0DE", "#FFCF93", listOf(
                "#BEA39B", "#FFA39A", "#C0D69A", "#FFD497", "#A9C6EF", "#DDACE0", "#FFCF93", "#FFF0DE",
                "#CAAFA6", "#FFB8AF", "#D5E5AD", "#FFE3B8", "#C4DAFF", "#EAC0EC", "#FFE0BC", "#FFFFFF"
            ))),
        themePack("forest-floor", "Forest Floor", "Deep pine with moss and warm bark tones.",
            TerminalThemeFamily.DARK, TerminalColorPreset("#13251D", "#E5F4DD", "#B7F0A5", listOf(
                "#8B9F90", "#FFA3A1", "#B7E68D", "#E7CE8D", "#92BFF3", "#D9ACE9", "#95DBCB", "#E5F4DD",
                "#A4B8A7", "#FFC0BC", "#D1F1AF", "#F2E1A8", "#B6D5FF", "#E9C6F2", "#B6EEE1", "#F7FBF2"
            ))),
        themePack("amethyst-ink", "Amethyst Ink", "Inky violet with lilac and warm rose highlights.",
            TerminalThemeFamily.DARK, TerminalColorPreset("#251A36", "#F6ECFC", "#FBC6F0", listOf(
                "#A298B9", "#FFA8BE", "#A6DFAE", "#EBCB91", "#A9BAFF", "#DFACFB", "#94DBEA", "#F6ECFC",
                "#BCB2D0", "#FFC2D1", "#C8EBC9", "#F8DFB1", "#C8D6FF", "#ECCCFD", "#B7EEF8", "#FFFFFF"
            ))),
        themePack("desert-dusk", "Desert Dusk", "Clay brown with copper, sage and faded denim.",
            TerminalThemeFamily.DARK, TerminalColorPreset("#332526", "#FDE9DD", "#FFB78E", listOf(
                "#B7A698", "#FFA495", "#B6D6A0", "#F4CE8B", "#A8BFEC", "#E6B1D0", "#9FD0C4", "#FDE9DD",
                "#CBB6AF", "#FFC6AD", "#D2E6B9", "#FAE4AF", "#C6D7FF", "#F3CDE3", "#BBEBDF", "#FFF8ED"
            ))),
        themePack("harbor-fog", "Harbor Fog", "Cool slate with marine blues and sea-glass greens.",
            TerminalThemeFamily.DARK, TerminalColorPreset("#1B2C32", "#E1F4F4", "#89EBE1", listOf(
                "#91AAA8", "#FCA9A3", "#A2D9B6", "#E3D399", "#9DC9EF", "#CFBAEF", "#8EDFD7", "#E1F4F4",
                "#A8C1C1", "#FFC4BF", "#BFEACD", "#F2E4B5", "#BBE1FF", "#E3D2FA", "#B0F1EA", "#F2FAFF"
            ))),
        themePack("parchment", "Parchment", "Warm paper with deep ink and ochre.",
            TerminalThemeFamily.LIGHT, TerminalColorPreset("#FFF4DB", "#31261A", "#8F3424", listOf(
                "#473629", "#A92B32", "#305C32", "#765006", "#284E91", "#703D73", "#1E6165", "#5E5449",
                "#5C4B39", "#8B2025", "#1B4727", "#5D3E04", "#204177", "#5A2E64", "#174B4F", "#2D241D"
            ))),
        themePack("misty-mint", "Misty Mint", "Pale mint with evergreen, indigo and berry ink.",
            TerminalThemeFamily.LIGHT, TerminalColorPreset("#EAF7ED", "#1D322A", "#175E52", listOf(
                "#274538", "#9A284C", "#216038", "#735007", "#28598F", "#693870", "#1C6660", "#475C56",
                "#3D554A", "#801B3A", "#124A2C", "#5C3C00", "#164676", "#502556", "#115048", "#17251E"
            ))),
        themePack("porcelain", "Porcelain", "Cool off-white with cobalt, plum and ruby ink.",
            TerminalThemeFamily.LIGHT, TerminalColorPreset("#F3F4FC", "#262A42", "#33458D", listOf(
                "#323852", "#9E294F", "#21623D", "#785309", "#2A52A1", "#673E89", "#1B606E", "#50536A",
                "#474D69", "#831A3B", "#114A2A", "#5D3E00", "#1C3C81", "#4E276E", "#104951", "#22253C"
            ))),
        themePack("rose-paper", "Rose Paper", "Blush paper with cranberry and aubergine ink.",
            TerminalThemeFamily.LIGHT, TerminalColorPreset("#FFF0F1", "#38212E", "#91305B", listOf(
                "#4C3647", "#A92B51", "#286045", "#795008", "#34538E", "#713A75", "#236168", "#625063",
                "#5D4557", "#8B2143", "#1D4B35", "#623C00", "#274177", "#55295C", "#194C53", "#302031"
            ))),
        themePack("pitch-cyan", "Pitch Cyan", "Pure black with cyan, mint and cool syntax colors.",
            TerminalThemeFamily.OLED, TerminalColorPreset("#000000", "#EEFCFF", "#49F5F0", listOf(
                "#8098A4", "#FF7398", "#69E4B5", "#F2D768", "#79AFFF", "#C495FF", "#54EAF1", "#EEFCFF",
                "#ADC2CC", "#FFA3B9", "#9AF9D4", "#FBE89A", "#A9CBFF", "#DCB9FF", "#8EFAFE", "#FFFFFF"
            ))),
        themePack("pitch-ember", "Pitch Ember", "Pure black with amber and saturated warm accents.",
            TerminalThemeFamily.OLED, TerminalColorPreset("#000000", "#FFF5E2", "#FFC558", listOf(
                "#A09285", "#FF855B", "#B7D66B", "#FFD373", "#82B5E5", "#F499C1", "#7FD7C0", "#FFF5E2",
                "#C0AD99", "#FFA988", "#D4EB9B", "#FFE8A6", "#B2D1F2", "#FFBCE0", "#A6EEDA", "#FFFFFF"
            ))),
        themePack("signal-night", "Signal Night", "Neutral dark canvas with high-contrast bright signals.",
            TerminalThemeFamily.HIGH_CONTRAST, TerminalColorPreset("#111111", "#FFFFFF", "#FFEC45", listOf(
                "#B8B8B8", "#FF858F", "#8AF0A0", "#FFDF65", "#91C7FF", "#ECA6F5", "#81F3EE", "#F1F1F1",
                "#D2D2D2", "#FFB1B7", "#B7F8C0", "#FFECB0", "#BFDEFF", "#F4C7FC", "#B9FAF6", "#FFFFFF"
            ))),
        themePack("signal-day", "Signal Day", "Pure white with strong dark signal colors.",
            TerminalThemeFamily.HIGH_CONTRAST, TerminalColorPreset("#FFFFFF", "#121212", "#690022", listOf(
                "#303030", "#8A0027", "#185524", "#634100", "#183A83", "#611D71", "#095257", "#444444",
                "#202020", "#6B001C", "#063E13", "#4E2F00", "#0B2866", "#490553", "#033E43", "#111111"
            )))
,
        themePack("mono-black", "Mono Black", "Pure black terminal canvas with white monochrome ink.",
            TerminalThemeFamily.OLED, TerminalColorPreset("#000000", "#FFFFFF", "#FFFFFF", listOf(
                "#000000", "#FFFFFF", "#FFFFFF", "#BFBFBF", "#BFBFBF", "#FFFFFF", "#BFBFBF", "#FFFFFF",
                "#BFBFBF", "#FFFFFF", "#FFFFFF", "#BFBFBF", "#BFBFBF", "#FFFFFF", "#BFBFBF", "#FFFFFF"
            ))),
        themePack("mono-paper", "Mono Paper", "Pure white terminal canvas with black monochrome ink.",
            TerminalThemeFamily.LIGHT, TerminalColorPreset("#FFFFFF", "#101010", "#101010", listOf(
                "#FFFFFF", "#101010", "#101010", "#555555", "#555555", "#101010", "#555555", "#101010",
                "#555555", "#101010", "#101010", "#555555", "#555555", "#101010", "#555555", "#101010"
            )))
    ).associateBy { it.entry.id }

    val entries = themePacks.values.map { it.entry } + listOf(
        TerminalPackEntry("navigation", "Navigation keys", "Put arrows, Home and End on the primary row.", TerminalPackKind.KEYS),
        TerminalPackEntry("editing", "Editing keys", "Keep Esc, Tab and all four modifiers together.", TerminalPackKind.KEYS)
    )
    fun kind(id: String?) = entries.firstOrNull { it.id == id }?.kind

    fun theme(id: String?): TerminalColorPreset? = themePacks[id]?.colors

    private val standardRows = listOf(
        listOf(TerminalPackKey.ESC, TerminalPackKey.TAB, TerminalPackKey.CTRL, TerminalPackKey.ALT,
            TerminalPackKey.HOME, TerminalPackKey.END, TerminalPackKey.SELECT),
        listOf(TerminalPackKey.SHIFT, TerminalPackKey.FN, TerminalPackKey.LEFT, TerminalPackKey.UP,
            TerminalPackKey.DOWN, TerminalPackKey.RIGHT, TerminalPackKey.CLEAR)
    )
    private val navigationRows = listOf(
        listOf(TerminalPackKey.LEFT, TerminalPackKey.UP, TerminalPackKey.DOWN, TerminalPackKey.RIGHT,
            TerminalPackKey.HOME, TerminalPackKey.END, TerminalPackKey.ESC),
        listOf(TerminalPackKey.TAB, TerminalPackKey.CTRL, TerminalPackKey.ALT, TerminalPackKey.SHIFT,
            TerminalPackKey.FN, TerminalPackKey.SELECT, TerminalPackKey.CLEAR)
    )
    private val editingRows = listOf(
        listOf(TerminalPackKey.ESC, TerminalPackKey.TAB, TerminalPackKey.CTRL, TerminalPackKey.ALT,
            TerminalPackKey.SHIFT, TerminalPackKey.FN, TerminalPackKey.SELECT),
        listOf(TerminalPackKey.HOME, TerminalPackKey.END, TerminalPackKey.LEFT, TerminalPackKey.UP,
            TerminalPackKey.DOWN, TerminalPackKey.RIGHT, TerminalPackKey.CLEAR)
    )
    fun keyRows(id: String?): List<List<TerminalPackKey>> = when (id) {
        "navigation" -> navigationRows
        "editing" -> editingRows
        else -> standardRows
    }
}

internal data class KlyroTerminalPackState(
    val installed: Set<String> = emptySet(),
    val theme: String? = null,
    val keys: String? = null,
    val themeHistory: List<String> = emptyList(),
    val keysHistory: List<String> = emptyList()
) {
    fun install(id: String) =
        if (KlyroTerminalPacks.kind(id) == null) this else copy(installed = installed + id)

    fun apply(id: String): KlyroTerminalPackState {
        if (id !in installed) return this
        return when (KlyroTerminalPacks.kind(id)) {
            TerminalPackKind.THEME -> if (theme == id) this
                else copy(theme = id, themeHistory = append(themeHistory, theme))
            TerminalPackKind.KEYS -> if (keys == id) this
                else copy(keys = id, keysHistory = append(keysHistory, keys))
            null -> this
        }
    }

    fun selectTheme(id: String?): KlyroTerminalPackState = when {
        id == null && theme == null -> this
        id == null -> copy(theme = null, themeHistory = append(themeHistory, theme))
        KlyroTerminalPacks.kind(id) == TerminalPackKind.THEME -> apply(id)
        else -> this
    }

    fun restore(kind: TerminalPackKind): KlyroTerminalPackState = when (kind) {
        TerminalPackKind.THEME -> if (themeHistory.isEmpty()) this
            else copy(theme = valid(themeHistory.last(), kind), themeHistory = themeHistory.dropLast(1))
        TerminalPackKind.KEYS -> if (keysHistory.isEmpty()) this
            else copy(keys = valid(keysHistory.last(), kind), keysHistory = keysHistory.dropLast(1))
    }

    private fun valid(id: String, kind: TerminalPackKind): String? =
        id.takeIf { it in installed && KlyroTerminalPacks.kind(it) == kind }

    private fun append(history: List<String>, current: String?): List<String> {
        val next = history + (current ?: DEFAULT)
        return if (next.size <= HISTORY_LIMIT) next
        else listOf(next.first()) + next.takeLast(HISTORY_LIMIT - 1)
    }

    companion object {
        const val DEFAULT = "follow-default"
        const val HISTORY_LIMIT = 8
    }
}
