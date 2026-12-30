package com.oryn.terminal.ui

import com.termux.terminal.TerminalSession

/**
 * Deepened coordinator for the terminal screen's key-input policy.
 *
 * TerminalPane keeps rendering, sheets and tab/workspace switching. Input
 * dispatch (write / sendCodePoint) lives here behind a narrow interface so the
 * composable no longer owns the action-policy plumbing directly.
 */
internal class TerminalScreenController(
    private val activeTabId: () -> Long?,
    private val currentSessionId: () -> Long?,
    private val viewClient: OrynTerminalViewClient,
    private val writeToRunningSession: (TerminalSession, String) -> Unit,
    private val sendCodePointToRunningSession: (TerminalSession, Int) -> Unit
) {
    fun write(target: TerminalSession, value: String) {
        TerminalActionPolicy.runIfCurrent(activeTabId(), currentSessionId(), target.isRunning()) {
            writeToRunningSession(target, value)
            viewClient.releaseModifiers()
        }
    }

    fun sendCodePointIfRunning(target: TerminalSession, codePoint: Int) {
        TerminalActionPolicy.runIfCurrent(activeTabId(), currentSessionId(), target.isRunning()) {
            sendCodePointToRunningSession(target, codePoint)
            viewClient.releaseModifiers()
        }
    }
}
