package com.oryn.terminal.ui

import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.KlyroOpenTextActivity
import com.oryn.terminal.KlyroOpenTextScreen
import com.oryn.terminal.OpenTextState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class KlyroOpenTextUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun androidOffersKlyroForContentSourceFilesWithoutClaimingImagesOrWeb() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        fun matches(url: String, mime: String): Boolean {
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), mime).setPackage(app.packageName)
            return app.packageManager.queryIntentActivities(view, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                .any { it.activityInfo.targetActivity == KlyroOpenTextActivity::class.java.name }
        }
        assertTrue(matches("content://example.files/Demo.kt", "text/x-kotlin"))
        assertTrue(matches("content://example.files/Demo.kt", "application/octet-stream"))
        assertFalse(matches("content://example.files/picture.png", "image/png"))
        assertFalse(matches("https://example.test/hello.kt", "text/plain"))
    }

    @SdkSuppress(minSdkVersion = 29)
    @Test fun grantedDownloadOpensInKlyroWithoutChangingItsBytes() {
        check(Build.VERSION.SDK_INT >= 29)
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = app.contentResolver
        val file = "KlyroFixt-${System.nanoTime()}.kt"
        val body = """fun main() = println("Preview only")"""
        val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        }))
        val readGrant = Intent.FLAG_GRANT_READ_URI_PERMISSION
        try {
            requireNotNull(resolver.openOutputStream(uri)).use { it.write(body.toByteArray(Charsets.UTF_8)) }
            app.grantUriPermission(app.packageName, uri, readGrant)
            val open = Intent(Intent.ACTION_VIEW).setPackage(app.packageName)
                .setDataAndType(uri, "application/octet-stream")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or readGrant)
            val alias = app.packageManager.queryIntentActivities(
                open, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
            ).single { it.activityInfo.targetActivity == KlyroOpenTextActivity::class.java.name }.activityInfo
            app.startActivity(open.setComponent(ComponentName(alias.packageName, alias.name)))
            ui.waitUntil(10_000) {
                ui.onAllNodes(hasTestTag("open-file-content"))
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            ui.onNodeWithText(body).assertIsDisplayed()
            ui.onNodeWithTag("close-open-file").performClick()
            val originalBytes = requireNotNull(resolver.openInputStream(uri))
                .use { String(it.readBytes(), Charsets.UTF_8) }
            assertEquals(body, originalBytes)
        } finally {
            app.revokeUriPermission(uri, readGrant)
            resolver.delete(uri, null, null)
        }
    }

    @Test fun showsSourceLiterallyAndClosesWithoutLaunchingATerminal() {
        val closes = AtomicInteger()
        val literal = "fun main() = println(\"<b>texte</b>\")"
        ui.setContent { MaterialTheme {
            KlyroOpenTextScreen(OpenTextState.Ready("Demo.kt", literal), onClose = { closes.incrementAndGet() })
        } }
        ui.onNodeWithText("Demo.kt").assertIsDisplayed()
        ui.onNodeWithText(literal).assertIsDisplayed()
        ui.onNodeWithTag("close-open-file").performClick()
        assertEquals(1, closes.get())
    }
}
