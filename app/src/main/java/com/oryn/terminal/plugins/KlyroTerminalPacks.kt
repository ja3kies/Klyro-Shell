package com.oryn.terminal.plugins

internal enum class TerminalPackKind { THEME, KEYS }
internal enum class TerminalPackKey(val text: String) {
    ESC("ESC"), TAB("TAB"), CTRL("CTRL"), ALT("ALT"), HOME("HOME"), END("END"), SELECT("SELECT"),
    SHIFT("SHIFT"), FN("FN"), LEFT("←"), UP("↑"), DOWN("↓"), RIGHT("→"), CLEAR("CLEAR")
}

internal data class TerminalPackEntry(
    val id: String,
    val name: String,
    val description: String,
    val kind: TerminalPackKind
)

internal data class TerminalColorPreset(
    val background: String,
    val foreground: String,
    val cursor: String,
    val ansi: List<String>
)

internal object KlyroTerminalPacks {
    val entries = listOf(
        TerminalPackEntry("blue-hour", "Blue Hour", "Deep navy canvas with icy syntax colors.", TerminalPackKind.THEME),
        TerminalPackEntry("campfire", "Campfire", "Warm charcoal with gold and coral syntax colors.", TerminalPackKind.THEME),
        TerminalPackEntry("navigation", "Navigation keys", "Put arrows, Home and End on the primary row.", TerminalPackKind.KEYS),
        TerminalPackEntry("editing", "Editing keys", "Keep Esc, Tab and all four modifiers together.", TerminalPackKind.KEYS)
    )
    fun kind(id: String?) = entries.firstOrNull { it.id == id }?.kind

    fun theme(id: String?): TerminalColorPreset? = when (id) {
        "blue-hour" -> TerminalColorPreset("#101A2D", "#E0EDFF", "#A9D4FF", listOf(
            "#90A9C6", "#FF9DAA", "#94DBC3", "#FFD697", "#9FC7FF", "#D5B6FF", "#A9D4FF", "#E0EDFF",
            "#A0B4CF", "#FFBBC3", "#BBF0DC", "#FFE6BB", "#BDD8FF", "#E3CCFF", "#C6E9FF", "#FFFFFF"
        ))
        "campfire" -> TerminalColorPreset("#221A1B", "#FFF0DE", "#FFCF93", listOf(
            "#BEA39B", "#FFA39A", "#C0D69A", "#FFD497", "#A9C6EF", "#DDACE0", "#FFCF93", "#FFF0DE",
            "#CAAFA6", "#FFB8AF", "#D5E5AD", "#FFE3B8", "#C4DAFF", "#EAC0EC", "#FFE0BC", "#FFFFFF"
        ))
        else -> null
    }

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
