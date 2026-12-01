package com.oryn.terminal.workspace

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Persists project names and selected project. PTYs and tab IDs deliberately
 * stay in live session state; they never survive process death.
 *
 * Reads remain fail-closed. Writes are synchronous and failures are exposed;
 * callers must not report a workspace change as saved when [writeFailed] is set.
 */
class KlyroWorkspaceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "klyro_workspaces_v1", Context.MODE_PRIVATE
    )

    var readFailed by mutableStateOf(false)
        private set
    var writeFailed by mutableStateOf(false)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set

    private val rawRecords: String? = runCatching {
        prefs.getString("records", "") ?: ""
    }.getOrNull()
    private val rawActive: String = runCatching {
        prefs.getString("active", KlyroWorkspaceCatalog.GENERAL) ?: KlyroWorkspaceCatalog.GENERAL
    }.getOrDefault(KlyroWorkspaceCatalog.GENERAL)
    private val catalog = KlyroWorkspaceCatalog.decode(rawRecords ?: "", rawActive)

    var entries: List<KlyroWorkspaceCatalog.Entry> by mutableStateOf(catalog.entries().toList())
        private set
    var activeId by mutableStateOf(catalog.activeId())
        private set

    init {
        readFailed = rawRecords == null
        lastError = if (readFailed) "Workspace data could not be read; it was not overwritten." else null
    }

    private fun persist(): Boolean {
        val saved = try {
            prefs.edit().putString("records", catalog.encode())
                .putString("active", catalog.activeId()).commit()
        } catch (e: Exception) {
            lastError = e.message ?: "Workspace could not be saved."
            false
        }
        writeFailed = !saved
        if (!saved && lastError == null) lastError = "Workspace could not be saved. Try again."
        if (saved) lastError = null
        entries = catalog.entries().toList()
        activeId = catalog.activeId()
        return saved
    }

    fun create(name: String): String? {
        if (readFailed) return null
        val id = catalog.create(name) ?: return null
        return if (persist()) id else null
    }

    fun rename(id: String, name: String): Boolean =
        !readFailed && catalog.rename(id, name) && persist()

    fun delete(id: String): Boolean =
        !readFailed && catalog.delete(id) && persist()

    fun select(id: String): Boolean =
        !readFailed && catalog.select(id) && persist()
}
