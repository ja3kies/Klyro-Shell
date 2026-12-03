package com.oryn.terminal.ui

/** Optional adaptive terminal presentation; defaults preserve Klyro's current layout. */
internal data class KlyroTerminalLayout(
    val keyboardOpen: Boolean,
    val compactHeader: Boolean,
    val compactToolbar: Boolean,
    val sessionDrawerEnabled: Boolean
)

internal object KlyroTerminalLayoutPolicy {
    fun inlineSingleSession(
        tabCount: Int, availableWidthDp: Float, fontScale: Float, layout: KlyroTerminalLayout
    ): Boolean = tabCount == 1 && availableWidthDp >= 360f && fontScale < 1.3f &&
        !layout.compactHeader && !layout.sessionDrawerEnabled

    fun resolve(
        imeBottomPx: Int,
        maxHeightDp: Float,
        fontScale: Float,
        adaptiveHeader: Boolean = false,
        adaptiveToolbar: Boolean = false,
        sessionDrawerEnabled: Boolean = false
    ): KlyroTerminalLayout {
        val keyboardOpen = imeBottomPx > 0
        val shortHeight = maxHeightDp < 300f
        val largeText = fontScale >= 1.3f
        return KlyroTerminalLayout(
            keyboardOpen = keyboardOpen,
            compactHeader = shortHeight || (adaptiveHeader && (keyboardOpen || largeText)),
            compactToolbar = shortHeight || (adaptiveToolbar && (keyboardOpen || largeText)),
            sessionDrawerEnabled = sessionDrawerEnabled
        )
    }
}
