package com.oryn.terminal.ui

import com.oryn.terminal.core.KlyroTextLimit

internal data class KlyroPinnedCommand(
    val id: String, val label: String, val command: String, val workspaceId: String?,
    val runImmediately: Boolean = false
)

internal object KlyroPinnedCommandPolicy {
    const val MAX_VISIBLE = 4
    const val MAX_STORED = 256
    fun visible(commands: List<KlyroPinnedCommand>, workspace: String) =
        commands.filter { it.workspaceId == null || it.workspaceId == workspace }

    // No stored command is silently hidden by global/workspace collisions.
    fun fits(commands: List<KlyroPinnedCommand>): Boolean {
        val global = commands.count { it.workspaceId == null }
        return commands.size <= MAX_STORED && global <= MAX_VISIBLE &&
            commands.all { it.id.isNotBlank() && (it.workspaceId == null || it.workspaceId.isNotBlank()) &&
                (!it.runImmediately || canRunImmediately(it.command)) } &&
            commands.map { it.id }.distinct().size == commands.size &&
            commands.filter { it.workspaceId != null }.groupingBy { it.workspaceId }.eachCount()
                .values.all { it + global <= MAX_VISIBLE }
    }

    fun valid(label: String, command: String): Boolean =
        label.isNotBlank() && Charsets.UTF_8.newEncoder().canEncode(label) && KlyroTextLimit.codePointCount(label) <= 40 && label.none { it.isISOControl() } &&
            command.isNotBlank() && Charsets.UTF_8.newEncoder().canEncode(command) && command.toByteArray(Charsets.UTF_8).size <= 8192 &&
            command.none { it < ' ' && it !in "\t\r\n" || it in '\u007f'..'\u009f' } &&
            ClipboardPastePolicy.canPaste(command)

    /** Run-now pins cannot contain lines/tabs or require multiline review. */
    fun canRunImmediately(command: String): Boolean =
        ClipboardPastePolicy.canPaste(command) && !ClipboardPastePolicy.requiresConfirmation(command) &&
            !command.contains('\t') && command.trim() == command && command.isNotBlank()

    /** Reject a stale editor rather than overwriting a changed or removed pin. */
    fun replace(
        commands: List<KlyroPinnedCommand>,
        original: KlyroPinnedCommand?,
        replacement: KlyroPinnedCommand
    ): List<KlyroPinnedCommand>? {
        if (!valid(replacement.label, replacement.command)) return null
        if (replacement.runImmediately && !canRunImmediately(replacement.command)) return null
        val next = if (original == null) {
            commands + replacement
        } else {
            if (replacement.id != original.id || original !in commands) return null
            commands.map { if (it.id == original.id) replacement else it }
        }
        return next.takeIf(::fits)
    }

    fun move(commands: List<KlyroPinnedCommand>, workspace: String, id: String, direction: Int): List<KlyroPinnedCommand> {
        val shown = visible(commands, workspace)
        val index = shown.indexOfFirst { it.id == id }
        val target = index + direction
        if (index < 0 || direction !in listOf(-1, 1) || target !in shown.indices) return commands
        val a = commands.indexOf(shown[index])
        val b = commands.indexOf(shown[target])
        return commands.toMutableList().apply {
            val previous = this[a]
            this[a] = this[b]
            this[b] = previous
        }
    }
}
