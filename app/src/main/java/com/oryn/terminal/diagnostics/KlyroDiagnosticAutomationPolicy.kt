package com.oryn.terminal.diagnostics

/** Automatic diagnostic checks never imply sharing, export, deletion, installation, or repair. */
internal object KlyroDiagnosticAutomationPolicy {
    const val CHECK_INTERVAL_MILLIS = 15 * 60 * 1000L
    const val PREFERENCES_FILE = "klyro_diagnostics"
    const val AUTOMATIC_CHECKS_KEY = "automatic_checks"

    fun shouldCheck(section: String, automaticChecks: Boolean, canRecheck: Boolean): Boolean =
        section == "diagnostics" && automaticChecks && canRecheck
}
