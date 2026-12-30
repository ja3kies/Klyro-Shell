package com.oryn.terminal.ui

import com.oryn.terminal.TerminalTitlePolicy

/**
 * Deepened umbrella for terminal interaction policy.
 *
 * TerminalActionPolicy, TerminalNavigationPolicy, TerminalTitlePolicy and
 * ClipboardPastePolicy remain as focused adapters. TerminalPane and other
 * callers may go through [TerminalInteraction] instead of each policy.
 */
internal object TerminalInteraction {
    fun runIfCurrent(
        activeTabId: Long?,
        sessionId: Long?,
        isRunning: Boolean,
        action: () -> Unit
    ) = TerminalActionPolicy.runIfCurrent(activeTabId, sessionId, isRunning, action)

    fun arrow(direction: Char, control: Boolean, alt: Boolean, shift: Boolean): String =
        TerminalNavigationPolicy.arrow(direction, control, alt, shift)

    fun horizontalLongPress(end: Boolean, alternateScreen: Boolean, control: Boolean, alt: Boolean, shift: Boolean): String =
        TerminalNavigationPolicy.horizontalLongPress(end, alternateScreen, control, alt, shift)

    fun page(up: Boolean, control: Boolean, alt: Boolean, shift: Boolean): String =
        TerminalNavigationPolicy.page(up, control, alt, shift)

    fun safeTitle(raw: String?): String = TerminalTitlePolicy.safeTitle(raw)

    fun canPaste(value: String?): Boolean = ClipboardPastePolicy.canPaste(value)
    fun requiresConfirmation(value: String?): Boolean = ClipboardPastePolicy.requiresConfirmation(value)
}
