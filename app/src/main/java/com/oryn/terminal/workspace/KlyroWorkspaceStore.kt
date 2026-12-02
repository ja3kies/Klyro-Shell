package com.oryn.terminal.workspace

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Persists project names, optional start folders, and the selected project. PTY processes and tab IDs
 * deliberately stay in the live SessionViewModel; they never survive process death.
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

    private data class Snapshot(val records: String?, val active: String?, val directories: Map<String, String>) {
        fun decode() = KlyroWorkspaceCatalog.decode(records, active)
    }

    private companion object {
        val storageLock = Any()
    }

    private fun readSnapshot(): Snapshot? = try {
        val values = prefs.all
        Snapshot(values["records"] as String?, values["active"] as String?,
            values.filterKeys { it.startsWith("directory:") }.mapValues { it.value as String })
            .takeIf { snapshot ->
                KlyroWorkspaceCatalog.readableEnvelope(snapshot.records) &&
                    snapshot.directories.values.all(KlyroWorkspaceDirectory::validStoredPath)
            }
    } catch (_: Exception) {
        null
    }

    private var persisted = readSnapshot()
    private var catalog = persisted?.decode() ?: KlyroWorkspaceCatalog()

    // Keep the original workspace catalog readable by older Klyro versions.
    private fun readEntries() = catalog.entries().map { entry ->
        val directory = if (entry.id == KlyroWorkspaceCatalog.GENERAL) "" else
            persisted?.directories?.get("directory:${entry.id}").orEmpty()
        KlyroWorkspaceCatalog.Entry(entry.id, entry.name, directory)
    }

    var entries: List<KlyroWorkspaceCatalog.Entry> by mutableStateOf(readEntries())
        private set
    var activeId by mutableStateOf(catalog.activeId())
        private set

    init {
        readFailed = persisted == null
        if (readFailed) lastError = "Workspace data could not be read; it was not overwritten."
    }

    private fun show(snapshot: Snapshot, decoded: KlyroWorkspaceCatalog) {
        persisted = snapshot
        catalog = decoded
        entries = readEntries()
        activeId = decoded.activeId()
    }

    private fun write(snapshot: Snapshot, previous: Snapshot): Boolean {
        val editor = prefs.edit().putString("records", snapshot.records).putString("active", snapshot.active)
        for (key in previous.directories.keys - snapshot.directories.keys) editor.remove(key)
        for ((key, value) in snapshot.directories) {
            if (previous.directories[key] != value) editor.putString(key, value)
        }
        return editor.commit()
    }

    private fun persist(candidate: KlyroWorkspaceCatalog, directories: Map<String, String> =
        persisted?.directories.orEmpty()): Boolean = synchronized(storageLock) {
        val current = readSnapshot()
        if (current == null) {
            readFailed = true
            lastError = "Workspace data could not be read; it was not overwritten."
            return@synchronized false
        }
        if (current != persisted) {
            show(current, current.decode())
            writeFailed = true
            lastError = "Workspaces changed in another window. Review the list and try again."
            return@synchronized false
        }
        val next = Snapshot(candidate.encode(), candidate.activeId(), directories)
        val saved = try {
            write(next, current)
        } catch (e: Exception) {
            lastError = e.message ?: "Workspace could not be saved."
            false
        }
        writeFailed = !saved
        if (saved) {
            lastError = null
            show(next, candidate)
        } else {
            if (lastError == null) lastError = "Workspace could not be saved. Check it is still listed before retrying."
            // Android may update memory before commit reports a disk failure.
            runCatching { write(current, next) }
        }
        saved
    }

    @Synchronized fun create(name: String): String? {
        if (readFailed) return null
        val candidate = copyCatalog()
        val id = candidate.create(name) ?: return null
        return if (persist(candidate)) id else null
    }

    @Synchronized fun rename(id: String, name: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.rename(id, name) && persist(candidate)
    }

    @Synchronized fun delete(id: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.delete(id) && persist(candidate, persisted?.directories.orEmpty() - "directory:$id")
    }

    @Synchronized fun setStartDirectory(id: String, path: String): Boolean {
        if (readFailed || id == KlyroWorkspaceCatalog.GENERAL || !catalog.contains(id)) return false
        val directory = KlyroWorkspaceDirectory.relativePath(path) ?: return false
        return persist(copyCatalog(), persisted?.directories.orEmpty() + ("directory:$id" to directory))
    }

    @Synchronized fun select(id: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.select(id) && persist(candidate)
    }

    private fun copyCatalog() = KlyroWorkspaceCatalog.decode(catalog.encode(), catalog.activeId())
}
