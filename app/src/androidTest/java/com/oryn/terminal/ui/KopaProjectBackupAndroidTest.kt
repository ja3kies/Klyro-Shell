package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import com.oryn.terminal.workspace.KopaProjectBackup
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.SecureDirectoryStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KopaProjectBackupAndroidTest {
    @get:Rule val ui = createComposeRule()

    @Test fun actionsAreGatedByProjectSelectionAndArchiveReview() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.setContent { MaterialTheme { KopaProjectBackupSetting() } }
        ui.onNodeWithTag("kopa-project-backup").assertExists()
        ui.onNodeWithText(context.getString(R.string.kopa_project_preview_export)).assertIsNotEnabled()
        ui.onNodeWithText(context.getString(R.string.kopa_project_save_file)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.kopa_project_confirm_restore)).assertDoesNotExist()
    }

    @Test fun appPrivateFilesystemSupportsSecureProjectReadsAndRestores() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = Files.createTempDirectory(context.cacheDir.canonicalFile.toPath(), "kopa-provider-test-")
        try {
            val home = Files.createDirectory(root.resolve("home"))
            val cache = Files.createDirectory(root.resolve("cache"))
            val restores = Files.createDirectory(root.resolve("restores"))
            Files.newDirectoryStream(home).use { stream ->
                assertTrue("Android filesystem cannot perform descriptor-relative project reads",
                    stream is SecureDirectoryStream<*>)
            }
            val project = Files.createDirectories(home.resolve("projects/Demo"))
            Files.write(project.resolve("README.md"), "# Test".toByteArray())
            val manifest = Files.createDirectories(project.resolve("app/src/main")).resolve("AndroidManifest.xml")
            val contents = "<manifest />"
            Files.write(manifest, contents.toByteArray())
            val archive = ByteArrayOutputStream()
            KopaProjectBackup.exportProject(home, "Demo", cache, archive)
            val bytes = archive.toByteArray()
            val reviewed = KopaProjectBackup.preview(ByteArrayInputStream(bytes))
            val restored = KopaProjectBackup.restore(ByteArrayInputStream(bytes), reviewed, cache, restores, "Demo")
            assertEquals("# Test", Files.readAllBytes(restored.resolve("README.md")).decodeToString())
            assertEquals(contents, Files.readAllBytes(restored.resolve("app/src/main/AndroidManifest.xml")).decodeToString())
            assertEquals(listOf("README.md", "app/src/main/AndroidManifest.xml"), reviewed.files.map { it.path })
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
