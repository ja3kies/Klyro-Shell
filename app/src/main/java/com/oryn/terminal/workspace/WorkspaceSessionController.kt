package com.oryn.terminal.workspace

import android.content.Context

/**
 * Deepened controller seam for workspace/session sheets.
 * WorkspaceSessionFocus and KlyroWorkspaceStore remain as adapters.
 */
internal class WorkspaceSessionController(context: Context) {
    val store = KlyroWorkspaceStore(context)

    fun owns(tabWorkspaces: Map<Long, String>, selectedWorkspaceId: String, tabId: Long): Boolean =
        WorkspaceSessionFocus.owns(tabWorkspaces, selectedWorkspaceId, tabId)
}
