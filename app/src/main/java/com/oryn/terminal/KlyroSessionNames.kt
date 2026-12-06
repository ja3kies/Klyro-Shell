package com.oryn.terminal

/**
 * IDs identify long-lived PTYs and must never be renumbered or reused.
 * Default names stay dense after a close, but do not change just because rows are reordered.
 */
internal object KlyroSessionNames {
    fun display(sessions: List<Pair<Long, String?>>): List<Pair<Long, String>> {
        val creationOrder = sessions.map { it.first }.sorted()
        return sessions.map { (id, customTitle) ->
            id to (customTitle?.takeIf { it.isNotBlank() } ?: "Session ${creationOrder.indexOf(id) + 1}")
        }
    }
}
