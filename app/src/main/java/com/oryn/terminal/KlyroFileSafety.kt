package com.oryn.terminal

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption

/** Shared path and transfer limits for SAF imports and exports. */
internal object KlyroFileSafety {
    const val MAX_FILE_BYTES = 32L * 1024 * 1024
    const val MAX_COLLISIONS = 1000
    private val unsafeChars = Regex("""[\p{C}/\\:*?"<>|]""")

    class InvalidExportSource(message: String) : IOException(message)

    fun safeName(raw: String?, fallback: String = "imported-file"): String =
        raw.orEmpty().substringAfterLast('/').substringAfterLast('\\')
            .replace(unsafeChars, "_").trim().take(80)
            .trimEnd { Character.isHighSurrogate(it) }
            .let { if (it.isBlank() || it.all { char -> char == '.' }) fallback else it }

    fun verifyDestination(directory: File, home: File = directory.absoluteFile.parentFile
        ?: throw IOException("Import destination must have a parent")) {
        if (!insideUnlinkedHome(home, directory)) throw IOException("Import destination must be inside private HOME without symbolic links")
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Cannot create private import destination")
        }
        if (!insideUnlinkedHome(home, directory)) {
            throw IOException("Import destination changed")
        }
    }

    private fun insideUnlinkedHome(home: File, file: File): Boolean {
        val root = home.toPath().toAbsolutePath().normalize()
        val raw = file.toPath().toAbsolutePath()
        if (home.canonicalFile.toPath() != root || !raw.startsWith(root) ||
            raw.normalize() == root || !raw.normalize().startsWith(root)) return false
        var current = root
        for (component in raw.subpath(root.nameCount, raw.nameCount)) {
            current = current.resolve(component).normalize()
            if (!current.startsWith(root) || Files.isSymbolicLink(current)) return false
        }
        return file.canonicalFile.toPath().startsWith(root)
    }

    fun exportFile(home: File, relativePath: String): File {
        if (relativePath.isBlank() || File(relativePath).isAbsolute || relativePath.contains('\u0000')) {
            throw InvalidExportSource("Enter a path relative to your Klyro home folder.")
        }
        return File(home, relativePath).also { verifyExportSource(home, it) }
    }

    fun verifyExportSource(home: File, source: File) {
        if (!insideUnlinkedHome(home, source)) {
            throw InvalidExportSource("Choose a regular Klyro-private file inside your home folder.")
        }
        if (!source.isFile) throw InvalidExportSource("Choose an existing file inside your Klyro home folder.")
        if (source.length() > MAX_FILE_BYTES) throw InvalidExportSource("Export limited to 32 MiB")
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

    fun exportTo(
        home: File,
        relativePath: String,
        openDestination: (mode: String) -> OutputStream,
        checkCancelled: () -> Unit = {}
    ): Long {
        checkCancelled()
        return openExport(home, relativePath).use { input ->
            checkCancelled()
            // SAF providers are not required to truncate an existing document in "w" mode.
            openDestination("wt").use { output -> copyLimited(input, output, checkCancelled) }
        }
    }

    @Synchronized
    fun commitImport(temporary: File, directory: File, name: String,
                     home: File = directory.absoluteFile.parentFile ?: throw IOException("Missing HOME")): File {
        verifyDestination(directory, home)
        if (temporary.parentFile?.canonicalFile != directory.canonicalFile ||
            !Files.isRegularFile(temporary.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            throw IOException("Import temporary file must belong to its destination")
        }
        val target = availableName(directory, name)
        Files.move(temporary.toPath(), target.toPath())
        return target
    }

    fun copyLimited(input: InputStream, output: OutputStream, checkCancelled: () -> Unit = {}): Long {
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
            if (bytes > MAX_FILE_BYTES) throw IOException("File exceeds 32 MiB limit")
            output.write(buffer, 0, count)
        }
        return bytes
    }
}
