package com.oryn.terminal.plugins

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Compare snapshots across palette windows before replacing an entire registry. */
private class PalettePreference(val prefs: SharedPreferences, val key: String) {
    private var loaded: String? = null
    fun read(): String? = synchronized(lock) { prefs.getString(key, null).also { loaded = it } }

    fun write(value: String, onConflict: () -> Unit): Boolean = synchronized(lock) {
        if (prefs.all[key] != loaded) {
            onConflict()
            return false
        }
        if (!prefs.edit().putString(key, value).commit()) {
            // SharedPreferences publishes its in-memory map before the disk write.
            // A new palette must not resurrect an edit we just reported as failed.
            if (prefs.all[key] == value) prefs.edit().putString(key, loaded).commit()
            return false
        }
        loaded = value
        true
    }

    private companion object { val lock = Any() }
}

/** Persistent custom command collection. Unreadable data is never overwritten. */
class KlyroDevToolsStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("klyro_devtools_custom_v1", Context.MODE_PRIVATE)
    )

    private val stored = PalettePreference(preferences, KEY_COMMANDS)
    var custom by mutableStateOf(emptyList<KlyroDevToolEntry>())
        private set
    var readFailed by mutableStateOf(false)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set

    init { reload() }

    fun reload() {
        custom = read()
    }

    fun allEntries(): List<KlyroDevToolEntry> {
        val builtins = KlyroDevToolsCatalog.all()
        val builtinIds = builtins.map { it.id }.toSet()
        return builtins + custom.filter { it.id !in builtinIds }.distinctBy { it.id }
    }

    fun importManifest(context: Context, uri: android.net.Uri): List<KlyroDevToolEntry> {
        val builtinIds = KlyroDevToolsCatalog.all().map { it.id }.toSet()
        val imported = KlyroDevToolsBridge.importManifest(context, uri).filter { it.id !in builtinIds }
        val existing = custom.filter { it.id !in imported.map { new -> new.id }.toSet() && it.id !in builtinIds }
        val next = (existing + imported).sortedBy { it.label.lowercase(java.util.Locale.ROOT) }
        require(save(next)) { "Could not persist imported commands" }
        return imported
    }

    fun replaceCustom(entries: List<KlyroDevToolEntry>): Boolean {
        val next = entries.filter { it.id !in KlyroDevToolsCatalog.all().map { b -> b.id }.toSet() }
            .distinctBy { it.id }
            .sortedBy { it.label.lowercase(java.util.Locale.ROOT) }
        return save(next)
    }

    fun removeCustom(id: String): Boolean {
        if (readFailed) return false
        return save(custom.filterNot { it.id == id })
    }

    fun exportCustom(): String {
        check(!readFailed) { "Saved commands could not be read. Retry before exporting." }
        return KlyroDevToolsBridge.exportManifest(custom.filter { it.origin == KlyroDevToolOrigin.IMPORTED })
    }

    fun exportCustom(context: Context, uri: android.net.Uri): String {
        return KlyroDevToolsBridge.writeManifest(context, uri, exportCustom())
    }

    private fun save(next: List<KlyroDevToolEntry>): Boolean {
        if (readFailed) return false
        val json = try {
            KlyroDevToolsBridge.exportManifest(next).also { KlyroDevToolsBridge.parseStored(it) }
        } catch (e: Exception) {
            lastError = e.message ?: "Could not encode custom commands"
            return false
        }
        val ok = stored.write(json, ::reload)
        if (!ok) {
            lastError = "Could not write command collection"
            return false
        }
        custom = next
        lastError = null
        return true
    }

    private fun read(): List<KlyroDevToolEntry> = try {
        val raw = stored.read()
        val parsed = if (raw == null) emptyList() else KlyroDevToolsBridge.parseStored(raw)
        readFailed = false
        lastError = null
        parsed.filter { it.origin == KlyroDevToolOrigin.IMPORTED && it.id !in KlyroDevToolsCatalog.all().map { b -> b.id }.toSet() }
    } catch (e: Exception) {
        readFailed = true
        lastError = e.message ?: "Saved custom commands are unreadable; they were not overwritten"
        emptyList()
    }

    companion object { private const val KEY_COMMANDS = "commands" }
}

enum class KlyroDevToolFavoriteScope {
    GLOBAL,
    WORKSPACE
}

data class KlyroDevToolFavorites(
    val global: List<String> = emptyList(),
    val workspace: Map<String, List<String>> = emptyMap()
) {
    fun visible(workspaceId: String?): List<String> =
        (global + workspace[workspaceId].orEmpty()).distinct()

    fun isFavorite(id: String, workspaceId: String?): Boolean = id in visible(workspaceId)
    fun isGlobal(id: String): Boolean = id in global
    fun isWorkspace(id: String, workspaceId: String?): Boolean =
        workspaceId != null && id in workspace[workspaceId].orEmpty()

    fun toggle(id: String, scope: KlyroDevToolFavoriteScope, workspaceId: String?): KlyroDevToolFavorites {
        require(id.isNotBlank()) { "Blank command id" }
        return when (scope) {
            KlyroDevToolFavoriteScope.GLOBAL -> copy(global = toggle(global, id))
            KlyroDevToolFavoriteScope.WORKSPACE -> {
                require(!workspaceId.isNullOrBlank()) { "Workspace required for workspace favorite" }
                val next = workspace[workspaceId].orEmpty().let { toggle(it, id) }
                copy(workspace = if (next.isEmpty()) workspace - workspaceId else workspace + (workspaceId to next))
            }
        }
    }

    private fun toggle(list: List<String>, id: String): List<String> =
        if (id in list) list.filterNot { it == id } else (list + id).distinct().take(MAX_FAVORITES)

    companion object { const val MAX_FAVORITES = 32 }
}

/** Persistent favorites with global + per-workspace scopes and fail-closed reads. */
class KlyroDevToolFavoritesStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("klyro_devtools_favorites_v1", Context.MODE_PRIVATE)
    )

    private val stored = PalettePreference(preferences, KEY_FAVORITES)
    var favorites by mutableStateOf(KlyroDevToolFavorites())
        private set
    var readFailed by mutableStateOf(false)
        private set

    init { reload() }

    fun reload() { favorites = read() }

    fun toggle(id: String, scope: KlyroDevToolFavoriteScope, workspaceId: String?): Boolean {
        if (readFailed || id.isBlank()) return false
        val next = try {
            favorites.toggle(id, scope, workspaceId)
        } catch (_: Exception) {
            return false
        }
        if (next == favorites || next.workspace.size > MAX_WORKSPACES) return false
        val ok = stored.write(encode(next), ::reload)
        if (ok) favorites = next
        return ok
    }

    fun removeWorkspace(workspaceId: String): Boolean {
        if (readFailed) return false
        val next = favorites.copy(workspace = favorites.workspace - workspaceId)
        val ok = stored.write(encode(next), ::reload)
        if (ok) favorites = next
        return ok
    }

    private fun read(): KlyroDevToolFavorites = try {
        val raw = stored.read()
        val parsed = if (raw == null) KlyroDevToolFavorites() else decode(raw)
        readFailed = false
        parsed
    } catch (_: Exception) {
        readFailed = true
        KlyroDevToolFavorites()
    }

    companion object {
        private const val KEY_FAVORITES = "favorites_v1"
        private const val MAX_WORKSPACES = 256

        fun encode(favorites: KlyroDevToolFavorites): String {
            val root = org.json.JSONObject()
            root.put("global", org.json.JSONArray(favorites.global))
            val workspaces = org.json.JSONObject()
            require(favorites.workspace.size <= MAX_WORKSPACES) { "Too many workspace favorites" }
            favorites.workspace.entries.forEach { (key, value) ->
                workspaces.put(key, org.json.JSONArray(value))
            }
            root.put("workspace", workspaces)
            return root.toString()
        }

        fun decode(raw: String): KlyroDevToolFavorites {
            val root = org.json.JSONObject(raw)
            val globalArray = if (root.has("global")) root.getJSONArray("global") else org.json.JSONArray()
            val global = (0 until globalArray.length()).map { i ->
                globalArray.getString(i).also { require(it.isNotBlank()) { "Blank favorite id" } }
            }.distinct().take(KlyroDevToolFavorites.MAX_FAVORITES)
            val workspace = LinkedHashMap<String, List<String>>()
            val workspaceObj = if (root.has("workspace")) root.getJSONObject("workspace") else org.json.JSONObject()
            require(workspaceObj.length() <= MAX_WORKSPACES) { "Too many workspace favorites" }
            val keys = workspaceObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key.isNotBlank()) { "Blank workspace id" }
                val array = workspaceObj.getJSONArray(key)
                workspace[key] = (0 until array.length()).map { i ->
                    array.getString(i).also { require(it.isNotBlank()) { "Blank favorite id" } }
                }.distinct().take(KlyroDevToolFavorites.MAX_FAVORITES)
            }
            return KlyroDevToolFavorites(global, workspace)
        }
    }
}
