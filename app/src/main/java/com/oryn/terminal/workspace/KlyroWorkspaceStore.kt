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
class KlyroWorkspaceStore internal constructor(private val prefs: android.content.SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(
        "klyro_workspaces_v1", Context.MODE_PRIVATE
    ))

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
    private var persistedRecords = rawRecords ?: ""
    private var persistedActive = rawActive
    private var catalog = KlyroWorkspaceCatalog.decode(rawRecords ?: "", rawActive)

    var entries: List<KlyroWorkspaceCatalog.Entry> by mutableStateOf(catalog.entries().toList())
        private set
    var activeId by mutableStateOf(catalog.activeId())
        private set

    init {
        readFailed = rawRecords == null
        lastError = if (readFailed) "Workspace data could not be read; it was not overwritten." else null
    }

    private fun persist(candidate: KlyroWorkspaceCatalog): Boolean {
        val candidateRecords = candidate.encode()
        val candidateActive = candidate.activeId()
        val saved = try {
            prefs.edit().putString("records", candidateRecords)
                .putString("active", candidateActive).commit()
        } catch (e: Exception) {
            lastError = e.message ?: "Workspace could not be saved."
            false
        }
        writeFailed = !saved
        if (saved) {
            lastError = null
            persistedRecords = candidateRecords
            persistedActive = candidateActive
            catalog = candidate
            entries = catalog.entries().toList()
            activeId = catalog.activeId()
        } else {
            if (lastError == null) lastError = "Workspace could not be saved. Check it is still listed before retrying."
            runCatching {
                prefs.edit().putString("records", persistedRecords)
                    .putString("active", persistedActive).commit()
            }
        }
        return saved
    }

    /** Return the number appended, or null if the current data could not be saved safely. */
    internal fun importMissing(snapshot: KopaTransfer.Snapshot): Int? {
        if (readFailed) return null
        val candidate = copyCatalog()
        val added = KopaTransfer.appendMissing(candidate, snapshot)
        return if (added == 0 || persist(candidate)) added else null
    }

    fun create(name: String): String? {
        if (readFailed) return null
        val candidate = copyCatalog()
        val id = candidate.create(name) ?: return null
        return if (persist(candidate)) id else null
    }

    fun rename(id: String, name: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.rename(id, name) && persist(candidate)
    }

    fun delete(id: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.delete(id) && persist(candidate)
    }

    fun contains(id: String): Boolean = !readFailed && catalog.contains(id)

    fun existingOrGeneral(id: String): String = id.takeIf(::contains) ?: KlyroWorkspaceCatalog.GENERAL

    fun select(id: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.select(id) && persist(candidate)
    }

    private fun copyCatalog() = KlyroWorkspaceCatalog.decode(catalog.encode(), catalog.activeId())
}
