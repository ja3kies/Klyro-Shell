package com.oryn.terminal.ui

/** Optional adaptive terminal presentation; defaults preserve Klyro's current layout. */
internal enum class KlyroTerminalShortcutLayout(val storageValue: String) {
    CURRENT("current"),
    COMPACT("compact"),
    SCROLLABLE("scrollable");

    companion object {
        fun fromStored(value: String?): KlyroTerminalShortcutLayout =
            entries.firstOrNull { it.storageValue == value } ?: CURRENT
    }
}

internal data class KlyroTerminalLayout(
    val keyboardOpen: Boolean,
    val compactHeader: Boolean,
    val compactToolbar: Boolean,
    val hideDecorativeHeaderWhenKeyboardOpen: Boolean,
    val shortcutLayout: KlyroTerminalShortcutLayout,
    val sessionDrawerEnabled: Boolean
)

internal object KlyroTerminalLayoutPolicy {
    fun resolve(
        imeBottomPx: Int,
        maxHeightDp: Float,
        fontScale: Float,
        adaptiveHeader: Boolean = false,
        adaptiveToolbar: Boolean = false,
        shortcutLayout: KlyroTerminalShortcutLayout = KlyroTerminalShortcutLayout.CURRENT,
        sessionDrawerEnabled: Boolean = false
    ): KlyroTerminalLayout {
        val keyboardOpen = imeBottomPx > 0
        val shortHeight = maxHeightDp < 300f
        val largeText = fontScale >= 1.3f
        return KlyroTerminalLayout(
            keyboardOpen = keyboardOpen,
            compactHeader = shortHeight || (adaptiveHeader && (keyboardOpen || largeText)),
            compactToolbar = shortHeight || (adaptiveToolbar && (keyboardOpen || largeText)),
            hideDecorativeHeaderWhenKeyboardOpen = adaptiveHeader && keyboardOpen,
            shortcutLayout = shortcutLayout,
            sessionDrawerEnabled = sessionDrawerEnabled
        )
    }

    /** Preserve current output proportion; never let adaptive chrome consume the entire viewport. */
    fun viewportFraction(terminalLayout: KlyroTerminalLayout): Float = when {
        terminalLayout.keyboardOpen && terminalLayout.compactToolbar -> .78f
        terminalLayout.keyboardOpen -> .84f
        terminalLayout.compactHeader || terminalLayout.compactToolbar -> .86f
        else -> 1f
    }
}
