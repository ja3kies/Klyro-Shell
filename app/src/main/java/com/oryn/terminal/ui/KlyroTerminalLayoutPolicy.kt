package com.oryn.terminal.ui

/** Pure geometry policy, shared by the real Compose dock and unit tests. */
internal object KlyroTerminalLayoutPolicy {
    const val KEY_COUNT = 18
    private const val MIN_KEYS = 4

    fun adaptiveKeyCount(widthDp: Float, fontScale: Float): Int {
        val keyWidth = 48f * maxOf(1f, fontScale / 1.15f)
        // Reserve both 48dp controls and 16dp for padding and safety.
        return ((widthDp - 112f + 3f) / (keyWidth + 3f)).toInt().coerceIn(1, 7)
    }

    fun adaptiveToolbar(enabled: Boolean, imeOpen: Boolean, keyCount: Int): Boolean =
        enabled && imeOpen && keyCount >= MIN_KEYS

    fun pageCount(keyCount: Int): Int {
        require(keyCount in 1..7)
        return (KEY_COUNT + keyCount - 1) / keyCount + 1
    }

    fun keyRange(page: Int, keyCount: Int): IntRange {
        require(keyCount in 1..7)
        require(page in 0 until pageCount(keyCount))
        val start = (page * keyCount).coerceAtMost(KEY_COUNT)
        return start until (start + keyCount).coerceAtMost(KEY_COUNT)
    }
}
