package com.oryn.terminal.ui

import java.util.Base64
import java.util.UUID

/** Only explicitly saved routines are stored. The palette never records shell input in this store. */
internal object KlyroRoutineCatalog {
    const val MAX_SAVED = 12
    const val MAX_NAME = 40
    const val MAX_COMMAND = 1024
    private const val VERSION = "v1\n"
    private const val MAX_STORAGE = 64 * 1024

    data class Routine(val id: String, val name: String, val command: String, val workspaceId: String? = null)

    val examples = listOf(
        Routine("git-check", "Review Git changes",
            "git status --short && git diff --check && git diff --stat"),
        Routine("android-check", "Build and test an Android app",
            "./gradlew :app:assembleDebug :app:testDebugUnitTest"),
        Routine("android-log", "Read recent device logs",
            "adb logcat -d -t 200")
    )

    fun validName(name: String): Boolean =
        name.isNotBlank() && name.length <= MAX_NAME && validSingleLine(name)

    fun validCommand(command: String): Boolean =
        command.isNotBlank() && command.length <= MAX_COMMAND && validSingleLine(command)

    private fun validSingleLine(text: String) =
        text.none { Character.isISOControl(it) } && ClipboardPastePolicy.canPaste(text)

    fun save(saved: List<Routine>, id: String?, name: String, command: String,
             workspaceId: String? = null): List<Routine>? {
        val label = name.trim()
        if (!validName(label) || !validCommand(command)) return null
        if (workspaceId != null && !validWorkspaceId(workspaceId)) return null
        if (saved.any { it.id != id && it.name.equals(label, ignoreCase = true) }) return null
        if (id == null) {
            if (saved.size >= MAX_SAVED) return null
            return saved + Routine(UUID.randomUUID().toString(), label, command, workspaceId)
        }
        if (saved.none { it.id == id }) return null
        return saved.map { if (it.id == id) Routine(id, label, command, workspaceId) else it }
    }

    private fun validWorkspaceId(id: String): Boolean =
        runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

    fun visible(saved: List<Routine>, workspaceId: String?, all: Boolean, query: String): List<Routine> =
        (saved.filter { all || it.workspaceId == null || it.workspaceId == workspaceId } + examples)
            .filter { KlyroCommandSearch.matches(query, it.name, it.command) }

    fun quote(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"

    /** Run the reviewed script in a child Bash; the argument is literal data, not script text. */
    fun withArgument(command: String, value: String): String? {
        if (!validCommand(command) || value.length > MAX_COMMAND ||
            (value.isNotEmpty() && !validSingleLine(value))) return null
        val result = "bash -c ${quote(command)} klyro ${quote(value)}"
        return result.takeIf { ClipboardPastePolicy.canPaste(it) }
    }

    fun encode(saved: List<Routine>): String = VERSION + saved.joinToString("\n") {
        "${it.id}\t${encodeField(it.name)}\t${encodeField(it.command)}" +
            (it.workspaceId?.let { workspace -> "\t$workspace" } ?: "")
    }

    fun decode(serialized: String): List<Routine> {
        if (serialized.length > MAX_STORAGE || !serialized.startsWith(VERSION)) return emptyList()
        val result = mutableListOf<Routine>()
        for (row in serialized.removePrefix(VERSION).lineSequence()) {
            if (result.size == MAX_SAVED) break
            val fields = row.split('\t')
            if (fields.size !in 3..4) continue
            try {
                val id = UUID.fromString(fields[0]).toString()
                val name = decodeField(fields[1])
                val command = decodeField(fields[2])
                val workspaceId = fields.getOrNull(3)
                if (id != fields[0] || (workspaceId != null && !validWorkspaceId(workspaceId)) ||
                    !validName(name) || !validCommand(command) ||
                    result.any { it.id == id || it.name.equals(name, ignoreCase = true) }) continue
                result.add(Routine(id, name, command, workspaceId))
            } catch (_: IllegalArgumentException) {
                // Ignore an unreadable entry and keep later valid routines.
            } catch (_: java.nio.charset.CharacterCodingException) {
                // Never replace malformed saved bytes with different command text.
            }
        }
        return result
    }

    private fun encodeField(text: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray(Charsets.UTF_8))

    private fun decodeField(encoded: String): String =
        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(Base64.getUrlDecoder().decode(encoded))).toString()
}
