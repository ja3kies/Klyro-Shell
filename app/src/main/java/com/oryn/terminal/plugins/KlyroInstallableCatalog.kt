package com.oryn.terminal.plugins

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.oryn.terminal.plugins.KlyroPackageIndexPolicy.Operation
import com.oryn.terminal.session.TerminalSessionManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

internal enum class InstallableKind(val label: String) {
    EXTENSION("Extensions"), PACKAGE("Packages")
}

internal data class KlyroInstallable(
    val id: String,
    val name: String,
    val description: String,
    val kind: InstallableKind,
    val source: String,
    val version: String? = null
)

internal object KlyroInstallableCatalog {
    val extensions get() = KlyroTerminalPacks.entries.map { pack ->
        KlyroInstallable(pack.id, pack.name, pack.description, InstallableKind.EXTENSION, "Bundled · Offline", "1.0")
    } + KlyroInstallable("workspace-report", "Workspace report",
        "See running and finished sessions in this workspace.", InstallableKind.EXTENSION, "Built into Klyro · Offline", "1.0")

    val aiCli = listOf(
        pkg("codex", "Codex CLI", "Coding agent for the terminal."),
        pkg("aichat", "AIChat", "Chat with several AI providers from the terminal."),
        pkg("llama-cpp", "llama.cpp", "Run compatible GGUF models locally."),
        pkg("ollama", "Ollama", "Run compatible models locally.")
    )

    val featured = listOf(
        pkg("python", "Python", "Run Python programs in Private Termux."),
        pkg("gradle", "Gradle", "Build JVM projects. A compatible JDK is required; this does not set up the Android SDK."),
        pkg("openjdk-17", "OpenJDK 17", "Java Development Kit; does not include the Android SDK."),
        pkg("git", "Git", "Work with local and remote Git repositories."),
        pkg("nodejs", "Node.js", "Run JavaScript build tools and programs."),
        pkg("ripgrep", "ripgrep", "Find text across a project with rg."),
        pkg("jq", "jq", "Inspect, filter and transform JSON."),
        pkg("tree", "tree", "See a directory’s structure at a glance."),
        pkg("file", "file", "Identify file types without relying on filename extensions."),
        pkg("nano", "GNU nano", "Edit text files directly in the terminal.")
    ) + aiCli

    fun knownPackage(id: String?): KlyroInstallable? =
        featured.firstOrNull { it.id == id } ?: id?.let { key ->
            KlyroCliTools[key]?.let { pkg(it.id, it.name) }
        }

    fun pkg(id: String, name: String = id, description: String = "") =
        KlyroInstallable(id, name, description, InstallableKind.PACKAGE, "Private Termux APT")
}

internal enum class PackageIndexStatus {
    RUNTIME_UNAVAILABLE, MISSING, OFFLINE_NO_INDEX, OFFLINE_INDEX, STALE, CURRENT, UNTRUSTED_OR_UNAVAILABLE;
    val searchable get() = this == OFFLINE_INDEX || this == STALE || this == CURRENT
}

internal data class KlyroPackageSnapshot(
    val index: PackageIndexStatus,
    val installed: Map<String, String>,
    val versionsVerified: Boolean
)

internal enum class CompanionManager(val label: String) { NPM("npm"), PIP("pip") }

internal data class CompanionPackage(val name: String, val version: String)

internal data class CompanionInventory(
    val manager: CompanionManager,
    // Null means the manager did not return a usable list, not that it is empty.
    val packages: List<CompanionPackage>?
)

internal class KlyroCatalogRuntime(context: Context) {
    private val app = context.applicationContext
    private val manager by lazy { TerminalSessionManager(app) }
    private val preferences by lazy { app.getSharedPreferences("klyro_native_extensions", Context.MODE_PRIVATE) }

    fun packageVersions(): Map<String, String> =
        KlyroInstallablePolicy.installedVersions(runPackage(Operation.INSTALLED))

    fun companionInventory(): List<CompanionInventory> {
        if (!manager.isRuntimeInstalled) return emptyList()
        val bin = File(manager.paths.prefix, "bin")
        return listOf(
            Triple(CompanionManager.NPM, "npm", Operation.NPM_INSTALLED),
            Triple(CompanionManager.PIP, "python", Operation.PIP_INSTALLED)
        ).mapNotNull { (kind, executable, operation) ->
            if (!File(bin, executable).canExecute()) return@mapNotNull null
            val packages = try {
                parseCompanionPackages(kind, runPackage(operation))
            } catch (error: InterruptedException) {
                throw error
            } catch (_: Exception) {
                null
            }
            CompanionInventory(kind, packages)
        }
    }

    private fun parseCompanionPackages(kind: CompanionManager, output: String): List<CompanionPackage> {
        fun entry(name: String, version: String): CompanionPackage? {
            if (name.isBlank() || name.length > 150 || version.isBlank() || version.length > 100 ||
                name.any { it.isISOControl() } || version.any { it.isISOControl() }) return null
            return CompanionPackage(name, version)
        }
        val rows = when (kind) {
            CompanionManager.NPM -> {
                val dependencies = org.json.JSONObject(output).optJSONObject("dependencies")
                if (dependencies == null) emptyList()
                else dependencies.keys().asSequence().mapNotNull { name ->
                    dependencies.optJSONObject(name)?.optString("version")?.let { entry(name, it) }
                }.toList()
            }
            CompanionManager.PIP -> {
                val packages = org.json.JSONArray(output)
                (0 until packages.length()).mapNotNull { index ->
                    packages.optJSONObject(index)?.let { entry(it.optString("name"), it.optString("version")) }
                }
            }
        }
        return rows.distinctBy { it.name }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
    }

    private fun online(): Boolean {
        val network = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val current = network.activeNetwork ?: return false
        return network.getNetworkCapabilities(current)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun strictSourceOptions() {
        val etc = File(manager.paths.prefix, "etc/apt")
        val sources = File(etc, "sources.list.d").listFiles { f -> f.name.endsWith(".list") || f.name.endsWith(".sources") }
            .orEmpty().toList() + File(etc, "sources.list").let { if (it.isFile) listOf(it) else emptyList() }
        val override = Regex("""(?i)(?:trusted|allow-insecure|allow-weak|allow-downgrade-to-insecure)\s*[:=]\s*(?:yes|true|1)\b""")
        if (sources.size > 64 || sources.any { source ->
                !source.isFile || source.length() > 64 * 1024 ||
                    source.useLines { lines -> lines.any { line -> override.containsMatchIn(line.substringBefore('#')) } }
            }) {
            throw IOException("APT source trust is overridden; catalog safety could not be verified.")
        }
    }

    private fun signedIndexFiles(): List<File> {
        strictSourceOptions()
        val names = KlyroPackageIndexPolicy.indexTargets(runPackage(Operation.INDEXES))
        val directory = File(manager.paths.prefix, "var/lib/apt/lists").canonicalFile
        return names.mapNotNull { name ->
            val file = File(directory, name)
            if (!file.isFile) null
            else if (file.canonicalFile != file) throw IOException("APT returned a linked package index.")
            else file
        }
    }

    fun snapshot(): KlyroPackageSnapshot {
        if (!manager.isRuntimeInstalled) return KlyroPackageSnapshot(PackageIndexStatus.RUNTIME_UNAVAILABLE, emptyMap(), false)
        val versions = try { packageVersions() } catch (error: InterruptedException) {
            throw error
        } catch (_: Exception) {
            null
        }
        val files = try { signedIndexFiles() } catch (error: InterruptedException) {
            throw error
        } catch (_: Exception) {
            return KlyroPackageSnapshot(PackageIndexStatus.UNTRUSTED_OR_UNAVAILABLE, versions.orEmpty(), versions != null)
        }
        val connected = online()
        val status = when {
            files.isEmpty() && !connected -> PackageIndexStatus.OFFLINE_NO_INDEX
            files.isEmpty() -> PackageIndexStatus.MISSING
            !connected -> PackageIndexStatus.OFFLINE_INDEX
            files.any { System.currentTimeMillis() - it.lastModified() > TimeUnit.DAYS.toMillis(7) } ->
                PackageIndexStatus.STALE
            else -> PackageIndexStatus.CURRENT
        }
        return KlyroPackageSnapshot(status, versions.orEmpty(), versions != null)
    }

    fun search(query: String): List<KlyroInstallable> {
        if (KlyroPackageIndexPolicy.searchPattern(query) == null) return emptyList()
        if (signedIndexFiles().isEmpty()) throw IOException("Refresh the package index first.")
        return KlyroPackageIndexPolicy.searchResults(runPackage(Operation.SEARCH, query), 60).map { entry ->
            val known = KlyroInstallableCatalog.knownPackage(entry.id)
            if (known?.id == "gradle") known
            else KlyroInstallableCatalog.pkg(entry.id, known?.name ?: entry.id, entry.description)
        }
    }

    fun candidate(id: String): KlyroPackageIndexPolicy.Candidate? {
        if (signedIndexFiles().isEmpty()) return null
        return KlyroPackageIndexPolicy.indexedCandidate(id,
            runPackage(Operation.POLICY, id), runPackage(Operation.MADISON, id))
    }

    fun refresh() {
        if (!online()) throw KlyroPackageFailure(Operation.REFRESH, KlyroPackageFailure.Reason.NETWORK)
        strictSourceOptions()
        runPackage(Operation.REFRESH)
        if (signedIndexFiles().isEmpty()) throw KlyroPackageFailure(Operation.REFRESH, KlyroPackageFailure.Reason.TRUST)
    }

    fun installPackage(selected: KlyroPackageIndexPolicy.Candidate): String {
        if (!online()) throw IOException("No network connection. Nothing was installed.")
        val actual = candidate(selected.id)
        if (actual == null || actual.version != selected.version || actual.source != selected.source) {
            throw KlyroPackageFailure(Operation.INSTALL, KlyroPackageFailure.Reason.INDEX)
        }
        val before = packageVersions()[selected.id]
        if (before == selected.version) return before
        if (before != null) throw IOException("This package is already installed. Use Update all in Installed packages.")
        runPackage(Operation.INSTALL, selected.id, selected.version)
        KlyroPackageProgress.verifying()
        if (packageVersions()[selected.id] != selected.version) {
            throw IOException("Termux did not verify the requested installation.")
        }
        return selected.version
    }

    fun upgradeInstalledPackages(): Int {
        refresh()
        val before = packageVersions()
        if (before.isEmpty()) return 0
        KlyroPackageProgress.checking()
        if (signedIndexFiles().isEmpty()) throw KlyroPackageFailure(Operation.UPGRADE, KlyroPackageFailure.Reason.TRUST)
        runPackage(Operation.UPGRADE)
        KlyroPackageProgress.verifying()
        val after = packageVersions()
        if (!after.keys.containsAll(before.keys)) {
            throw KlyroPackageFailure(Operation.UPGRADE, KlyroPackageFailure.Reason.CONFIGURATION)
        }
        return before.count { (id, version) -> after[id] != version }
    }

    fun extensionEnabled(): Boolean = preferences.getBoolean("workspace-report", false)

    fun setExtensionEnabled(enabled: Boolean) {
        if (!preferences.edit().putBoolean("workspace-report", enabled).commit() || extensionEnabled() != enabled) {
            throw IOException("Klyro could not save the Workspace report setting.")
        }
    }

    private fun runPackage(operation: Operation, value: String? = null, version: String? = null): String {
        val process = manager.newCatalogPackageProcess(operation, value, version).start()
        val captured = ByteArrayOutputStream()
        val tail = ByteArray(16 * 1024)
        var tailSize = 0L
        var readFailure: IOException? = null
        var tooMuchOutput = false
        val reader = thread(start = false, isDaemon = true, name = "klyro-package-output") {
            try {
                val statusLine = ByteArray(1024)
                var statusLength = 0
                var skipStatusLine = false
                process.inputStream.use { input ->
                    val buffer = ByteArray(4096)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        val available = (256 * 1024 - captured.size()).coerceAtLeast(0)
                        if (count > available) tooMuchOutput = true
                        captured.write(buffer, 0, minOf(count, available))
                        if (operation == Operation.INSTALL || operation == Operation.UPGRADE) {
                            for (i in 0 until count) {
                                val byte = buffer[i]
                                if (byte == '\n'.code.toByte() || byte == '\r'.code.toByte()) {
                                    if (!skipStatusLine && statusLength > 0) {
                                        KlyroPackageProgress.statusLine(String(statusLine, 0, statusLength, Charsets.UTF_8))
                                    }
                                    statusLength = 0
                                    skipStatusLine = false
                                } else if (statusLength < statusLine.size) {
                                    statusLine[statusLength++] = byte
                                } else skipStatusLine = true
                            }
                        }
                        if (operation == Operation.INSTALL || operation == Operation.UPGRADE || operation == Operation.REFRESH) {
                            val start = (tailSize % tail.size).toInt()
                            val first = minOf(count, tail.size - start)
                            buffer.copyInto(tail, start, 0, first)
                            if (first < count) buffer.copyInto(tail, 0, first, count)
                            tailSize += count
                        }
                    }
                }
            } catch (error: IOException) {
                readFailure = error
            }
        }
        try {
            process.outputStream.close()
            reader.start()
            val timeout = when (operation) {
                Operation.INSTALL, Operation.UPGRADE -> 600L
                Operation.REFRESH -> 120L
                else -> 12L
            }
            if (!process.waitFor(timeout, TimeUnit.SECONDS)) {
                throw KlyroPackageFailure(operation, KlyroPackageFailure.Reason.TIMEOUT)
            }
            reader.join(2_000)
            if (reader.isAlive) throw IOException("The package manager did not finish producing a result.")
            readFailure?.let { throw it }
            val output = captured.toString(Charsets.UTF_8.name())
            if (process.exitValue() != 0) {
                val tailStart = (tailSize % tail.size).toInt()
                val diagnostic = if (tooMuchOutput && tailSize > tail.size)
                    String(tail, tailStart, tail.size - tailStart, Charsets.UTF_8) +
                        String(tail, 0, tailStart, Charsets.UTF_8) else output
                throw KlyroPackageFailure(operation, KlyroPackageFailure.classify(diagnostic), process.exitValue())
            }
            if (!tooMuchOutput || operation == Operation.INSTALL || operation == Operation.UPGRADE || operation == Operation.REFRESH) return output
            if (operation == Operation.SEARCH) return output.substringBeforeLast('\n', "")
            throw IOException("The Termux response is too large to verify.")
        } finally {
            if (process.isAlive) process.destroyForcibly()
            runCatching { process.inputStream.close() }
        }
    }
}
