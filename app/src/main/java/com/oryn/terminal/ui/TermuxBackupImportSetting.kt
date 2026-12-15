package com.oryn.terminal.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oryn.terminal.R
import com.oryn.terminal.TermuxMigration
import com.oryn.terminal.core.OrynPaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun TermuxBackupImportSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progressNote by remember { mutableStateOf("Preparing import…") }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (busy) return@rememberLauncherForActivityResult
        busy = true
        progressNote = "Reading archive…"
        scope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    val paths = OrynPaths(
                        context.filesDir,
                        File(context.applicationInfo.nativeLibraryDir)
                    )
                    paths.prepareLayout()
                    var name = "termux-backup.tar.gz"
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) name = c.getString(0) ?: name
                    }
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        TermuxMigration.importArchive(input, name, paths.home) { msg ->
                            progressNote = msg
                        }
                    } ?: throw IOException("Cannot open selected archive")
                }
                status = "Imported ${report.importedFiles} files, ${report.importedDirs} folders" +
                    (if (report.skipped > 0) ", ${report.skipped} skipped" else "")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                status = "Import failed: ${e.message ?: "unknown error"}"
            } finally {
                busy = false
            }
        }
    }

    if (busy) {
        ImportLoadingDialog(
            title = "Importing Termux backup",
            message = progressNote
        )
    }

    SettingsRowLink(
        "Import Termux backup",
        if (busy) "Importing…" else (status ?: "Restore a .tar.gz / .zip backup into Kopa home."),
        R.drawable.hugeicons_download_01
    ) {
        if (!busy) {
            try {
                launcher.launch(arrayOf(
                    "application/gzip", "application/x-gzip", "application/x-gtar",
                    "application/x-compressed-tar", "application/x-tar", "application/zip",
                    "application/octet-stream", "*/*"
                ))
            } catch (_: Exception) {
                status = "Could not open file picker."
            }
        }
    }
}

@Composable
private fun ImportLoadingDialog(title: String, message: String) {
    val colors = LocalKlyroColors.current
    Dialog(
        onDismissRequest = { /* block dismiss while importing */ },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.sheet, RoundedCornerShape(KlyroUiMetrics.modalCorner))
                .padding(KlyroUiMetrics.spaceXl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
        ) {
            OrbitLoadingAnimation(
                accent = colors.accent,
                track = colors.muted.copy(alpha = 0.25f),
                modifier = Modifier.size(88.dp)
            )
            Spacer(Modifier.height(KlyroUiMetrics.spaceXs))
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.foreground)
            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}

/**
 * Creative loading animation: a soft pulsing ring with three orbiting dots.
 * No external dependency (pure Compose Canvas).
 */
@Composable
private fun OrbitLoadingAnimation(
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "kopa-import")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val sweep by transition.animateFloat(
        initialValue = 40f,
        targetValue = 220f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
        label = "sweep"
    )

    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val ringR = r * 0.72f

        // track ring
        drawCircle(color = track, radius = ringR, style = Stroke(width = r * 0.08f))

        // pulsing inner glow
        drawCircle(
            color = accent.copy(alpha = 0.10f),
            radius = ringR * 0.55f * pulse
        )
        drawCircle(
            color = accent.copy(alpha = 0.18f),
            radius = ringR * 0.30f * (2f - pulse)
        )

        // rotating arc
        drawArc(
            color = accent,
            startAngle = rotation,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - ringR, center.y - ringR),
            size = androidx.compose.ui.geometry.Size(ringR * 2, ringR * 2),
            style = Stroke(width = r * 0.10f, cap = StrokeCap.Round)
        )

        // orbiting dots
        val dotAngles = listOf(0f, 120f, 240f)
        dotAngles.forEachIndexed { i, base ->
            val angle = Math.toRadians((rotation + base).toDouble())
            val dotR = r * (0.10f - i * 0.015f)
            val x = center.x + cos(angle).toFloat() * ringR
            val y = center.y + sin(angle).toFloat() * ringR
            drawCircle(
                color = accent.copy(alpha = 0.35f + (i * 0.2f)),
                radius = dotR,
                center = Offset(x, y)
            )
        }
    }
}
