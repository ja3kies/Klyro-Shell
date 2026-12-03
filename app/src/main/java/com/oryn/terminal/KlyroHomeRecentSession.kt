package com.oryn.terminal

/** Only an existing tab can be resumed; never synthesize or resurrect a PTY. */
internal data class HomeRecentSession(val id: Long, val title: String, val workspace: String, val finished: Boolean)

internal fun homeRecentSession(
    activeId: Long?, tabs: List<Pair<Long, String>>, membership: Map<Long, String>,
    workspaceNames: Map<String, String>, finished: Set<Long>
): HomeRecentSession? {
    val tab = tabs.firstOrNull { it.first == activeId } ?: return null
    return HomeRecentSession(tab.first, tab.second,
        workspaceNames[membership[tab.first] ?: "general"] ?: "General",
        tab.first in finished)
}

internal fun homeDisplayDirectory(path: String?, home: String, runtimeRoot: String? = null): String? {
    val value = path?.takeIf { it.isNotBlank() } ?: return null
    val hostPath = normalizedAppDataPath(value)
    val hostHome = normalizedAppDataPath(home)
    val hostRoot = runtimeRoot?.let(::normalizedAppDataPath)
    return when {
        hostPath == hostHome -> "~"
        hostPath.startsWith("$hostHome/") -> "~" + hostPath.removePrefix(hostHome)
        hostRoot != null && hostPath == hostRoot -> "/"
        hostRoot != null && hostPath.startsWith("$hostRoot/") -> hostPath.removePrefix(hostRoot)
        else -> value
    }
}

// Either spelling can be returned by Android/proc for the app's primary-user directory.
private fun normalizedAppDataPath(path: String): String =
    if (path.startsWith("/data/data/")) "/data/user/0/" + path.removePrefix("/data/data/") else path
