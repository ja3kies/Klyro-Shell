package com.oryn.terminal.workspace

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Persists project names, optional start folders, and the selected project. PTY processes and tab IDs
 * deliberately stay in the live SessionViewModel; they never survive process death.
 */
class KlyroWorkspaceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "klyro_workspaces_v1", Context.MODE_PRIVATE
    )
    private val catalog = KlyroWorkspaceCatalog.decode(
        prefs.getString("records", ""),
        prefs.getString("active", KlyroWorkspaceCatalog.GENERAL)
    )

    // Keep the original workspace catalog readable by older Klyro versions.
    private fun readEntries() = catalog.entries().map { entry ->
        val directory = if (entry.id == KlyroWorkspaceCatalog.GENERAL) "" else
            prefs.getString("directory:${entry.id}", "").orEmpty()
        KlyroWorkspaceCatalog.Entry(entry.id, entry.name, directory)
    }

    var entries: List<KlyroWorkspaceCatalog.Entry> by mutableStateOf(readEntries())
        private set

    var activeId by mutableStateOf(catalog.activeId())
        private set

    private fun persist(deletedId: String? = null) {
        activeId = catalog.activeId()
        prefs.edit().putString("records", catalog.encode()).putString("active", activeId)
            .also { if (deletedId != null) it.remove("directory:$deletedId") }.apply()
        entries = readEntries()
    }

    fun setStartDirectory(id: String, path: String): Boolean {
        if (id == KlyroWorkspaceCatalog.GENERAL || !catalog.contains(id)) return false
        val directory = KlyroWorkspaceDirectory.relativePath(path) ?: return false
        prefs.edit().putString("directory:$id", directory).apply()
        entries = readEntries()
        return true
    }

    fun create(name: String): String? = catalog.create(name)?.also { persist() }
    fun rename(id: String, name: String): Boolean =
        catalog.rename(id, name).also { if (it) persist() }
    fun delete(id: String): Boolean =
        catalog.delete(id).also { if (it) persist(id) }
    fun select(id: String): Boolean =
        catalog.select(id).also { if (it) persist() }
}
