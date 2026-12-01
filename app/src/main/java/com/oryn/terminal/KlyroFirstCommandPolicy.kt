package com.oryn.terminal

/**
 * First-launch contract: teach one harmless command first, never execute it
 * automatically, and keep advanced capability discoverable afterwards.
 */
internal object KlyroFirstCommandPolicy {
    const val SAFE_STARTER = "pwd"
    const val SAFE_STARTER_LABEL = "Try pwd"
    const val SAFE_STARTER_HINT = "Prints your current directory. Nothing else changes."

    fun starterCommands(): List<String> = listOf("pwd", "ls -la", "git status", "pkg search <query>")

    /** First-run starters are literal insertions, never auto-submitted shell text. */
    fun safeToInsert(command: String): Boolean =
        command == SAFE_STARTER && !command.contains('\n') && !command.contains('\r') && !command.contains('\t')
}
