package com.oryn.terminal

/** A process death loses PTYs; a configuration change retains ViewModel sessions. */
internal object KlyroSessionRecovery {
    const val PROCESS_DEATH_MESSAGE =
        "Android restarted Klyro. Previous shell processes ended; open a new session. " +
            "No command is replayed automatically. Retained terminal output and scrollback are not restored. Saved workspaces, favorites and files are unchanged."
    const val CONFIGURATION_CHANGE_MESSAGE = "Sessions preserved."
    const val UNEXPECTED_EXIT_MESSAGE =
        "Bash exited unexpectedly. Output is retained; inspect or copy it before closing this tab. No automatic retry was run."

    fun shouldNotify(previouslyHadSessions: Boolean, liveCount: Int): Boolean =
        previouslyHadSessions && liveCount == 0

    fun restoreNotice(previouslyPending: Boolean, previouslyHadSessions: Boolean, retainedCount: Int): Boolean =
        previouslyPending || shouldNotify(previouslyHadSessions, retainedCount)

    /** Never claim a PTY can be resurrected after process death. */
    fun canResumeWithoutNewProcess(liveCount: Int): Boolean = liveCount > 0

    fun recoveryMessage(previouslyHadSessions: Boolean, liveCount: Int): String =
        if (shouldNotify(previouslyHadSessions, liveCount)) PROCESS_DEATH_MESSAGE
        else CONFIGURATION_CHANGE_MESSAGE
}
