package com.oryn.terminal.plugins

import android.content.Context
import android.net.Uri

/**
 * Deepened installer seam for plugin installation flows.
 * KlyroPluginManager stays as the adapter behind this narrow interface.
 */
internal class KlyroPluginInstaller(context: Context) {
    private val manager = KlyroPluginManager(context)

    fun installBundled(id: String) = manager.installBundled(id)
    fun previewManifest(uri: Uri): KlyroPluginRecord = manager.previewManifest(uri)
    fun installPreview(record: KlyroPluginRecord) = manager.installPreview(record)
}
