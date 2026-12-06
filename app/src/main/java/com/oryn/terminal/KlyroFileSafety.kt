package com.oryn.terminal

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption

/** Shared, bounded SAF file-import rules. Never follow a shell-created
 * symbolic link into an external app or clobber an existing file. */
internal object KlyroFileSafety {
    const val MAX_FILE_BYTES = 32L * 1024 * 1024
    const val MAX_COLLISIONS = 1000
    const val MAX_BATCH_ROWS = 500
    const val MAX_BATCH_BYTES = 128L * 1024 * 1024
    private val unsafeChars = Regex("""[\p{C}/\\:*?"<>|]""")

    fun safeName(raw: String?, fallback: String = "imported-file"): String =
        raw.orEmpty().substringAfterLast('/').substringAfterLast('\\')
            .replace(unsafeChars, "_").trim().take(80)
            .trimEnd { Character.isHighSurrogate(it) }
            .let { if (it.isBlank() || it.all { char -> char == '.' }) fallback else it }

    fun verifyDestination(directory: File) {
        if (Files.isSymbolicLink(directory.toPath())) {
            throw IOException("Refusing a symbolic link as import destination")
        }
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Cannot create private import destination")
        }
        if (Files.isSymbolicLink(directory.toPath())) {
            throw IOException("Refusing a symbolic link as import destination")
        }
    }

    fun exportFile(home: File, relativePath: String): File {
        if (relativePath.isBlank() || File(relativePath).isAbsolute || relativePath.contains('\u0000')) {
            throw IOException("Choose a relative path inside HOME")
        }
        return File(home, relativePath).also { verifyExportSource(home, it) }
    }

    fun verifyExportSource(home: File, source: File) {
        val root = home.canonicalFile.toPath()
        val absolute = source.toPath().toAbsolutePath()
        val normalized = absolute.normalize()
        if (absolute.any { it.toString() == ".." } || !normalized.startsWith(root)
            || !source.canonicalFile.toPath().startsWith(root)) {
            throw IOException("Export must be a regular Klyro-private file")
        }
        var component = root
        for (name in root.relativize(normalized)) {
            component = component.resolve(name)
            if (Files.isSymbolicLink(component)) {
                throw IOException("Export must be a regular Klyro-private file, without symbolic links")
            }
        }
        if (!source.isFile) throw IOException("Choose an existing regular file inside HOME")
        if (source.length() > MAX_FILE_BYTES) throw IOException("Export limited to 32 MiB")
    }

    fun availableName(directory: File, name: String): File {
        val safe = safeName(name)
        for (index in 0 until MAX_COLLISIONS) {
            val file = File(directory, if (index == 0) safe else "${index}_${safe}")
            if (!Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return file
        }
        throw IOException("Too many files with this name; rename the source file")
    }

    fun openExport(home: File, relativePath: String): InputStream =
        Files.newInputStream(exportFile(home, relativePath).toPath(), LinkOption.NOFOLLOW_LINKS)

    fun importFile(
        directory: File, name: String, openInput: () -> InputStream?,
        maxBytes: Long = MAX_FILE_BYTES,
        onWritten: (Long) -> Unit = {}, checkCancelled: () -> Unit = {}
    ): File? {
        verifyDestination(directory)
        val temporary = File.createTempFile(".klyro-import-", ".tmp", directory)
        try {
            val input = openInput() ?: return null
            input.use {
                temporary.outputStream().use { output ->
                    copyLimited(input, output, maxBytes, onWritten, checkCancelled)
                }
            }
            return commitImport(temporary, directory, name, checkCancelled)
        } finally {
            temporary.delete()
        }
    }

    @Synchronized
    fun commitImport(
        temporary: File, directory: File, name: String, checkCancelled: () -> Unit = {}
    ): File {
        verifyDestination(directory)
        val source = temporary.toPath()
        if (temporary.parentFile?.canonicalFile != directory.canonicalFile ||
            !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
            throw IOException("Import temporary file must belong to its destination")
        }
        if (temporary.length() > MAX_FILE_BYTES) throw IOException("File exceeds 32 MiB limit")
        val safe = safeName(name)
        for (index in 0 until MAX_COLLISIONS) {
            checkCancelled()
            val target = File(directory, if (index == 0) safe else "${index}_${safe}").toPath()
            // Android blocks hard links. CREATE_NEW reserves the name without
            // replacing any existing file or link, even if a shell races us.
            val output = try {
                Files.newOutputStream(target, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)
            } catch (_: FileAlreadyExistsException) {
                continue
            }
            try {
                output.use {
                    Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS).use { input ->
                        copyLimited(input, output, checkCancelled = checkCancelled)
                    }
                }
                checkCancelled()
                return target.toFile()
            } catch (failure: Exception) {
                try { Files.deleteIfExists(target) } catch (cleanup: IOException) {
                    failure.addSuppressed(cleanup)
                }
                throw failure
            }
        }
        throw IOException("Too many files with this name; rename the source file")
    }

    fun copyLimited(
        input: InputStream, output: OutputStream, maxBytes: Long = MAX_FILE_BYTES,
        onWritten: (Long) -> Unit = {}, checkCancelled: () -> Unit = {}
    ): Long {
        val limit = maxBytes.coerceIn(0, MAX_FILE_BYTES)
        val buffer = ByteArray(8192)
        var bytes = 0L
        while (true) {
            if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException("Transfer interrupted")
            checkCancelled()
            val count = input.read(buffer)
            checkCancelled()
            if (count < 0) break
            if (count == 0) throw IOException("Input stream made no progress")
            bytes += count
            if (bytes > limit) {
                throw IOException(if (limit == MAX_FILE_BYTES) "File exceeds 32 MiB limit"
                    else "Storage import reached its batch size limit")
            }
            output.write(buffer, 0, count)
            onWritten(count.toLong())
        }
        return bytes
    }
}
