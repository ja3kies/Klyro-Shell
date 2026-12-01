package com.oryn.terminal.plugins

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Bridges external developer tool definitions into Klyro's plugin architecture.
 *
 * Import flow: Termux script exports a JSON manifest → user selects it via SAF
 * → KlyroDevToolsBridge validates and converts entries to KlyroPluginRecords.
 *
 * Export flow: user selects dev tools in Klyro → bridge generates a manifest
 * that can be imported on another device or shared.
 *
 * All commands remain insert-only. The bridge never executes shell text.
 */
object KlyroDevToolsBridge {

    const val MANIFEST_SCHEMA = "klyro-devtools-v1"
    const val MAX_EXPORT_ENTRIES = 64
    private val safeId = Regex("[a-z][a-z0-9._-]{2,60}")
    private val safeLabel = Regex("[A-Za-z0-9 _\\-()]{1,36}")

    /**
     * Parse an externally provided dev tools manifest URI into validated entries.
     * Rejects malformed, oversized, or unsafe payloads before any state change.
     */
    fun importManifest(context: Context, uri: Uri): List<KlyroDevToolEntry> {
        val bytes = context.applicationContext.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val chunk = ByteArray(2048)
            var emptyReads = 0
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                if (n == 0) {
                    require(++emptyReads <= 16) { "Document source stalled" }
                    continue
                }
                emptyReads = 0
                require(output.size() + n <= KlyroPluginManager.MAX_MANIFEST_BYTES) {
                    "Manifest exceeds ${KlyroPluginManager.MAX_MANIFEST_BYTES / 1024} KiB"
                }
                output.write(chunk, 0, n)
            }
            output.toByteArray()
        } ?: error("Cannot read selected file")

        val text = KlyroManifestText.decodeUtf8(bytes)
        return parseManifest(text)
    }

    fun parseManifest(json: String): List<KlyroDevToolEntry> {
        val root = JSONObject(json)
        val schema = root.optString("schema", "")
        require(schema == MANIFEST_SCHEMA) { "Unsupported manifest schema: $schema" }

        val commandsArray = root.optJSONArray("commands")
            ?: error("Manifest missing 'commands' array")
        require(commandsArray.length() <= MAX_EXPORT_ENTRIES) {
            "Too many commands: ${commandsArray.length()} exceeds $MAX_EXPORT_ENTRIES"
        }

        val entries = mutableListOf<KlyroDevToolEntry>()
        for (i in 0 until commandsArray.length()) {
            val obj = commandsArray.optJSONObject(i) ?: continue
            val entry = parseEntry(obj) ?: continue
            if (entries.none { it.id == entry.id }) {
                entries.add(entry)
            }
        }
        require(entries.isNotEmpty()) { "No valid commands found in manifest" }
        return entries
    }

    private fun parseEntry(obj: JSONObject): KlyroDevToolEntry? {
        val id = obj.optString("id", "")
        val label = obj.optString("label", "")
        val template = obj.optString("template", "")
        val description = obj.optString("description", "")
        val category = obj.optString("category", KlyroDevToolsCatalog.CATEGORY_ALIASES)
        val requiresArg = obj.optBoolean("requiresArgument", false)
        val argHint = obj.optString("argumentHint", "")
        val stateChanging = obj.optBoolean("stateChanging", false)
        val icon = obj.optString("icon", "terminal")

        if (!safeId.matches(id)) return null
        if (!safeLabel.matches(label)) return null
        if (!KlyroDevToolsCatalog.isSafeTemplate(template)) return null
        if (description.length > 120) return null
        if ((id + label + template + description).any { it.isISOControl() }) return null

        return KlyroDevToolEntry(
            id = id, label = label, template = template, description = description,
            category = category, requiresArgument = requiresArg, argumentHint = argHint,
            stateChanging = stateChanging, icon = icon
        )
    }

    /**
     * Convert imported dev tool entries into a KlyroPluginRecord for installation
     * through the existing plugin manager pipeline.
     */
    fun toPluginRecord(entries: List<KlyroDevToolEntry>, packId: String = "devtools.imported"): KlyroPluginRecord {
        val safeId = if (safeId.matches(packId)) packId else "devtools.imported"
        val commands = entries.map { entry ->
            KlyroPluginCommand(
                label = entry.label,
                insert = entry.template,
                description = entry.description
            )
        }
        return KlyroPluginRecord(
            id = safeId,
            name = "Developer Tools",
            description = "Imported dev commands from external manifest",
            version = "1.0",
            commands = commands,
            enabled = true,
            source = "local"
        )
    }

    /**
     * Export selected dev tool entries as a JSON manifest string that can be
     * shared or re-imported on another device.
     */
    fun exportManifest(entries: List<KlyroDevToolEntry>): String {
        val limited = entries.take(MAX_EXPORT_ENTRIES)
        val root = JSONObject().apply {
            put("schema", MANIFEST_SCHEMA)
            put("commands", JSONArray().apply {
                limited.forEach { entry ->
                    put(JSONObject().apply {
                        put("id", entry.id)
                        put("label", entry.label)
                        put("template", entry.template)
                        put("description", entry.description)
                        put("category", entry.category)
                        put("requiresArgument", entry.requiresArgument)
                        put("argumentHint", entry.argumentHint)
                        put("stateChanging", entry.stateChanging)
                        put("icon", entry.icon)
                    })
                }
            })
        }
        return root.toString(2)
    }

    /**
     * Detect which catalog entries are available given a list of binary prefix
     * directories exposed by the Termux runtime bridge.
     */
    fun detectAvailable(prefixes: List<File>): List<KlyroDevToolEntry> {
        return KlyroDevToolsCatalog.all().filter { entry ->
            KlyroDevToolsCatalog.isAvailable(entry, prefixes)
        }
    }
}
