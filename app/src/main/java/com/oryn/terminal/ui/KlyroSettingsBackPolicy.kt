package com.oryn.terminal.ui

/**
 * Where Back goes inside the Settings sheet.
 *
 * The visible Back control and the system Back gesture must agree: Back moves
 * one level up before it dismisses the sheet. A null result means the
 * sheet is already at its root, so Back closes it.
 */
internal object KlyroSettingsBackPolicy {
    fun sectionForBack(current: String): String? = when (current) {
        "home" -> null
        "freeze" -> "diagnostics"
        "launcher-icons" -> "appearance"
        else -> "home"
    }
}
