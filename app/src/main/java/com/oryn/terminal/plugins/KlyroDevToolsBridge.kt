package com.oryn.terminal.plugins

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Secure boundary for custom developer-command collections.
 *
 * Android sandbox isolation is deliberate: Klyro never reads another app's
 * private data (including Termux's ~/bin, ~/.zshrc, ~/.bashrc or ~/.config/dev).
 * A user explicitly exports a bounded JSON manifest in the other app and selects
 * it with Android's Storage Access Framework, or explicitly grants Klyro access
 * only to Klyro-owned runtime files. No manifest can execute code during import.
 */
object KlyroDevToolsBridge {

    const val MANIFEST_SCHEMA = "klyro-devtools-v1"
    const val MAX_EXPORT_ENTRIES = 64
    const val MAX_MANIFEST_BYTES = 16 * 1024

    private val safeId = Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{0,60}")
    private val safeCategory = Regex("[^\\p{Cntrl}]{1,60}")

    /** Read only a user-selected document stream; never guess a private filesystem path. */
    fun importManifest(context: Context, uri: Uri): List<KlyroDevToolEntry> {
        val resolver = context.applicationContext.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { input ->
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
                require(output.size() + n <= MAX_MANIFEST_BYTES) {
                    "Manifest exceeds ${MAX_MANIFEST_BYTES / 1024} KiB"
                }
                output.write(chunk, 0, n)
            }
            output.toByteArray()
        } ?: error("Cannot read selected file")
        return parseManifest(KlyroManifestText.decodeUtf8(bytes))
    }

    /** Write only after the user selects a destination. No silent overwrite of unrelated data. */
    fun exportManifest(context: Context, uri: Uri, entries: List<KlyroDevToolEntry>): String {
        val json = exportManifest(entries)
        val bytes = json.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_MANIFEST_BYTES * 4) { "Export is too large" }
        context.applicationContext.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            output.write(bytes)
            output.flush()
        } ?: error("Cannot open selected destination")
        return json
    }

    /** Strict parser. Invalid entries are reported, never silently skipped. */
    fun parseManifest(json: String): List<KlyroDevToolEntry> = parseCollection(json, requireNonEmpty = true)

    /** Internal persisted collections may be empty; external imports may not. */
    fun parseStored(json: String): List<KlyroDevToolEntry> = parseCollection(json, requireNonEmpty = false)

    private fun parseCollection(json: String, requireNonEmpty: Boolean): List<KlyroDevToolEntry> {
        require(json.toByteArray(StandardCharsets.UTF_8).size <= MAX_MANIFEST_BYTES * 4) {
            "Manifest is too large"
        }
        val root = JSONObject(json)
        require(root.optString("schema", "") == MANIFEST_SCHEMA) {
            "Unsupported manifest schema; expected $MANIFEST_SCHEMA"
        }
        val commandsArray = root.optJSONArray("commands")
            ?: error("Manifest missing 'commands' array")
        require(commandsArray.length() <= MAX_EXPORT_ENTRIES) {
            "Too many commands: ${commandsArray.length()} exceeds $MAX_EXPORT_ENTRIES"
        }
        val entries = ArrayList<KlyroDevToolEntry>(commandsArray.length())
        val ids = HashSet<String>()
        for (i in 0 until commandsArray.length()) {
            val obj = commandsArray.optJSONObject(i)
                ?: error("Invalid command at index $i: object required")
            val entry = parseEntry(obj).getOrThrow().let { parsed ->
                require(ids.add(parsed.id)) { "Duplicate command id at index $i: ${parsed.id}" }
                parsed
            }
            entries.add(entry)
        }
        if (requireNonEmpty) require(entries.isNotEmpty()) { "No commands found in manifest" }
        return entries
    }

    private fun parseEntry(obj: JSONObject): Result<KlyroDevToolEntry> = runCatching {
        val id = obj.getString("id").trim()
        require(safeId.matches(id)) { "Invalid id '$id'" }
        val label = obj.getString("label").trim()
        require(label.isNotBlank() && label.length <= 80 && !label.any { it.isISOControl() }) {
            "Invalid label for '$id'"
        }
        val template = obj.getString("template").trim()
        require(KlyroDevToolsCatalog.isSafeTemplate(template)) { "Unsafe or invalid template for '$id'" }
        val description = obj.optString("description", "").trim()
        require(description.length <= 400 && !description.any { it.isISOControl() }) {
            "Invalid description for '$id'"
        }
        val category = obj.optString("category", KlyroDevToolsCatalog.CATEGORY_CUSTOM).trim()
        require(safeCategory.matches(category) && category.isNotBlank()) { "Invalid category for '$id'" }
        val argHint = obj.optString("argumentHint", "").trim()
        require(argHint.length <= 120 && !argHint.any { it.isISOControl() }) { "Invalid argument hint for '$id'" }
        val choices = parseChoices(obj.optJSONArray("argumentChoices"), id)
        val kind = parseArgumentKind(obj.optString("argumentKind", ""), choices, obj.optBoolean("requiresArgument", false))
        require(kind != KlyroDevToolArgumentKind.CHOICE || choices.isNotEmpty()) {
            "Choice argument for '$id' needs at least one option"
        }
        val localized = parseLocalized(obj.optJSONObject("localizedDescriptions"), id)
        KlyroDevToolEntry(
            id = id,
            label = label,
            template = template,
            description = description.ifBlank { label },
            category = category,
            requiresArgument = obj.optBoolean("requiresArgument", false),
            argumentHint = argHint,
            stateChanging = obj.optBoolean("stateChanging", false),
            icon = safeIcon(obj.optString("icon", "terminal")),
            localizedDescriptions = localized,
            execution = parseExecution(obj.optString("execution", KlyroDevToolExecution.INSERT_ONLY.name)),
            argumentKind = kind,
            argumentChoices = choices,
            origin = KlyroDevToolOrigin.IMPORTED
        )
    }

    private fun parseChoices(array: JSONArray?, id: String): List<String> {
        if (array == null) return emptyList()
        require(array.length() <= 32) { "Too many argument choices for '$id'" }
        return (0 until array.length()).map { i ->
            val value = array.getString(i).trim()
            require(value.isNotBlank() && value.length <= KlyroDevToolsCatalog.MAX_ARGUMENT_LENGTH &&
                !value.any { it.isISOControl() }) { "Invalid argument choice for '$id'" }
            value
        }.distinct()
    }

    private fun parseArgumentKind(raw: String, choices: List<String>, required: Boolean): KlyroDevToolArgumentKind {
        if (raw.isNotBlank()) return KlyroDevToolArgumentKind.valueOf(raw.trim().uppercase())
        if (choices.isNotEmpty()) return KlyroDevToolArgumentKind.CHOICE
        return if (required) KlyroDevToolArgumentKind.TEXT else KlyroDevToolArgumentKind.NONE
    }

    private fun parseExecution(raw: String): KlyroDevToolExecution =
        KlyroDevToolExecution.valueOf(raw.trim().uppercase())

    private fun parseLocalized(obj: JSONObject?, id: String): Map<String, String> {
        if (obj == null) return emptyMap()
        require(obj.length() <= 16) { "Too many localized descriptions for '$id'" }
        val result = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            require(key.length <= 16 && key.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                "Invalid locale tag for '$id'"
            }
            val value = obj.getString(key).trim()
            require(value.length <= 400 && !value.any { it.isISOControl() }) {
                "Invalid localized description for '$id'"
            }
            result[key.lowercase(java.util.Locale.ROOT)] = value
        }
        return result
    }

    private fun safeIcon(value: String): String =
        value.trim().takeIf { it.length <= 40 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }
            ?: "terminal"

    /** JSON export is versioned and strictly bounded; no scripts or extra shell snippets. */
    fun exportManifest(entries: List<KlyroDevToolEntry>): String {
        require(entries.size <= MAX_EXPORT_ENTRIES) { "Too many commands to export" }
        val seen = HashSet<String>()
        entries.forEach { entry ->
            require(seen.add(entry.id)) { "Duplicate command id: ${entry.id}" }
            require(KlyroDevToolsCatalog.isSafeTemplate(entry.template)) { "Unsafe template: ${entry.template}" }
            require(entry.id.length in 1..61 && safeId.matches(entry.id)) { "Invalid id: ${entry.id}" }
        }
        val root = JSONObject()
        root.put("schema", MANIFEST_SCHEMA)
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(JSONObject().apply {
                put("id", entry.id)
                put("label", entry.label)
                put("template", entry.template)
                put("description", entry.description)
                put("category", entry.category)
                put("requiresArgument", entry.requiresArgument)
                put("argumentHint", entry.argumentHint)
                put("stateChanging", entry.stateChanging)
                put("icon", entry.icon)
                put("execution", entry.execution.name)
                put("argumentKind", entry.argumentKind.name)
                put("argumentChoices", JSONArray(entry.argumentChoices))
                put("localizedDescriptions", JSONObject(entry.localizedDescriptions))
            })
        }
        root.put("commands", array)
        return root.toString(2)
    }

    /** Compatibility conversion; plugin manager independently rejects unsafe insertion. */
    fun toPluginRecord(entries: List<KlyroDevToolEntry>, packId: String = "devtools.imported"): KlyroPluginRecord {
        val safePack = packId.trim().takeIf { safeId.matches(it) } ?: "devtools.imported"
        val commands = entries.map { entry ->
            KlyroPluginCommand(entry.label, entry.template, entry.description)
        }
        return KlyroPluginRecord(
            id = safePack, name = "Developer Tools",
            description = "Imported dev commands from external manifest",
            version = "1.0", commands = commands, enabled = true, source = "local"
        )
    }

    fun detectAvailable(prefixes: List<File>): List<KlyroDevToolEntry> =
        KlyroDevToolsCatalog.all().filter { KlyroDevToolsCatalog.isAvailable(it, prefixes) }

}
