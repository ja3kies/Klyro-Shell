package com.oryn.terminal.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oryn.terminal.updates.KlyroUpdateCandidate
import com.oryn.terminal.updates.UpdateChannel
import com.oryn.terminal.updates.UpdateLookup
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroUpdateCenter(
    installedVersion: String,
    channel: UpdateChannel,
    result: UpdateLookup?,
    checking: Boolean,
    downloading: Boolean,
    verifying: Boolean,
    installing: Boolean,
    progress: Float,
    lastChecked: Long?,
    downloaded: Boolean,
    error: String?,
    installMessage: String?,
    stale: Boolean,
    onChannel: (UpdateChannel) -> Unit,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onAction: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val busy = checking || downloading || installing
    val candidate = (result as? UpdateLookup.Available)?.candidate
    val published = candidate ?: (result as? UpdateLookup.AheadOfChannel)?.latest
        ?: (result as? UpdateLookup.Current)?.latest
    var expanded by remember(published?.version?.code, published?.commitSha) { mutableStateOf(false) }
    var linkError by remember { mutableStateOf(false) }
    fun openRelease(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            linkError = false
        } catch (_: Exception) { linkError = true }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Update center", style = MaterialTheme.typography.titleLarge,
            color = colors.foreground, fontWeight = FontWeight.SemiBold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            UpdateChannel.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = item == channel, onClick = { onChannel(item) }, enabled = !busy,
                    shape = SegmentedButtonDefaults.itemShape(index, UpdateChannel.entries.size),
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(item.label) }
            }
        }
        Text(if (channel == UpdateChannel.PREVIEW)
            "Cumulative development builds. Recent fixes and features, with possible regressions."
            else "Published stable builds. Choose Preview for earlier access.",
            color = colors.muted, style = MaterialTheme.typography.bodySmall)

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Installed", color = colors.muted, style = MaterialTheme.typography.labelMedium)
                Text(installedVersion, color = colors.foreground, style = MaterialTheme.typography.bodyLarge)
            }
            Text("ARM64", color = colors.muted, style = MaterialTheme.typography.labelMedium)
        }
        HorizontalDivider(color = colors.muted.copy(alpha = .18f))
        val status = when {
            checking -> "Checking for updates…"
            installing -> "Verifying installation…"
            verifying -> "Verifying package…"
            downloading -> "Downloading update…"
            stale -> "Refresh required"
            candidate != null && downloaded -> "Ready to install"
            candidate != null -> "Update available"
            result is UpdateLookup.AheadOfChannel -> "Installed version is newer"
            result is UpdateLookup.Current -> "Up to date"
            result == UpdateLookup.NonePublished -> "No release published"
            error != null -> "Check failed"
            else -> "Check for updates"
        }
        Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(status, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (!busy && !stale && (candidate != null || result is UpdateLookup.Current))
                    colors.readyInk else colors.foreground)
            published?.let {
                Text(it.version.name, color = colors.foreground, style = MaterialTheme.typography.bodyLarge)
                if (it.artifactSize > 0) Text(
                    android.text.format.Formatter.formatFileSize(context, it.artifactSize) + " · Signed APK",
                    color = colors.muted, style = MaterialTheme.typography.bodySmall)
            }
            if (result is UpdateLookup.AheadOfChannel && !stale)
                Text("This channel has an older version. Klyro will not downgrade or remove your data.",
                    color = colors.muted, style = MaterialTheme.typography.bodySmall)
            if (result == UpdateLookup.NonePublished && !stale)
                Text("No installable signed build was found on this channel.",
                    color = colors.muted, style = MaterialTheme.typography.bodySmall)
            if (checking) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent)
            if (downloading) {
                if (verifying) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent)
                else {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(),
                        color = colors.accent)
                    Text("${(progress * 100).toInt()}%", color = colors.muted,
                        style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text("Cancel download", color = colors.foreground)
                }
            }
        }
        if (candidate?.channel == UpdateChannel.PREVIEW && candidate.sourceBranch != null &&
            candidate.sourceBranch != com.oryn.terminal.updates.KlyroUpdatePolicy.branchOrMain(
                com.oryn.terminal.BuildConfig.UPDATE_BRANCH)) {
            KlyroInlineNotice("This update switches to the cumulative Preview and may not contain all installed features.")
        }
        if (candidate?.partialCheck == true) KlyroInlineNotice(
            "A signed build is available, but one Preview source could not be checked. Refresh to confirm the newest version.")
        error?.let { KlyroInlineNotice(it, isError = true) }
        installMessage?.let { KlyroInlineNotice(it) }
        if (candidate != null && !stale) {
            Button(onClick = onAction, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)) {
                Text(when {
                    installing -> "Verifying…"
                    verifying -> "Checking signature…"
                    downloading -> "Downloading…"
                    downloaded -> "Install update"
                    else -> "Download update"
                })
            }
        }
        OutlinedButton(onClick = onRefresh, enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
            shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
            Text(if (checking) "Checking…" else if (stale) "Retry / refresh" else "Check for updates")
        }
        Text(lastChecked?.let { "Last successful check · " + DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "Not checked in this session",
            color = colors.muted, style = MaterialTheme.typography.bodySmall)
        if (stale && published != null) Text("Previously retrieved build information",
            color = colors.warningInk, style = MaterialTheme.typography.labelMedium)
        if (published != null) {
            HorizontalDivider(color = colors.muted.copy(alpha = .18f))
            UpdateReleaseDetails(published, expanded, { expanded = !expanded }, ::openRelease)
        }
        TextButton(onClick = { openRelease("https://github.com/ja3kies/Klyro-Shell/releases") },
            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
            Text("Release history on GitHub", color = colors.foreground)
        }
        if (linkError) KlyroInlineNotice("No browser could open the release link.", isError = true)
    }
}

@Composable
private fun UpdateReleaseDetails(
    candidate: KlyroUpdateCandidate,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpen: (String) -> Unit
) {
    val colors = LocalKlyroColors.current
    Text("Changes in this build", color = colors.foreground,
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    val context = when (candidate.notesScope) {
        "sincePrevious" -> "Compared with the preceding published build" +
            (candidate.notesBaseSha?.let { " · " + it.take(7) } ?: "") + ". Not a comparison with your installed version."
        "recentHistory" -> "Recent source history. The previous publication could not be established."
        else -> if (candidate.channel == UpdateChannel.STABLE) "Notes published with this Stable release."
            else "Legacy release notes. The exact change range is not available."
    }
    Text(context, color = colors.muted, style = MaterialTheme.typography.bodySmall)
    candidate.changeCount?.let {
        Text("$it source commits", color = colors.muted, style = MaterialTheme.typography.labelMedium)
    }
    val lines = candidate.notes.lineSequence().map { it.trim().removePrefix("• ").removePrefix("- ") }
        .filter { it.isNotBlank() }.toList()
    if (lines.isEmpty()) Text("No release notes available.", color = colors.muted,
        style = MaterialTheme.typography.bodySmall)
    // Prefer actual product changes; keep all build commits available on demand.
    val product = lines.filterNot { it.startsWith("test:") || it.startsWith("test(") ||
        it.startsWith("docs:") || it.startsWith("docs(") || it.startsWith("chore:") ||
        it.startsWith("chore(") || it.startsWith("ci:") || it.startsWith("ci(") }
    (if (expanded) lines else product.ifEmpty { lines }.take(5)).forEach { line ->
        Text("• " + line, color = colors.foreground, style = MaterialTheme.typography.bodyMedium)
    }
    if (lines.size > 5 || product.isNotEmpty() && product.size != lines.size) TextButton(onClick = onExpand,
        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
        Text(if (expanded) "Show less" else "Show all changes (${lines.size})", color = colors.foreground)
    }
    HorizontalDivider(color = colors.muted.copy(alpha = .18f))
    Text("Build details", color = colors.foreground, style = MaterialTheme.typography.titleSmall)
    candidate.builtAt?.let {
        Text("Built · " + it.replace("T", " ").replace("+00:00", " UTC"),
            color = colors.muted, style = MaterialTheme.typography.bodySmall)
    }
    candidate.sourceBranch?.let { Text("Source · $it", color = colors.muted,
        style = MaterialTheme.typography.bodySmall) }
    candidate.commitSha?.let { sha ->
        TextButton(onClick = { onOpen("https://github.com/ja3kies/Klyro-Shell/commit/$sha") },
            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
            Text("Source commit · ${sha.take(7)}", color = colors.foreground)
        }
    }
    candidate.runId?.let { run ->
        TextButton(onClick = { onOpen("https://github.com/ja3kies/Klyro-Shell/actions/runs/$run") },
            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
            Text("Build & verification report", color = colors.foreground)
        }
    }
}
