package com.oryn.terminal.session

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.TimeUnit

/** An explicitly retained output sample, not a session identity or executable command. */
internal data class SessionRecoverySnapshot(
    val workspaceId: String,
    val workspaceName: String,
    val savedAt: Long,
    val text: String,
    val truncated: Boolean
)

internal class SessionRecoveryStore(
    private val privateNoBackupRoot: File,
    private val now: () -> Long = System::currentTimeMillis
) {
    fun save(workspaceId: String, workspaceName: String, text: String, truncated: Boolean): Boolean = synchronized(lock) {
        val safeText = plainText(text)
        if (!workspaceId.matches(WORKSPACE_ID) || !validWorkspaceName(workspaceName) ||
            safeText.isBlank()) return@synchronized false
        try {
            val temporary = stagingFile.toPath()
            Files.deleteIfExists(temporary)
            try {
                DataOutputStream(Files.newOutputStream(temporary, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)).use { output ->
                    output.writeInt(FORMAT)
                    output.writeUTF(workspaceId)
                    output.writeUTF(workspaceName)
                    output.writeLong(now())
                    output.writeBoolean(truncated)
                    output.writeUTF(safeText)
                }
                Files.move(temporary, file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                true
            } finally {
                Files.deleteIfExists(temporary)
            }
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun load(): SessionRecoverySnapshot? = synchronized(lock) {
        val path = file.toPath()
        // A killed process leaves at most this one staging file; it is never read as a record.
        runCatching { Files.deleteIfExists(stagingFile.toPath()) }
        val snapshot = try {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > MAX_FILE_BYTES) {
                null
            } else {
                DataInputStream(Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)).use { input ->
                    if (input.readInt() != FORMAT) throw IOException("Unknown recovery format")
                    val workspaceId = input.readUTF()
                    val workspaceName = input.readUTF()
                    val time = input.readLong()
                    val truncated = input.readBoolean()
                    val text = input.readUTF()
                    val current = now()
                    if (input.read() != -1 || !workspaceId.matches(WORKSPACE_ID) ||
                        !validWorkspaceName(workspaceName) ||
                        time <= 0 || time > current || time < current - MAX_AGE_MS ||
                        text.isBlank() || text != plainText(text)) null
                    else SessionRecoverySnapshot(workspaceId, workspaceName, time, text, truncated)
                }
            }
        } catch (_: EOFException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            return@synchronized null
        }
        if (snapshot == null) {
            // No content from invalid/expired records is exposed, even if cleanup fails.
            runCatching { Files.deleteIfExists(path) }
        }
        snapshot
    }

    fun forget(expected: SessionRecoverySnapshot): Boolean = synchronized(lock) {
        // Old UI cannot delete a snapshot that was replaced after opening its view.
        if (load() != expected) return@synchronized false
        runCatching { Files.deleteIfExists(file.toPath()) }.getOrDefault(false)
    }

    private val file get() = File(privateNoBackupRoot, "terminal-recovery-v1")
    private val stagingFile get() = File(privateNoBackupRoot, "terminal-recovery-v1.pending")

    companion object {
        const val MAX_UTF16_UNITS = 8 * 1024
        private const val FORMAT = 1
        private const val MAX_FILE_BYTES = MAX_UTF16_UNITS * 3L + 256
        private val MAX_AGE_MS = TimeUnit.HOURS.toMillis(24)
        private val WORKSPACE_ID = Regex("general|[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
        private val lock = Any()

        private fun validWorkspaceName(name: String): Boolean =
            name.length in 1..32 && plainText(name) == name && name.none { it == '\n' || it == '\t' }

        /** Keep the review and the stored log identical, without control or bidi formatting. */
        fun plainText(text: String): String {
            if (text.length > MAX_UTF16_UNITS) return ""
            return buildString(text.length) {
                text.codePoints().forEach { code ->
                    if (code == 0x0A || code == 0x09 ||
                        (!Character.isISOControl(code) && code !in 0xD800..0xDFFF &&
                            Character.getType(code) != Character.FORMAT.toInt())) {
                        appendCodePoint(code)
                    }
                }
            }
        }
    }
}
