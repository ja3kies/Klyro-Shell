package com.oryn.terminal.plugins

import android.content.Context

/**
 * Deepened repository seam for the plugin catalog's persisted registry.
 * KlyroPluginManager stays as the adapter behind this narrow interface.
 */
internal class KlyroPluginRepository(context: Context) {
    private val manager = KlyroPluginManager(context)

    fun installed(): List<KlyroPluginRecord> = manager.installed()
    fun activeCommands(): List<KlyroPluginCommand> = manager.activeCommands()
    fun observeRegistry(onChange: () -> Unit): () -> Unit = manager.observeRegistry(onChange)
    fun setEnabled(id: String, enabled: Boolean) = manager.setEnabled(id, enabled)
    fun uninstall(id: String) = manager.uninstall(id)
}
