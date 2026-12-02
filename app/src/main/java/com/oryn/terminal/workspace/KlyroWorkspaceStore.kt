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

    private data class Snapshot(val records: String?, val active: String?) {
        fun decode() = KlyroWorkspaceCatalog.decode(records, active)
    }

    private companion object {
        val storageLock = Any()
    }

    private fun readSnapshot(): Snapshot? = try {
        val values = prefs.all
        Snapshot(values["records"] as String?, values["active"] as String?)
            .takeIf { KlyroWorkspaceCatalog.readableEnvelope(it.records) }
    } catch (_: Exception) {
        null
    }

    private var persisted = readSnapshot()
    private var catalog = persisted?.decode() ?: KlyroWorkspaceCatalog()

    var entries: List<KlyroWorkspaceCatalog.Entry> by mutableStateOf(catalog.entries().toList())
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
        entries = decoded.entries().toList()
        activeId = decoded.activeId()
    }

    private fun write(snapshot: Snapshot) = prefs.edit().putString("records", snapshot.records)
        .putString("active", snapshot.active).commit()

    private fun persist(candidate: KlyroWorkspaceCatalog): Boolean = synchronized(storageLock) {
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
        val next = Snapshot(candidate.encode(), candidate.activeId())
        val saved = try {
            write(next)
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
            runCatching { write(current) }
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
        return candidate.delete(id) && persist(candidate)
    }

    @Synchronized fun select(id: String): Boolean {
        if (readFailed) return false
        val candidate = copyCatalog()
        return candidate.select(id) && persist(candidate)
    }

    private fun copyCatalog() = KlyroWorkspaceCatalog.decode(catalog.encode(), catalog.activeId())
}
