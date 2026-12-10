package com.oryn.terminal.updates

/** Bounded automation for update discovery/download; installation always remains an explicit user action. */
internal object KlyroUpdateAutomationPolicy {
    fun shouldCheckPeriodically(section: String, automaticChecks: Boolean): Boolean =
        section == "updates" && automaticChecks

    fun shouldDownload(
        automaticDownload: Boolean,
        candidatePresent: Boolean,
        candidateChannelPermitted: Boolean,
        candidateComplete: Boolean,
        alreadyDownloaded: Boolean,
        checking: Boolean,
        downloading: Boolean,
        verifying: Boolean,
        installing: Boolean,
        awaitingInstallerReturn: Boolean,
        stale: Boolean
    ): Boolean = automaticDownload && candidatePresent && candidateChannelPermitted && candidateComplete &&
        !alreadyDownloaded && !checking && !downloading && !verifying && !installing &&
        !awaitingInstallerReturn && !stale
}
