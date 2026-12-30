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
        val warnings: List<String>,
        val byCategory: Map<Category, Int> = emptyMap()
    )

    enum class Category { SCRIPTS, DOTFILES, PROJECTS, OTHER }

    fun categoryOf(mapped: String): Category {
        val segments = mapped.split('/')
        val first = segments.firstOrNull().orEmpty()
        val inScriptsDir = first == "bin" || first == "scripts" || first == ".shortcuts" ||
            (first == ".local" && segments.getOrNull(1) == "bin") ||
            (first == ".termux" && segments.getOrNull(1) == "tasker")
        return when {
            inScriptsDir || mapped.endsWith(".sh") || mapped.endsWith(".py") -> Category.SCRIPTS
            first.startsWith(".") -> Category.DOTFILES
            first in setOf("projects", "project", "src", "dev", "code", "repos", "github") ||
                "projects" in segments -> Category.PROJECTS
            else -> Category.OTHER
        }
    }

    private const val MAX_FILE_BYTES = 64L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 1024L * 1024L * 1024L // 1 GiB
    private const val MAX_ENTRIES = 20000

    fun importArchive(
        input: InputStream,
        fileName: String,
        targetHome: File,
        includeCategories: Set<Category>? = null,
        isCancelled: () -> Boolean = { false },
        onProgress: (String) -> Unit = {}
    ): Report {
        val root = targetHome.canonicalFile
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot access Klyro HOME")
        return dispatch(input, fileName, onProgress,
            onTar = { importTar(it, root, includeCategories, isCancelled, onProgress) },
            onZip = { importZip(it, root, includeCategories, isCancelled, onProgress) })
    }

    /** Counts files/bytes per category without writing (pre-import selection). */
    fun listCategories(input: InputStream, fileName: String): Map<Category, Pair<Int, Long>> =
        dispatch(input, fileName, {},
            onTar = { stream -> listTarCategories(stream) },
            onZip = { stream -> listZipCategories(stream) })

    private fun <T> dispatch(
        input: InputStream,
        fileName: String,
        onProgress: (String) -> Unit,
        onTar: (InputStream) -> T,
        onZip: (InputStream) -> T
    ): T {
        val name = fileName.lowercase()
        BufferedInputStream(input).use { buffered ->
            buffered.mark(4)
            val magic = ByteArray(4)
            val read = buffered.read(magic)
            buffered.reset()
            return when {
                name.endsWith(".zip") || (read >= 2 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()) -> {
                    onProgress("Reading ZIP archive…")
                    onZip(buffered)
                }
                name.endsWith(".tar.gz") || name.endsWith(".tgz") ||
                    (read >= 2 && magic[0] == 0x1f.toByte() && magic[1] == 0x8b.toByte()) -> {
                    onProgress("Reading tar.gz archive…")
                    GZIPInputStream(buffered).use { gz -> onTar(BufferedInputStream(gz)) }
                }
                name.endsWith(".tar") -> {
                    onProgress("Reading tar archive…")
                    onTar(buffered)
                }
                else -> throw IOException("Unsupported archive ($fileName). Use a .tar.gz, .tgz, .tar or .zip backup.")
            }
        }
    }

    private fun listTarCategories(input: InputStream): Map<Category, Pair<Int, Long>> {
        val counts = mutableMapOf<Category, Pair<Int, Long>>()
        val header = ByteArray(512)
        var pendingLongName: String? = null
        var pendingPaxPath: String? = null
        var pendingPaxSize: Long? = null
        var entries = 0
        while (entries < MAX_ENTRIES) {
            readFully(input, header) ?: break
            if (header.all { it == 0.toByte() }) break
            val fromOverride = pendingLongName != null || pendingPaxPath != null
            val nameRaw = pendingLongName ?: pendingPaxPath ?: headerString(header, 0, 100)
            val size = pendingPaxSize ?: parseOctal(header, 124, 12)
            pendingLongName = null; pendingPaxPath = null; pendingPaxSize = null
            if (size < 0 || size > MAX_TOTAL_BYTES) throw IOException("Invalid archive entry size")
            val prefix = headerString(header, 345, 155)
            val name = if (!fromOverride && prefix.isNotEmpty() && !nameRaw.contains('/')) "$prefix/$nameRaw" else nameRaw
            val type = header[156].toInt().toChar()
            if (type == 'L') { pendingLongName = readStringPayload(input, size); skipPadding(input, size); continue }
            if (type == 'K') { drainPayload(input, size); skipPadding(input, size); continue }
            if (type == 'x' || type == 'g' || type == 'X') {
                val pax = readPaxPayload(input, size)
                pendingPaxPath = pax["path"] ?: pendingPaxPath
                pax["size"]?.toLongOrNull()?.let { if (it >= 0) pendingPaxSize = it }
                skipPadding(input, size); continue
            }
            entries++
            val mapped = mapPath(name)
            val isRegular = type == '\u0000' || type == '0' || type == '7' || type == ' '
            if (mapped != null && isRegular && !name.endsWith("/")) {
                val category = categoryOf(mapped)
                val (count, bytes) = counts.getOrDefault(category, 0 to 0L)
                counts[category] = (count + 1) to (bytes + size.coerceAtLeast(0))
            }
            drainPayload(input, size); skipPadding(input, size)
        }
        return counts
    }

    private fun listZipCategories(input: InputStream): Map<Category, Pair<Int, Long>> {
        val counts = mutableMapOf<Category, Pair<Int, Long>>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            var entries = 0
            while (entry != null && entries < MAX_ENTRIES) {
                entries++
                val mapped = mapPath(entry.name)
                if (mapped != null && !entry.isDirectory) {
                    val category = categoryOf(mapped)
                    val (count, bytes) = counts.getOrDefault(category, 0 to 0L)
                    counts[category] = (count + 1) to (bytes + entry.size.coerceAtLeast(0L))
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return counts
    }

    private fun importZip(
        input: InputStream,
        root: File,
        includeCategories: Set<Category>?,
        isCancelled: () -> Boolean,
        onProgress: (String) -> Unit
    ): Report {
        var files = 0; var dirs = 0; var skipped = 0; var bytes = 0L; val warnings = mutableListOf<String>()
        val byCategory = mutableMapOf<Category, Int>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (isCancelled()) throw kotlin.coroutines.cancellation.CancellationException("Import cancelled")
                if (files + dirs + skipped >= MAX_ENTRIES) { warnings += "Stopped at entry limit ($MAX_ENTRIES)."; break }
                val mapped = mapPath(entry.name)
                if (mapped == null) { skipped++; zip.closeEntry(); entry = zip.nextEntry; continue }
                val category = categoryOf(mapped)
                if (includeCategories != null && category !in includeCategories) {
                    skipped++; zip.closeEntry(); entry = zip.nextEntry; continue
                }
                val target = safeTarget(root, mapped) ?: run { skipped++; zip.closeEntry(); entry = zip.nextEntry; continue }
                when {
                    isZipSymlink(entry) -> { skipped++ /* never recreate symlinks */ }
                    entry.isDirectory -> { ensureDir(root, target); dirs++ }
                    else -> {
                        val declared = entry.size
                        if (declared > MAX_FILE_BYTES || (declared >= 0 && declared > MAX_TOTAL_BYTES - bytes)) {
                            skipped++
                        } else {
                            val size = copyEntry(zip, root, target, bytes)
                            if (size < 0) skipped++ else {
                                files++; bytes += size
                                byCategory[category] = (byCategory[category] ?: 0) + 1
                                if (files % 25 == 0) onProgress("Imported $files files…")
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return Report(files, dirs, skipped, bytes, warnings, byCategory)
    }

    private fun importTar(
        input: InputStream,
        root: File,
        includeCategories: Set<Category>?,
        isCancelled: () -> Boolean,
        onProgress: (String) -> Unit
    ): Report {
        var files = 0; var dirs = 0; var skipped = 0; var bytes = 0L; val warnings = mutableListOf<String>()
        val byCategory = mutableMapOf<Category, Int>()
        val header = ByteArray(512)
        var pendingLongName: String? = null
        var pendingPaxPath: String? = null
        var pendingPaxSize: Long? = null
        while (true) {
            if (isCancelled()) throw kotlin.coroutines.cancellation.CancellationException("Import cancelled")
            if (files + dirs + skipped >= MAX_ENTRIES) { warnings += "Stopped at entry limit ($MAX_ENTRIES)."; break }
            readFully(input, header) ?: break
            if (header.all { it == 0.toByte() }) break // end-of-archive
            val fromOverride = pendingLongName != null || pendingPaxPath != null
            val nameRaw = pendingLongName ?: pendingPaxPath ?: headerString(header, 0, 100)
            val size = pendingPaxSize ?: parseOctal(header, 124, 12)
            pendingLongName = null
            pendingPaxPath = null
            pendingPaxSize = null
            if (size < 0 || size > MAX_TOTAL_BYTES) throw IOException("Invalid archive entry size")
            val prefix = headerString(header, 345, 155)
            val name = if (!fromOverride && prefix.isNotEmpty() && !nameRaw.contains('/')) "$prefix/$nameRaw" else nameRaw
            val mode = parseOctal(header, 100, 8)
            val type = header[156].toInt().toChar()

            // GNU long name / pax extended records
            if (type == 'L') { pendingLongName = readStringPayload(input, size); skipPadding(input, size); continue }
            if (type == 'K') { drainPayload(input, size); skipPadding(input, size); continue } // long link name
            if (type == 'x' || type == 'g' || type == 'X') {
                val pax = readPaxPayload(input, size)
                pendingPaxPath = pax["path"] ?: pendingPaxPath
                pax["size"]?.toLongOrNull()?.let { if (it >= 0) pendingPaxSize = it }
                skipPadding(input, size); continue
            }

            val mapped = mapPath(name)
            if (mapped != null && includeCategories != null && categoryOf(mapped) !in includeCategories) {
                drainPayload(input, size); skipPadding(input, size); skipped++; continue
            }
            val isDir = type == '5' || name.endsWith("/")
            val isRegular = type == '\u0000' || type == '0' || type == '7' || (type == ' ' && !isDir)
            val isLink = type == '2' || type == '1' // symlink or hardlink

            if (mapped == null) {
                drainPayload(input, size); skipPadding(input, size); skipped++; continue
            }
            val target = safeTarget(root, mapped)
            if (target == null) {
                drainPayload(input, size); skipPadding(input, size); skipped++; continue
            }

            when {
                isDir -> { ensureDir(root, target); drainPayload(input, size); skipPadding(input, size); dirs++ }
                isLink -> {
                    // Do not recreate symlinks/hardlinks from backup (can escape sandbox). Skip safely.
                    drainPayload(input, size); skipPadding(input, size); skipped++
                }
                isRegular -> {
                    val n = copyTarFile(input, size, root, target, bytes)
                    skipPadding(input, size)
                    if (n < 0) skipped++ else {
                        files++; bytes += n
                        val category = categoryOf(mapped)
                        byCategory[category] = (byCategory[category] ?: 0) + 1
                        if (mode and 0x49L != 0L) runCatching { target.setExecutable(true, false) }
                        if (files % 25 == 0) onProgress("Imported $files files…")
                    }
                }
                else -> { drainPayload(input, size); skipPadding(input, size); skipped++ } // devices, fifos, etc.
            }
        }
        return Report(files, dirs, skipped, bytes, warnings, byCategory)
    }

    private fun mapPath(raw: String): String? {
        var p = raw.replace('\\', '/').trim()
        if (p.isEmpty() || p.contains('\u0000')) return null
        if (p.startsWith('/')) return null // absolute path
        while (p.startsWith("./")) p = p.substring(2)
        if (p.startsWith('/')) return null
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
        if (size < 0 || size > MAX_FILE_BYTES) { drainPayload(input, size.coerceAtLeast(0)); return -1L }
        if (totalBefore > MAX_TOTAL_BYTES - size) { drainPayload(input, size); return -1L }
        val parent = target.parentFile ?: run { drainPayload(input, size); return -1L }
        ensureDir(root, parent)
        if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            // Don't overwrite existing files or non-regular targets.
            drainPayload(input, size); return -1L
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

    private fun isZipSymlink(entry: java.util.zip.ZipEntry): Boolean {
        val attr = runCatching {
            val m = entry.javaClass.getMethod("getExternalAttributes")
            (m.invoke(entry) as? Number)?.toLong() ?: 0L
        }.getOrDefault(0L)
        val mode = (attr shr 16) and 0xFFFF
        // Unix symlink: S_IFLNK (0120000 octal)
        return mode != 0L && (mode and 0xF000L) == 0xA000L
    }

    private fun copyLimited(input: InputStream, output: java.io.OutputStream, totalBefore: Long): Long {
        val buf = ByteArray(8192)
        var bytes = 0L
        while (true) {
            val r = input.read(buf)
            if (r < 0) break
            bytes += r
            if (bytes > MAX_FILE_BYTES) throw IOException("Archive entry exceeds size limit")
            if (bytes > MAX_TOTAL_BYTES - totalBefore) throw IOException("Migration exceeds total size limit")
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
        // GNU tar base-256: high bit set means binary big-endian value.
        val first = buf[off].toInt() and 0xff
        if (first and 0x80 != 0) {
            var value = 0L
            for (i in off until off + len) {
                value = (value shl 8) or ((buf[i].toInt() and 0xff).toLong())
            }
            // Clear the marker bit.
            value = value and ((1L shl ((len * 8) - 1)) - 1)
            return if (value < 0) Long.MAX_VALUE else value
        }
        var i = off
        val limit = off + len
        while (i < limit && (buf[i] == 0.toByte() || buf[i] == 32.toByte())) i++
        var value = 0L
        var digits = 0
        while (i < limit) {
            val c = buf[i].toInt().toChar()
            if (c == '\u0000' || c == ' ') break
            if (c < '0' || c > '7') return -1L // malformed
            if (digits > 18 || value > (Long.MAX_VALUE shr 3)) return Long.MAX_VALUE
            value = (value shl 3) + (c - '0')
            if (value < 0) return Long.MAX_VALUE
            digits++
            i++
        }
        return value
    }

    private fun readPaxPayload(input: InputStream, size: Long): Map<String, String> {
        if (size < 0 || size > 64 * 1024) {
            drainPayload(input, size.coerceAtLeast(0))
            return emptyMap()
        }
        val bytes = ByteArray(size.toInt())
        var off = 0
        while (off < bytes.size) {
            val r = input.read(bytes, off, bytes.size - off)
            if (r < 0) throw IOException("Unexpected end of archive")
            off += r
        }
        val out = mutableMapOf<String, String>()
        var i = 0
        while (i < bytes.size) {
            // format: "<len> <key>=<value>\n"
            var j = i
            while (j < bytes.size && bytes[j].toInt().toChar() in '0'..'9') j++
            if (j == i || j >= bytes.size || bytes[j].toInt().toChar() != ' ') break
            val len = String(bytes, i, j - i, Charsets.US_ASCII).toIntOrNull() ?: break
            if (len <= 0 || i + len > bytes.size + 1) break
            val recEnd = (i + len - 1).coerceAtMost(bytes.size) // exclude trailing newline
            val kvStart = j + 1
            val eq = (kvStart until recEnd).firstOrNull { bytes[it].toInt().toChar() == '=' } ?: run { i += len; continue }
            val key = String(bytes, kvStart, eq - kvStart, Charsets.UTF_8)
            val value = String(bytes, eq + 1, recEnd - (eq + 1), Charsets.UTF_8)
            if (key == "path" || key == "size") out[key] = value
            i += len
        }
        return out
    }

    private fun readStringPayload(input: InputStream, size: Long): String {
        if (size < 0 || size > MAX_TOTAL_BYTES) throw IOException("Invalid archive entry size")
        if (size > 4096) {
            // Too large for a name payload; drain and ignore.
            drainPayload(input, size)
            return ""
        }
        val bytes = ByteArray(size.toInt())
        var off = 0
        while (off < bytes.size) {
            val r = input.read(bytes, off, bytes.size - off)
            if (r < 0) throw IOException("Unexpected end of archive")
            off += r
        }
        return String(bytes, 0, bytes.size, Charsets.UTF_8).trimEnd('\u0000', '\n')
    }

    private fun drainPayload(input: InputStream, size: Long) {
        if (size < 0 || size > MAX_TOTAL_BYTES) throw IOException("Invalid archive entry size")
        var remaining = size
        val buf = ByteArray(8192)
        while (remaining > 0) {
            val want = minOf(buf.size.toLong(), remaining).toInt()
            val r = input.read(buf, 0, want)
            if (r < 0) throw IOException("Unexpected end of archive")
            remaining -= r
        }
    }

    // Backward name kept for call sites; drains exactly [size] bytes.
    private fun skipPayload(input: InputStream, size: Long) = drainPayload(input, size)

    private fun skipPadding(input: InputStream, size: Long) {
        val rem = (size % 512L).let { if (it == 0L) 0L else 512L - it }
        skipPayload(input, rem)
    }
}
