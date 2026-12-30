package com.oryn.terminal

import android.content.Context

/**
 * Deepened controller seam for MainActivity's shell-level coordination
 * (theme migration, update check entry). MainActivity keeps rendering and
 * navigation; this module owns the one-shot shell actions.
 */
internal class AppShellController(private val context: Context) {
    val updates = com.oryn.terminal.updates.UpdateManager(context)

    suspend fun checkForUpdate(): com.oryn.terminal.updates.UpdateLookup? =
        updates.checkForUpdate()
}
