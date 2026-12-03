package com.oryn.terminal.plugins

import android.content.Context
import com.oryn.terminal.session.TerminalSessionManager
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

internal enum class InstallableKind(val label: String) {
    EXTENSION("Klyro extensions"), PACKAGE("Packages")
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
    val entries = listOf(
        KlyroInstallable("workspace-report", "Workspace report",
            "See how many saved, running and finished sessions are in your workspace.",
            InstallableKind.EXTENSION, "Built into Klyro • Offline", "1.0"),
        pkg("ripgrep", "ripgrep", "Find text across a project with rg."),
        pkg("jq", "jq", "Inspect, filter and transform JSON from the terminal."),
        pkg("tree", "tree", "Show the structure of a directory at a glance."),
        pkg("file", "file", "Identify file types without relying on filename extensions."),
        pkg("nano", "GNU nano", "Edit text files directly in the terminal.")
    )

    private fun pkg(id: String, name: String, description: String) =
        KlyroInstallable(id, name, description, InstallableKind.PACKAGE, "Configured Termux package repository")
}

internal class KlyroCatalogRuntime(context: Context) {
    private val app = context.applicationContext
    private val manager by lazy { TerminalSessionManager(app) }
    private val preferences by lazy { app.getSharedPreferences("klyro_native_extensions", Context.MODE_PRIVATE) }

    fun packageVersions(): Map<String, String> {
        if (!manager.isRuntimeInstalled) return emptyMap()
        return KlyroInstallablePolicy.installedVersions(runPackage(null))
    }

    fun runtimeReady(): Boolean = manager.isRuntimeInstalled

    fun installPackage(id: String): String {
        runPackage(id)
        return packageVersions()[id]
            ?: throw IOException("The package manager did not report this package as installed.")
    }

    fun extensionEnabled(): Boolean = preferences.getBoolean("workspace-report", false)

    fun setExtensionEnabled(enabled: Boolean) {
        if (!preferences.edit().putBoolean("workspace-report", enabled).commit() || extensionEnabled() != enabled) {
            throw IOException("Klyro could not save the Workspace report setting.")
        }
    }

    private fun runPackage(installId: String?): String {
        val process = manager.newCatalogPackageProcess(installId).start()
        val captured = ByteArrayOutputStream()
        var readFailure: IOException? = null
        var tooMuchOutput = false
        val reader = thread(start = false, isDaemon = true, name = "klyro-package-output") {
            try {
                process.inputStream.use { input ->
                    val buffer = ByteArray(4096)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        val available = (256 * 1024 - captured.size()).coerceAtLeast(0)
                        if (count > available) tooMuchOutput = true
                        captured.write(buffer, 0, minOf(count, available))
                    }
                }
            } catch (error: IOException) {
                readFailure = error
            }
        }
        try {
            // No password or interactive prompts are accepted by the background installer.
            process.outputStream.close()
            reader.start()
            if (!process.waitFor(if (installId == null) 15L else 300L, TimeUnit.SECONDS)) {
                throw IOException("The Termux package operation timed out. Check installed packages before retrying.")
            }
            reader.join(2_000)
            if (reader.isAlive) throw IOException("The package manager did not finish producing a result.")
            readFailure?.let { throw it }
            if (process.exitValue() != 0) {
                throw IOException("Termux could not finish this operation. Check your connection and any active pkg operation.")
            }
            if (tooMuchOutput && installId == null) throw IOException("The installed package list is too large to verify.")
            return captured.toString(Charsets.UTF_8.name())
        } finally {
            if (process.isAlive) process.destroyForcibly()
            runCatching { process.inputStream.close() }
        }
    }
}
