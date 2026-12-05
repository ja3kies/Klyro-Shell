package com.oryn.terminal

internal enum class KlyroHomeSetupLabel {
    INSTALLING, VERIFYING, BLOCKED_BY_SESSION, RECHECK, VERIFY, RETRY_PROOT, INSTALL_PROOT, RETRY_SETUP, SETUP
}

/** Labels must describe what onInstall actually does; no implied cleanup or repair. */
internal object KlyroHomeSetupLabelPolicy {
    fun label(
        installing: Boolean,
        verifying: Boolean,
        runtimeInstalled: Boolean,
        bootstrapInstalled: Boolean,
        hasDiagnostics: Boolean,
        hasSessions: Boolean
    ): KlyroHomeSetupLabel = when {
        installing -> KlyroHomeSetupLabel.INSTALLING
        verifying -> KlyroHomeSetupLabel.VERIFYING
        hasSessions && !runtimeInstalled -> KlyroHomeSetupLabel.BLOCKED_BY_SESSION
        runtimeInstalled && hasDiagnostics -> KlyroHomeSetupLabel.RECHECK
        runtimeInstalled -> KlyroHomeSetupLabel.VERIFY
        bootstrapInstalled && hasDiagnostics -> KlyroHomeSetupLabel.RETRY_PROOT
        bootstrapInstalled -> KlyroHomeSetupLabel.INSTALL_PROOT
        hasDiagnostics -> KlyroHomeSetupLabel.RETRY_SETUP
        else -> KlyroHomeSetupLabel.SETUP
    }
}
