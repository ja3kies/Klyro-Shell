package com.oryn.terminal.ui

/**
 * Deepened umbrella for UI layout/navigation policy classes
 * (settings back, sheet layout, terminal layout, home layout).
 * The focused policy objects remain as adapters behind this seam.
 */
internal object KlyroUiPolicy {
    fun sectionForBack(current: String): String? = KlyroSettingsBackPolicy.sectionForBack(current)
}
