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
        val roots = mutableListOf<File>()
        roots.add(File(homeCanonical, "bin"))
        val configDev = File(homeCanonical, ".config/dev")
        roots.add(configDev)
        val profileFiles = mutableListOf(File(homeCanonical, ".zshrc"), File(homeCanonical, ".bashrc"))
        val prefixes = mutableListOf<File>(homeCanonical)
        prefix?.let { prefixes.add(it) }
        return discover(scanRoots = roots, profileFiles = profileFiles, prefixes = prefixes, configRoot = configDev)
    }

    fun discover(
        scanRoots: List<File>,
        profileFiles: List<File>,
        prefixes: List<File>,
        configRoot: File? = null
    ): Result {
        val warnings = mutableListOf<String>()
        val available = mutableSetOf<String>()
        val discovered = linkedMapOf<String, KlyroDevToolEntry>()
        val profiles = LinkedHashSet(profileFiles)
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

        val binRoots = prefixCanonical.map { File(it, "bin") }.toSet()
        fun scan(root: File, depth: Int, inspectProfiles: Boolean) {
            val canonicalRoot = canonical(root) ?: return
            // Roots are constructed from canonical HOME/PREFIX. Reject redirected
            // path components; Files.walk does not follow nested links by default.
            if (canonicalRoot != root.absoluteFile || !Files.isDirectory(root.toPath(), LinkOption.NOFOLLOW_LINKS)) return
            try {
                Files.walk(root.toPath(), depth).use { paths ->
                    val entries = paths.skip(1).iterator()
                    var visited = 0
                    while (entries.hasNext()) {
                        if (visited++ == MAX_SCAN_ENTRIES) {
                            warnings.add("Scan root ${root.name} truncated at $MAX_SCAN_ENTRIES entries")
                            break
                        }
                        val path = entries.next()
                        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                            if (root in binRoots && path.parent == root.toPath() && Files.isSymbolicLink(path)) acceptExecutable(path.toFile(), canonicalRoot)
                            continue
                        }
                        val file = path.toFile()
                        acceptExecutable(file, canonicalRoot)
                        if (inspectProfiles) profiles.add(file)
                    }
                }
            } catch (e: Exception) {
                warnings.add("Unable to scan ${root.name}: ${e.message ?: "error"}")
            }
        }
        scanRoots.distinct().forEach { scan(it, Int.MAX_VALUE, it == configRoot) }
        binRoots.filterNot { it in scanRoots }
            .forEach { scan(it, 1, false) }

        for (profile in profiles) {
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
        stateChanging = true,
        icon = "terminal",
        localizedDescriptions = emptyMap(),
        execution = KlyroDevToolExecution.CONFIRM_RUN,
        origin = origin
    )

    private fun canonical(file: File): File? = try { file.canonicalFile } catch (_: Exception) { null }
}
