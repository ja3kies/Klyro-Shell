package com.oryn.terminal.workspace

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AndroidProjectCheckTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun put(root: File, path: String, text: String = "fixture") =
        File(root, path).also { it.parentFile.mkdirs(); it.writeText(text) }

    @Test fun recognizesOrynLikeConfigurationAndPrivatePlatform() {
        val home = tmp.newFolder("home")
        val prefix = tmp.newFolder("prefix")
        val project = put(home, "projects/Oryn/settings.gradle.kts").parentFile
        put(project, "app/build.gradle.kts", "android {\n    compileSdk = 35\n}")
        put(project, "gradlew")
        put(project, "gradle/wrapper/gradle-wrapper.properties")
        put(project, "gradle/wrapper/gradle-wrapper.jar")
        put(home, "android-sdk/platforms/android-35/android.jar")
        put(prefix, "bin/java").setExecutable(true)
        put(prefix, "bin/javac").setExecutable(true)
        assertEquals(AndroidProjectCheck.Result(wrapper = true, jdk = true, compileSdk = 35, platform = true),
            AndroidProjectCheck.check(home, prefix, "projects/Oryn"))
    }

    @Test fun detectsTermuxOpenJdkWithVirtualAlternatives() {
        val home = tmp.newFolder("home")
        val prefix = tmp.newFolder("prefix")
        val project = put(home, "projects/Oryn/settings.gradle.kts").parentFile
        put(project, "app/build.gradle.kts", "android {\n    compileSdk = 35\n}")
        val markers = File(home, "java-was-run")
        val javaBin = "lib/jvm/java-17-openjdk/bin"
        val prefixBin = File(prefix, "bin").apply { mkdir() }
        val dpkgAlternatives = File(prefix, "etc/alternatives").apply { mkdirs() }
        val virtualPrefix = "/data/data/com.termux/files/usr"
        for (command in listOf("java", "javac")) {
            put(prefix, "$javaBin/$command", "#!/bin/sh\ntouch '${markers.path}'\n").setExecutable(true)
            Files.createSymbolicLink(File(prefixBin, command).toPath(),
                File("$virtualPrefix/etc/alternatives/$command").toPath())
            Files.createSymbolicLink(File(dpkgAlternatives, command).toPath(),
                File("$virtualPrefix/$javaBin/$command").toPath())
        }

        val result = AndroidProjectCheck.check(home, prefix, "projects/Oryn")
        assertTrue("The packaged JDK should count even if host-side alternatives cannot resolve", result.jdk)
        assertEquals(35, result.compileSdk)
        assertFalse("Finding Java must not report a missing SDK as installed", result.platform)
        assertFalse("Diagnostic must not execute Java or Javac", markers.exists())
    }

    @Test fun doesNotReportIncompleteOrExternalTermuxJdk() {
        val home = tmp.newFolder("home")
        val prefix = tmp.newFolder("prefix")
        val outside = tmp.newFolder("outside")
        put(home, "p/settings.gradle")
        val dir = "lib/jvm/java-17-openjdk/bin"
        put(prefix, "$dir/java").setExecutable(true)
        assertFalse(AndroidProjectCheck.check(home, prefix, "p").jdk)
        val external = put(outside, "javac").apply { setExecutable(true) }
        Files.createSymbolicLink(File(prefix, "$dir/javac").toPath(), external.toPath())
        assertFalse(AndroidProjectCheck.check(home, prefix, "p").jdk)
    }

    @Test fun doesNotGuessDynamicOrConflictingSdkAndChecksWrapperCompleteness() {
        val home = tmp.newFolder("home")
        val prefix = tmp.newFolder("prefix")
        val project = put(home, "p/settings.gradle").parentFile
        put(project, "app/build.gradle", "compileSdk libs.versions.sdk.get()")
        put(project, "gradlew")
        assertNull(AndroidProjectCheck.check(home, prefix, "p").compileSdk)
        assertFalse(AndroidProjectCheck.check(home, prefix, "p").wrapper)
        put(project, "app/build.gradle", "compileSdkVersion 35")
        put(project, "build.gradle", "compileSdkVersion(36)")
        assertNull(AndroidProjectCheck.check(home, prefix, "p").compileSdk)
    }

    @Test fun doesNotReadProjectsOrPlatformsOutsidePrivateLocations() {
        val home = tmp.newFolder("home")
        val prefix = tmp.newFolder("prefix")
        val elsewhere = tmp.newFolder("elsewhere")
        val project = put(home, "p/settings.gradle.kts").parentFile
        put(project, "app/build.gradle.kts", "compileSdk = 35")
        put(elsewhere, "platforms/android-35/android.jar")
        put(project, "local.properties", "sdk.dir=${elsewhere.absolutePath}")
        Files.createSymbolicLink(File(home, "linked").toPath(), elsewhere.toPath())
        assertFalse(AndroidProjectCheck.check(home, prefix, "p").platform)
        for (invalid in listOf("linked", "../elsewhere", elsewhere.absolutePath)) {
            assertEquals(AndroidProjectCheck.Problem.FOLDER, AndroidProjectCheck.check(home, prefix, invalid).problem)
        }
    }

    @Test fun acceptsVirtualPrivateSdkAndGroovyLiteralWithoutRunningFiles() {
        val home = tmp.newFolder("home")
        val prefix = tmp.newFolder("prefix")
        val project = put(home, "p/settings.gradle").parentFile
        put(project, "app/build.gradle", "compileSdkVersion(35) // value")
        put(project, "local.properties", "sdk.dir=/data/data/com.termux/files/home/my-sdk")
        put(home, "my-sdk/platforms/android-35/android.jar")
        val log = File(project, "would-be-created")
        put(project, "gradlew", "#!/bin/sh\ntouch '${log.absolutePath}'\n").setExecutable(true)
        assertTrue(AndroidProjectCheck.check(home, prefix, "p").platform)
        assertFalse(log.exists())
    }
}
