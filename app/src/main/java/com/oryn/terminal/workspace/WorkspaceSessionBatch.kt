package com.oryn.terminal.workspace

/** Pure plans: a stale sheet can neither reorder nor close a different workspace's PTY. */
internal object WorkspaceSessionBatch {
    fun order(
        current: Map<Long, String>, workspace: String, requested: List<Long>
    ): List<Long>? {
        if (workspace.isBlank() || requested.isEmpty()) return null
        val members = current.filterValues { it == workspace }.keys
        if (members.size != requested.size || members != requested.toSet()) return null
        val inWorkspace = requested.iterator()
        return current.map { (id, scope) -> if (scope == workspace) inWorkspace.next() else id }
    }

    fun canClose(current: Map<Long, String>, workspace: String, requested: List<Long>): Boolean =
        workspace.isNotBlank() && requested.isNotEmpty() &&
            requested.size == requested.toSet().size && requested.all { current[it] == workspace }

    /** Keep the existing active tab unless closing it; prefer the next surviving tab. */
    fun replacement(current: List<Long>, active: Long?, closing: Set<Long>): Long? {
        if (active == null || active !in closing) return active
        val index = current.indexOf(active)
        return current.drop(index + 1).firstOrNull { it !in closing }
            ?: current.take(index.coerceAtLeast(0)).lastOrNull { it !in closing }
    }
}
