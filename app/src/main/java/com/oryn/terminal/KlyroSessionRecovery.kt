package com.oryn.terminal

/** A process death loses PTYs; a configuration change retains ViewModel sessions. */
internal object KlyroSessionRecovery {
    const val PROCESS_DEATH_MESSAGE =
        "Android restarted Kopa. Previous shell processes ended; open a new session. " +
            "No command is replayed automatically. Saved excerpts are readable from Home; live scrollback is not restored. Saved workspaces, favorites and files are unchanged."

    fun shouldNotify(previouslyHadSessions: Boolean, liveCount: Int): Boolean =
        previouslyHadSessions && liveCount == 0

    /** Never claim a PTY can be resurrected after process death. */
    fun canResumeWithoutNewProcess(liveCount: Int): Boolean = liveCount > 0
}
