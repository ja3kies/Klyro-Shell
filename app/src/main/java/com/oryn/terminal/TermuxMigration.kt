package com.oryn.terminal

import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Imports a Termux backup into Klyro's private HOME.
 *
 * Safety rules:
 * - never writes outside [targetHome]
 * - never follows symlinks
 * - skips absolute / parent-traversal / NUL paths
 * - enforces per-file and total size limits
 * - only extracts regular files and directories
 *
 * Supported archive shapes:
 * - tar.gz / tgz (Termux backup style: entries prefixed with "home/")
 * - zip (entries optionally prefixed with "home/")
 */
internal object TermuxMigration {
    data class Report(
        val importedFiles: Int,
        val importedDirs: Int,
        val skipped: Int,
        val bytes: Long,
        val warnings: List<String>
    )

    private const val MAX_FILE_BYTES = 64L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 1024L * 1024L * 1024L // 1 GiB
    private const val MAX_ENTRIES = 20000

    fun importArchive(
        input: InputStream,
        fileName: String,
        targetHome: File,
        onProgress: (String) -> Unit = {}
    ): Report {
        val root = targetHome.canonicalFile
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot access Klyro HOME")
        val name = fileName.lowercase()
        BufferedInputStream(input).use { buffered ->
            buffered.mark(4)
            val magic = ByteArray(4)
            val read = buffered.read(magic)
            buffered.reset()
            return when {
                name.endsWith(".zip") || (read >= 2 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()) -> {
                    onProgress("Reading ZIP archive…")
                    importZip(buffered, root, onProgress)
                }
                name.endsWith(".tar.gz") || name.endsWith(".tgz") ||
                    (read >= 2 && magic[0] == 0x1f.toByte() && magic[1] == 0x8b.toByte()) -> {
                    onProgress("Reading tar.gz archive…")
                    GZIPInputStream(buffered).use { gz -> importTar(BufferedInputStream(gz), root, onProgress) }
                }
                name.endsWith(".tar") -> {
                    onProgress("Reading tar archive…")
                    importTar(buffered, root, onProgress)
                }
                else -> throw IOException("Unsupported archive type. Use a .tar.gz, .tgz, .tar or .zip backup.")
            }
        }
    }

    private fun importZip(input: InputStream, root: File, onProgress: (String) -> Unit): Report {
        var files = 0; var dirs = 0; var skipped = 0; var bytes = 0L; val warnings = mutableListOf<String>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (files + dirs + skipped >= MAX_ENTRIES) { warnings += "Stopped at entry limit ($MAX_ENTRIES)."; break }
                val mapped = mapPath(entry.name)
                if (mapped == null) { skipped++; entry = zip.nextEntry; continue }
                val target = safeTarget(root, mapped) ?: run { skipped++; entry = zip.nextEntry; continue }
                if (entry.isDirectory) {
                    ensureDir(root, target); dirs++
                } else {
                    val size = copyEntry(zip, root, target, bytes)
                    if (size < 0) skipped++ else { files++; bytes += size; if (files % 25 == 0) onProgress("Imported $files files…") }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return Report(files, dirs, skipped, bytes, warnings)
    }

    private fun importTar(input: InputStream, root: File, onProgress: (String) -> Unit): Report {
        var files = 0; var dirs = 0; var skipped = 0; var bytes = 0L; val warnings = mutableListOf<String>()
        val header = ByteArray(512)
        var pendingLongName: String? = null
        while (true) {
            if (files + dirs + skipped >= MAX_ENTRIES) { warnings += "Stopped at entry limit ($MAX_ENTRIES)."; break }
            readFully(input, header) ?: break
            if (header.all { it == 0.toByte() }) break // end-of-archive
            val nameRaw = pendingLongName ?: headerString(header, 0, 100)
            pendingLongName = null
            val prefix = headerString(header, 345, 155)
            val name = if (prefix.isNotEmpty() && !nameRaw.contains('/')) "$prefix/$nameRaw" else nameRaw
            val size = parseOctal(header, 124, 12)
            val mode = parseOctal(header, 100, 8)
            val type = header[156].toInt().toChar()
            val linkName = headerString(header, 157, 100)

            // GNU long name / pax extended records
            if (type == 'L') { pendingLongName = readStringPayload(input, size); skipPadding(input, size); continue }
            if (type == 'K') { skipPayload(input, size); skipPadding(input, size); continue } // long link
            if (type == 'x' || type == 'g' || type == 'X') { skipPayload(input, size); skipPadding(input, size); continue }

            val mapped = mapPath(name)
            val isDir = type == '5' || name.endsWith("/")
            val isRegular = type == '\u0000' || type == '0' || (type == ' ' && !isDir)
            val isLink = type == '2' || type == '1' // symlink or hardlink

            if (mapped == null) {
                skipPayload(input, size); skipPadding(input, size); skipped++; continue
            }
            val target = safeTarget(root, mapped)
            if (target == null) {
                skipPayload(input, size); skipPadding(input, size); skipped++; continue
            }

            when {
                isDir -> { ensureDir(root, target); skipPayload(input, size); skipPadding(input, size); dirs++ }
                isLink -> {
                    // Do not recreate symlinks/hardlinks from backup (can escape sandbox). Skip safely.
                    skipPayload(input, size); skipPadding(input, size); skipped++
                }
                isRegular -> {
                    val n = copyTarFile(input, size, root, target, bytes)
                    skipPadding(input, size)
                    if (n < 0) skipped++ else {
                        files++; bytes += n
                        if (mode and 0x49L != 0L) runCatching { target.setExecutable(true, false) }
                        if (files % 25 == 0) onProgress("Imported $files files…")
                    }
                }
                else -> { skipPayload(input, size); skipPadding(input, size); skipped++ } // devices, fifos, etc.
            }
        }
        return Report(files, dirs, skipped, bytes, warnings)
    }

    private fun mapPath(raw: String): String? {
        var p = raw.replace('\\', '/').trim()
        if (p.isEmpty() || p.contains('\u0000')) return null
        while (p.startsWith("./")) p = p.substring(2)
        p = p.trimStart('/')
        // Accept common Termux backup layouts: "home/..." or "./home/..." or direct home content.
        p = when {
            p == "home" || p == "home/" -> return null
            p.startsWith("home/") -> p.removePrefix("home/")
            else -> p // allow direct content too
        }
        if (p.isEmpty()) return null
        val parts = p.split('/')
        if (parts.any { it.isEmpty() || it == "." || it == ".." }) return null
        // Skip package list tmp file from our own backup; harmless but not needed.
        return parts.joinToString("/")
    }

    private fun safeTarget(root: File, relative: String): File? {
        val target = File(root, relative)
        val normalized = target.toPath().toAbsolutePath().normalize()
        val rootPath = root.toPath().toAbsolutePath().normalize()
        if (!normalized.startsWith(rootPath)) return null
        // Refuse if any existing parent component is a symlink.
        var cur: File? = target.parentFile
        while (cur != null && cur.toPath().toAbsolutePath().normalize() != rootPath) {
            if (Files.exists(cur.toPath(), LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(cur.toPath())) return null
            cur = cur.parentFile
        }
        if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(target.toPath())) return null
        return target
    }

    private fun ensureDir(root: File, dir: File) {
        val rootPath = root.toPath().toAbsolutePath().normalize()
        var cur: File? = dir
        val stack = ArrayDeque<File>()
        while (cur != null && cur.toPath().toAbsolutePath().normalize().startsWith(rootPath)
            && cur.toPath().toAbsolutePath().normalize() != rootPath) {
            stack.addFirst(cur); cur = cur.parentFile
        }
        for (d in stack) {
            if (Files.exists(d.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                if (Files.isSymbolicLink(d.toPath())) throw IOException("Refusing symlinked directory: ${d.name}")
                if (!d.isDirectory) throw IOException("Path exists and is not a directory: ${d.name}")
            } else {
                if (!d.mkdirs() && !d.isDirectory) throw IOException("Cannot create directory: ${d.name}")
            }
        }
    }

    private fun copyEntry(input: InputStream, root: File, target: File, totalBefore: Long): Long {
        val parent = target.parentFile ?: return -1L
        ensureDir(root, parent)
        if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isSymbolicLink(target.toPath()) || !Files.isRegularFile(target.toPath(), LinkOption.NOFOLLOW_LINKS)) return -1L
            // keep existing file by writing to a new name? no: for migration, skip existing to be safe.
            return -1L
        }
        val tmp = File(parent, ".klyro-migrate-${System.nanoTime()}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                val n = copyLimited(input, out, totalBefore)
                Files.move(tmp.toPath(), target.toPath())
                return n
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun copyTarFile(input: InputStream, size: Long, root: File, target: File, totalBefore: Long): Long {
        if (size < 0 || size > MAX_FILE_BYTES) { skipPayload(input, size); return -1L }
        if (totalBefore + size > MAX_TOTAL_BYTES) { skipPayload(input, size); return -1L }
        val parent = target.parentFile ?: run { skipPayload(input, size); return -1L }
        ensureDir(root, parent)
        if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            // Don't overwrite existing files.
            skipPayload(input, size); return -1L
        }
        val tmp = File(parent, ".klyro-migrate-${System.nanoTime()}.tmp")
        var remaining = size
        var written = 0L
        try {
            FileOutputStream(tmp).use { out ->
                val buf = ByteArray(8192)
                while (remaining > 0) {
                    val want = minOf(buf.size.toLong(), remaining).toInt()
                    val r = input.read(buf, 0, want)
                    if (r < 0) throw IOException("Unexpected end of archive")
                    out.write(buf, 0, r)
                    remaining -= r
                    written += r
                }
            }
            Files.move(tmp.toPath(), target.toPath())
            return written
        } catch (e: Exception) {
            if (tmp.exists()) tmp.delete()
            if (e is IOException) throw e
            throw IOException("Failed to import ${target.name}", e)
        }
    }

    private fun copyLimited(input: InputStream, output: java.io.OutputStream, totalBefore: Long): Long {
        val buf = ByteArray(8192)
        var bytes = 0L
        while (true) {
            val r = input.read(buf)
            if (r < 0) break
            bytes += r
            if (bytes > MAX_FILE_BYTES) throw IOException("Archive entry exceeds size limit")
            if (totalBefore + bytes > MAX_TOTAL_BYTES) throw IOException("Migration exceeds total size limit")
            output.write(buf, 0, r)
        }
        return bytes
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int? {
        var off = 0
        while (off < buf.size) {
            val r = input.read(buf, off, buf.size - off)
            if (r < 0) return if (off == 0) null else throw IOException("Unexpected end of archive header")
            off += r
        }
        return off
    }

    private fun headerString(buf: ByteArray, off: Int, len: Int): String {
        var end = off
        val limit = off + len
        while (end < limit && buf[end] != 0.toByte()) end++
        return String(buf, off, end - off, Charsets.UTF_8).trim()
    }

    private fun parseOctal(buf: ByteArray, off: Int, len: Int): Long {
        var i = off
        val limit = off + len
        while (i < limit && (buf[i] == 0.toByte() || buf[i] == 32.toByte())) i++
        var value = 0L
        while (i < limit) {
            val c = buf[i].toInt().toChar()
            if (c == '\u0000' || c == ' ') break
            if (c < '0' || c > '7') break
            value = (value shl 3) + (c - '0')
            i++
        }
        return value
    }

    private fun readStringPayload(input: InputStream, size: Long): String {
        if (size < 0 || size > 4096) { skipPayload(input, size); return "" }
        val bytes = ByteArray(size.toInt())
        var off = 0
        while (off < bytes.size) {
            val r = input.read(bytes, off, bytes.size - off)
            if (r < 0) throw IOException("Unexpected end of archive")
            off += r
        }
        return String(bytes, 0, bytes.size, Charsets.UTF_8).trimEnd('\u0000', '\n')
    }

    private fun skipPayload(input: InputStream, size: Long) {
        var remaining = size
        val buf = ByteArray(8192)
        while (remaining > 0) {
            val want = minOf(buf.size.toLong(), remaining).toInt()
            val r = input.read(buf, 0, want)
            if (r < 0) throw IOException("Unexpected end of archive")
            remaining -= r
        }
    }

    private fun skipPadding(input: InputStream, size: Long) {
        val rem = (size % 512L).let { if (it == 0L) 0L else 512L - it }
        skipPayload(input, rem)
    }
}
