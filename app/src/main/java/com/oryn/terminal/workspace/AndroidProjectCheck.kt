package com.oryn.terminal.workspace

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.PosixFilePermission.OWNER_EXECUTE

/** Read-only snapshot of an explicitly named directory in Klyro's private runtime. */
internal object AndroidProjectCheck {
    enum class Problem { FOLDER, NOT_GRADLE }
    data class Result(
        val problem: Problem? = null,
        val wrapper: Boolean = false,
        val gradle: Boolean = false,
        val jdk: Boolean = false,
        val compileSdk: Int? = null,
        val platform: Boolean = false
    )

    fun check(home: File, prefix: File, folder: String): Result {
        val root = relativeDirectory(home, folder) ?: return Result(Problem.FOLDER)
        fun exists(path: String) = regular(root, path) != null
        if (!exists("settings.gradle.kts") && !exists("settings.gradle") &&
            !exists("build.gradle.kts") && !exists("build.gradle")) return Result(Problem.NOT_GRADLE)

        // Only recognize a common literal declaration. Don't interpret Groovy, Kotlin, or version catalogs.
        val sdks = listOf("app/build.gradle.kts", "app/build.gradle", "build.gradle.kts", "build.gradle")
            .mapNotNull { read(root, it) }
            .flatMap { LITERAL_SDK.findAll(it).mapNotNull { m -> m.groupValues[1].toIntOrNull() }.toList() }
            .distinct()
        val sdk = sdks.singleOrNull()
        val specified = read(root, "local.properties")?.lineSequence()
            ?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter('=')?.trim()
        val roots = if (specified == null) {
            listOfNotNull(relativeDirectory(home, "android-sdk"), relativeDirectory(home, "Android/Sdk"))
        } else {
            // The virtual HOME/PREFIX are bindings, not the standalone Termux installation.
            listOfNotNull(when {
                specified.startsWith(VIRTUAL_HOME) -> relativeDirectory(home, specified.removePrefix(VIRTUAL_HOME))
                specified.startsWith(VIRTUAL_PREFIX) -> relativeDirectory(prefix, specified.removePrefix(VIRTUAL_PREFIX))
                specified.startsWith(home.absolutePath + "/") ->
                    relativeDirectory(home, specified.removePrefix(home.absolutePath + "/"))
                specified.startsWith(prefix.absolutePath + "/") ->
                    relativeDirectory(prefix, specified.removePrefix(prefix.absolutePath + "/"))
                !specified.startsWith("/") -> relativeDirectory(root, specified)
                else -> null
            })
        }
        return Result(
            wrapper = exists("gradlew") && exists("gradle/wrapper/gradle-wrapper.properties") &&
                exists("gradle/wrapper/gradle-wrapper.jar"),
            gradle = executable(prefix, "gradle"),
            jdk = packagedJdk(prefix) || (executable(prefix, "java") && executable(prefix, "javac")),
            compileSdk = sdk,
            platform = sdk != null && roots.any { regular(it, "platforms/android-$sdk/android.jar") != null }
        )
    }

    private fun relativeDirectory(root: File, path: String): File? {
        val segments = path.split('/')
        if (path.length !in 1..512 || segments.any { it.isBlank() || it == "." || it == ".." ||
                it.any { c -> c.isISOControl() || c == '\\' } }) return null
        return runCatching { exact(root, path)?.takeIf { Files.isDirectory(it.toPath(), NOFOLLOW_LINKS) } }.getOrNull()
    }

    private fun exact(root: File, relative: String): File? =
        File(root, relative).absoluteFile.let { it.takeIf { f -> f.canonicalFile == f && f.toPath().startsWith(root.toPath()) } }

    private fun regular(root: File, relative: String): File? = runCatching {
        exact(root, relative)?.takeIf { Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS) && it.length() > 0 }
    }.getOrNull()

    private fun read(root: File, relative: String): String? = runCatching {
        val file = regular(root, relative) ?: return null
        Files.newInputStream(file.toPath(), NOFOLLOW_LINKS).use { input ->
            val bytes = ByteArray(MAX_TEXT + 1)
            var size = 0
            while (size < bytes.size) {
                val count = input.read(bytes, size, bytes.size - size)
                if (count < 0) break
                size += count
            }
            if (size <= MAX_TEXT) String(bytes, 0, size, Charsets.UTF_8) else null
        }
    }.getOrNull()

    private fun packagedJdk(prefix: File): Boolean = listOf(17, 21).any { version ->
        // Termux alternatives can point at the guest prefix, which the app-side
        // file check cannot resolve. Inspect the packaged files without starting Java.
        val bin = "lib/jvm/java-$version-openjdk/bin"
        listOf("java", "javac").all { name ->
            regular(prefix, "$bin/$name")?.let { file ->
                runCatching { OWNER_EXECUTE in Files.getPosixFilePermissions(file.toPath(), NOFOLLOW_LINKS) }
                    .getOrDefault(false)
            } == true
        }
    }

    private fun executable(prefix: File, name: String): Boolean = runCatching {
        val target = File(prefix, "bin/$name").canonicalFile
        target.toPath().startsWith(prefix.toPath()) && target.isFile && target.canExecute()
    }.getOrDefault(false)

    private const val VIRTUAL_HOME = "/data/data/com.termux/files/home/"
    private const val VIRTUAL_PREFIX = "/data/data/com.termux/files/usr/"
    private const val MAX_TEXT = 64 * 1024
    private val LITERAL_SDK = Regex("""(?m)^\h*(?:compileSdk(?:Version)?)\h*(?:=\h*|\(\h*|\h+)([0-9]{1,3})\h*\)?\h*(?://[^\r\n]*)?$""")
}
