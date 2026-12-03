package com.oryn.terminal.plugins

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Discovers commands only inside explicitly supplied Klyro-owned roots.
 *
 * Supported compatible runtime layout (the `~` is the *Klyro* private home,
 * never another app's private directory):
 *   ~/.local/bin
 *   ~/bin
 *   ~/.zshrc
 *   ~/.bashrc
 *   ~/.config/dev (recursive, regular files only; symlinks are not followed)
 *   $PREFIX/bin
 *
 * Shell profiles are parsed conservatively for literal `alias name=...` and
 * `name() {` / `function name` declarations. Nothing is sourced or executed.
 */
object KlyroDevToolsDiscovery {

    data class Result(
        val commands: List<KlyroDevToolEntry>,
        val availableCommandNames: Set<String>,
        val warnings: List<String>
    )

    private val COMMAND = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
    private val ALIAS = Regex("(?m)^\\s*alias\\s+([A-Za-z0-9][A-Za-z0-9._-]{0,63})\\s*=")
    private val FUNCTION_DOT = Regex("(?m)^\\s*([A-Za-z0-9][A-Za-z0-9._-]{0,63})\\s*\\(\\s*\\)\\s*\\{")
    private val FUNCTION_KEYWORD = Regex("(?m)^\\s*function\\s+([A-Za-z0-9][A-Za-z0-9._-]{0,63})\\s*(?:\\(\\s*\\))?\\s*\\{")
    private val MAX_PROFILE_BYTES = 512 * 1024
    private const val MAX_SCAN_ENTRIES = 4096

    fun discoverKlyroPrivateHome(home: File?, prefix: File?): Result {
        if (home == null) return Result(emptyList(), emptySet(), listOf("Klyro private home is unavailable"))
        val homeCanonical = canonical(home)
            ?: return Result(emptyList(), emptySet(), listOf("Klyro private home is unreadable"))
        if (!homeCanonical.isDirectory) return Result(emptyList(), emptySet(), listOf("Klyro private home is not a directory"))
        val localPrefix = File(homeCanonical, ".local")
        val localRoot = canonical(localPrefix)
        val localBin = File(localPrefix, "bin")
        val configDev = File(homeCanonical, ".config/dev")

        val profileFiles = mutableListOf(File(homeCanonical, ".zshrc"), File(homeCanonical, ".bashrc"))
        if (configDev.isDirectory && canonical(configDev)?.toPath()?.startsWith(homeCanonical.toPath()) == true) {
            configDev.walkTopDown()
                .onEnter { directory -> !Files.isSymbolicLink(directory.toPath()) }
                .take(MAX_SCAN_ENTRIES)
                .filter { !Files.isSymbolicLink(it.toPath()) && it.isFile }
                .forEach { profileFiles.add(it) }
        }
        val prefixes = mutableListOf<File>(homeCanonical)
        prefix?.let { prefixes.add(it) }
        if (localBin.isDirectory && localRoot?.toPath()?.startsWith(homeCanonical.toPath()) == true) {
            prefixes.add(localRoot)
        }
        return discover(scanRoots = emptyList(), profileFiles = profileFiles, prefixes = prefixes)
    }

    fun discover(
        scanRoots: List<File>,
        profileFiles: List<File>,
        prefixes: List<File>
    ): Result {
        val warnings = mutableListOf<String>()
        val available = mutableSetOf<String>()
        val discovered = linkedMapOf<String, KlyroDevToolEntry>()
        val builtInIds = KlyroDevToolsCatalog.all().map { it.id }.toSet()
        val prefixCanonical = prefixes.mapNotNull { canonical(it) }

        fun acceptExecutable(file: File, root: File) {
            val canonicalRoot = canonical(root) ?: return
            val canonicalFile = canonical(file) ?: return
            if (!canonicalFile.toPath().startsWith(canonicalRoot.toPath())) {
                warnings.add("Ignored path escaping Klyro-owned root: ${file.name}")
                return
            }
            if (!Files.isRegularFile(canonicalFile.toPath(), LinkOption.NOFOLLOW_LINKS)) return
            // The invoked name is the directory entry, not its symlink target.
            val name = file.name
            if (!COMMAND.matches(name)) return
            if (!canonicalFile.canExecute()) {
                warnings.add("$name is not executable; availability not claimed")
            } else {
                available.add(name)
            }
            // Keep custom scripts visible even when not executable, but execution
            // remains blocked until availability is verified.
            if (name !in builtInIds && name !in discovered) {
                discovered[name] = customEntry(name, "Discovered in Klyro-owned ${root.name}", origin = KlyroDevToolOrigin.DISCOVERED)
            }
        }

        for (root in scanRoots) {
            val canonicalRoot = canonical(root)
            if (canonicalRoot == null || !canonicalRoot.isDirectory) {
                if (root.exists()) warnings.add("Unreadable scan root: ${root.name}")
                continue
            }
            if (prefixCanonical.none { canonicalRoot.toPath().startsWith(it.toPath()) }) {
                warnings.add("Ignored scan root outside Klyro-owned roots: ${root.name}")
                continue
            }
            val children = try {
                val walked = canonicalRoot.walkTopDown()
                    .onEnter { directory -> !Files.isSymbolicLink(directory.toPath()) }
                    .onFail { _, e -> warnings.add("Unable to read ${root.name}: ${e.message ?: "error"}") }
                    .take(MAX_SCAN_ENTRIES + 1).toList()
                if (walked.size > MAX_SCAN_ENTRIES) {
                    warnings.add("Scan root ${root.name} truncated at $MAX_SCAN_ENTRIES entries")
                    walked.take(MAX_SCAN_ENTRIES)
                } else walked
            } catch (e: Exception) {
                warnings.add("Unable to scan ${root.name}: ${e.message ?: "error"}")
                emptyList()
            }
            for (child in children) {
                if (!Files.isSymbolicLink(child.toPath()) && child.isFile) acceptExecutable(child, canonicalRoot)
            }
        }

        for (prefix in prefixCanonical) {
            val bin = File(prefix, "bin")
            val root = canonical(bin) ?: continue
            if (!root.isDirectory || !root.toPath().startsWith(prefix.toPath())) {
                warnings.add("Ignored bin outside Klyro-owned root")
                continue
            }
            try {
                Files.newDirectoryStream(root.toPath()).use { children ->
                    for ((index, child) in children.withIndex()) {
                        if (index >= MAX_SCAN_ENTRIES) {
                            warnings.add("Executable scan truncated at $MAX_SCAN_ENTRIES entries")
                            break
                        }
                        acceptExecutable(child.toFile(), root)
                    }
                }
            } catch (_: Exception) {
                warnings.add("Unable to read Klyro executable directory")
            }
        }

        for (profile in profileFiles) {
            val canonicalProfile = canonical(profile) ?: continue
            if (!Files.isRegularFile(canonicalProfile.toPath(), LinkOption.NOFOLLOW_LINKS)) continue
            val allowed = prefixCanonical.any { canonicalProfile.toPath().startsWith(it.toPath()) }
            if (!allowed) {
                warnings.add("Ignored profile outside Klyro-owned roots: ${profile.name}")
                continue
            }
            val text = try {
                val bytes = Files.newInputStream(canonicalProfile.toPath(), LinkOption.NOFOLLOW_LINKS).use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = input.read(chunk)
                        if (n < 0) break
                        if (n == 0) continue
                        total += n
                        if (total > MAX_PROFILE_BYTES) throw java.io.IOException("profile too large")
                        output.write(chunk, 0, n)
                    }
                    output.toByteArray()
                }
                String(bytes, StandardCharsets.UTF_8)
            } catch (e: Exception) {
                warnings.add("Unable to read profile ${profile.name}: ${e.message ?: "error"}")
                continue
            }
            val names = parseProfile(text)
            names.forEach { name ->
                available.add(name)
                if (name !in builtInIds && name !in discovered) {
                    discovered[name] = customEntry(name, "Defined in Klyro-owned ${profile.name}", origin = KlyroDevToolOrigin.DISCOVERED)
                }
            }
        }

        return Result(
            commands = discovered.values.sortedBy { it.label.lowercase(java.util.Locale.ROOT) },
            availableCommandNames = available,
            warnings = warnings
        )
    }

    /** Literal names only. Expansions are never interpreted. */
    fun parseProfile(text: String): Set<String> {
        if (text.isEmpty()) return emptySet()
        val result = sortedSetOf<String>()
        ALIAS.findAll(text).forEach { match -> result.add(match.groupValues[1]) }
        FUNCTION_DOT.findAll(text).forEach { match -> result.add(match.groupValues[1]) }
        FUNCTION_KEYWORD.findAll(text).forEach { match -> result.add(match.groupValues[1]) }
        return result
    }

    private fun customEntry(name: String, description: String, origin: KlyroDevToolOrigin) = KlyroDevToolEntry(
        id = name,
        label = name,
        template = name,
        description = description,
        category = KlyroDevToolsCatalog.CATEGORY_CUSTOM,
        argumentKind = KlyroDevToolArgumentKind.TEXT,
        argumentHint = "Optional argument (one value)",
        stateChanging = true,
        icon = "terminal",
        localizedDescriptions = emptyMap(),
        execution = KlyroDevToolExecution.CONFIRM_RUN,
        origin = origin
    )

    private fun canonical(file: File): File? = try { file.canonicalFile } catch (_: Exception) { null }
}
