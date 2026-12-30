package com.oryn.terminal.ui

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oryn.terminal.BuildConfig
import com.oryn.terminal.R
import com.oryn.terminal.rememberHomeMotionEnabled
import com.oryn.terminal.updates.KlyroUpdateAutomationPolicy
import com.oryn.terminal.updates.KlyroUpdatePolicy
import com.oryn.terminal.updates.UpdateChannel
import com.oryn.terminal.updates.UpdateLookup
import com.oryn.terminal.updates.UpdateNoteKind
import com.oryn.terminal.updates.UpdateReleaseInfo
import com.oryn.terminal.updates.isStableHistoryTag
import com.oryn.terminal.updates.updateHighlights
import java.text.DateFormat
import java.time.Instant
import java.util.Date

@Composable
internal fun KlyroUpdateCenter(
    installedVersion: String,
    channel: UpdateChannel,
    result: UpdateLookup?,
    checking: Boolean,
    downloading: Boolean,
    verifying: Boolean,
    installing: Boolean,
    progress: Float?,
    lastChecked: Long?,
    downloaded: Boolean,
    error: String?,
    installMessage: String?,
    stale: Boolean,
    onChannel: (UpdateChannel) -> Unit,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onAction: () -> Unit,
    bytesReceived: Long = 0,
    bytesExpected: Long = -1,
    showingHistory: Boolean = false,
    onHistory: () -> Unit = {},
    releaseHistory: List<UpdateReleaseInfo> = emptyList(),
    historyLoading: Boolean = false,
    historyFailed: Boolean = false,
    onRetryHistory: () -> Unit = {},
     previewOptedIn: Boolean = false,
     previewPreferenceEnabled: Boolean = true,
     onPreviewOptIn: (Boolean) -> Unit = {},
     betaOptedIn: Boolean = false,
     betaPreferenceEnabled: Boolean = true,
     onBetaOptIn: (Boolean) -> Unit = {},
     awaitingInstaller: Boolean = false,
     skipped: Boolean = false,
     onSkip: () -> Unit = {},
     automaticChecks: Boolean = true,
     automaticDownload: Boolean = false,
     onAutomaticChecks: (Boolean) -> Unit = {},
     onAutomaticDownload: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = LocalKlyroColors.current
    val busy = checking || downloading || installing
    val effectiveChannel = if (betaOptedIn) channel else UpdateChannel.STABLE
    val scopedResult = result?.takeIf { it.published()?.channel?.let { it == effectiveChannel } != false }
    val candidate = (scopedResult as? UpdateLookup.Available)?.candidate
    val published = scopedResult?.published()
    val channelLabel = stringResource(R.string.updates_channel_a11y)
    val motion = rememberHomeMotionEnabled()
    var linkError by remember { mutableStateOf(false) }
    fun openRelease(url: String) {
        linkError = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.isFailure
    }
    LaunchedEffect(
        candidate, automaticDownload, downloaded, checking, downloading, verifying, installing,
        awaitingInstaller, stale, effectiveChannel, previewOptedIn
    ) {
        val shouldDownload = KlyroUpdateAutomationPolicy.shouldDownload(
            automaticDownload = automaticDownload,
            candidatePresent = candidate != null,
            candidateChannelPermitted = candidate?.channel != UpdateChannel.PREVIEW || previewOptedIn,
            candidateComplete = candidate?.partialCheck != true,
            alreadyDownloaded = downloaded,
            checking = checking,
            downloading = downloading,
            verifying = verifying,
            installing = installing,
            awaitingInstallerReturn = awaitingInstaller,
            stale = stale
        ) && candidate?.channel == effectiveChannel
        if (shouldDownload) onAction()
    }

    val paneContent: @Composable (Boolean) -> Unit = { history ->
        Column(Modifier.fillMaxWidth().testTag(if (history) "klyro-update-history" else "klyro-update-overview"),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (history) {
                KlyroUpdateHistory(effectiveChannel, releaseHistory.filter { it.channel == effectiveChannel },
                    historyLoading, historyFailed, onRetryHistory, ::openRelease, betaOptedIn)
            } else {
                 // Channel choice stays compact: beta is an explicit opt-in, not the default.
                 KlyroBetaOptInSwitch(betaOptedIn, betaPreferenceEnabled, onBetaOptIn)
                 KlyroAnimatedSwitchRow(
                     title = "Check automatically",
                     subtitle = "Check when App Updates opens and periodically while it is open.",
                     checked = automaticChecks,
                     motionEnabled = motion,
                     onCheckedChange = onAutomaticChecks
                 )
                 KlyroAnimatedSwitchRow(
                     title = "Download automatically",
                     subtitle = "Download and verify updates; installation still requires confirmation.",
                     checked = automaticDownload,
                     motionEnabled = motion,
                     onCheckedChange = onAutomaticDownload
                 )
                 if (betaOptedIn || previewOptedIn) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().semantics { contentDescription = channelLabel }) {
                        UpdateChannel.entries.forEachIndexed { index, item ->
                            SegmentedButton(
                                selected = item == effectiveChannel, onClick = { onChannel(item) },
                                enabled = !busy && !awaitingInstaller,
                                shape = SegmentedButtonDefaults.itemShape(index, UpdateChannel.entries.size),
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                            ) { Text(item.label) }
                        }
                    }
                }
                Text(stringResource(if (effectiveChannel == UpdateChannel.BETA) R.string.updates_beta_hint else R.string.updates_stable_hint),
                    color = colors.muted, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = colors.muted.copy(alpha = .18f))
                val status = when {
                    checking -> R.string.work_update_check
                    installing -> R.string.work_update_install
                    verifying -> R.string.work_update_verify
                    downloading -> R.string.work_update_download
                    stale && published == null && error != null -> R.string.updates_check_error
                    stale || candidate?.partialCheck == true -> R.string.updates_stale
                    candidate != null && downloaded -> R.string.updates_ready
                    candidate != null -> R.string.updates_available
                    scopedResult is UpdateLookup.AheadOfChannel -> R.string.updates_ahead
                    scopedResult is UpdateLookup.Current -> R.string.updates_current
                    scopedResult == UpdateLookup.NonePublished -> R.string.updates_not_published
                    error != null -> R.string.updates_check_error
                    else -> R.string.updates_unchecked
                }
                UpdateStatus(
                    status = stringResource(status),
                    installedVersion = installedVersion,
                    publishedVersion = published?.version?.name.takeIf { candidate == null || busy },
                    publishedSize = published?.artifactSize ?: 0,
                    sourceBranch = candidate?.sourceBranch,
                    commitSha = candidate?.commitSha,
                    busy = busy,
                    positive = !stale && (candidate != null && !candidate.partialCheck || scopedResult is UpdateLookup.Current),
                    progress = progress.takeIf { downloading && !verifying },
                    bytesReceived = bytesReceived.takeIf { downloading && !verifying } ?: 0,
                    bytesExpected = bytesExpected
                )
                when {
                    scopedResult is UpdateLookup.AheadOfChannel && !stale ->
                        UpdateHint(stringResource(R.string.updates_ahead_hint))
                    scopedResult == UpdateLookup.NonePublished && !stale ->
                        UpdateHint(stringResource(R.string.updates_not_published_hint))
                    published != null && stale ->
                        UpdateHint(stringResource(R.string.updates_stale_hint))
                }
                if (candidate?.channel == UpdateChannel.BETA && candidate.sourceBranch != null &&
                    candidate.sourceBranch != KlyroUpdatePolicy.branchOrMain(BuildConfig.UPDATE_BRANCH)) {
                    KlyroInlineNotice(stringResource(R.string.updates_switch_beta))
                }
                if (candidate?.partialCheck == true) {
                    KlyroInlineNotice(stringResource(R.string.updates_partial_beta))
                }
                error?.let { KlyroInlineNotice(it, isError = true) }
                installMessage?.let { KlyroInlineNotice(it) }

                if (downloading && !verifying) {
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text(stringResource(R.string.updates_cancel), color = colors.foreground)
                    }
                }
                if (!busy && !awaitingInstaller) {
                    // Highlights precede the decision, rather than hiding behind the download action.
                    if (candidate != null) {
                        HorizontalDivider(color = colors.muted.copy(alpha = .18f))
                        UpdateReleaseNotes(candidate.releaseInfo())
                    }
                    val canInstall = candidate != null && !stale && !candidate.partialCheck
                    val action = when {
                        canInstall && downloaded -> R.string.updates_install
                        canInstall -> R.string.updates_download
                        stale || error != null || candidate?.partialCheck == true -> R.string.updates_retry
                        else -> R.string.updates_check
                    }
                    UpdatePrimaryButton(stringResource(action), if (canInstall) onAction else onRefresh)
                    if (canInstall) {
                        TextButton(onClick = onRefresh,
                            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = KlyroUiMetrics.minTouch)) {
                            Text(stringResource(R.string.updates_recheck_label), color = colors.foreground)
                        }
                    }
                    if (candidate != null && !skipped) {
                        TextButton(onClick = onSkip,
                            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = KlyroUiMetrics.minTouch)) {
                            Text(stringResource(R.string.updates_skip_version), color = colors.foreground)
                        }
                    }
                    if (skipped) {
                        UpdateHint(stringResource(R.string.updates_version_skipped))
                    }
                }
                // An entry into history never interrupts a live download or verification.
                if (!busy) {
                    UpdateHistoryLink(onHistory, Modifier.align(Alignment.CenterHorizontally))
                }
                UpdateHint(lastChecked?.let {
                    stringResource(R.string.updates_checked_at, formatUpdateDate(it))
                } ?: stringResource(R.string.updates_no_date))
            }
            if (linkError) KlyroInlineNotice(stringResource(R.string.updates_no_browser), isError = true)
        }
    }
    if (motion) {
        Crossfade(showingHistory, animationSpec = tween(130), label = "Update section", content = paneContent)
    } else {
        paneContent(showingHistory)
    }
}

@Composable
private fun KlyroBetaOptInSwitch(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalKlyroColors.current
    Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
        .testTag("klyro-beta-opt-in")
        .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.updates_beta_opt_in), color = colors.foreground,
                style = MaterialTheme.typography.titleSmall)
            UpdateHint(stringResource(R.string.updates_beta_opt_in_details))
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun UpdateStatus(
    status: String,
    installedVersion: String,
    publishedVersion: String?,
    publishedSize: Long,
    sourceBranch: String? = null,
    commitSha: String? = null,
    busy: Boolean,
    positive: Boolean,
    progress: Float?,
    bytesReceived: Long,
    bytesExpected: Long
) {
    val context = LocalContext.current
    val colors = LocalKlyroColors.current
    // Technical values, not the surrounding copy, borrow the terminal's type.
    Surface(
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (busy) {
                val detail = if (bytesReceived > 0) {
                    val received = Formatter.formatFileSize(context, bytesReceived)
                    if (bytesExpected > 0) stringResource(R.string.work_update_bytes, received, Formatter.formatFileSize(context, bytesExpected))
                    else stringResource(R.string.work_update_received, received)
                } else null
                KlyroWorkProgress(status, fraction = progress, detail = detail)
            } else {
                Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (positive) colors.readyInk else colors.foreground,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            publishedVersion?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.updates_installed_build, installedVersion),
                        style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = colors.muted)
                    Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
                        tint = colors.muted, modifier = Modifier.size(14.dp))
                    Text(it, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, color = colors.foreground)
                }
            } ?: Text(stringResource(R.string.updates_installed_build, installedVersion),
                style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = colors.muted)
            if (!busy && (sourceBranch != null || commitSha != null)) {
                val branch = sourceBranch ?: "main"
                val sha = commitSha?.take(7) ?: ""
                UpdateHint(stringResource(R.string.updates_source, branch, sha.ifBlank { "-" }))
            }
            if (!busy && publishedSize > 0) {
                UpdateHint(stringResource(R.string.updates_signed_size, Formatter.formatFileSize(context, publishedSize)))
            }
        }

    }
}

@Composable
private fun KlyroUpdateHistory(
    channel: UpdateChannel,
    releases: List<UpdateReleaseInfo>,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit,
    betaOptedIn: Boolean
) {
    val colors = LocalKlyroColors.current
    var expanded by rememberSaveable(channel) { mutableStateOf<String?>(null) }
    Text(channel.label, color = colors.foreground, fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.titleMedium)
    UpdateHint(stringResource(if (channel == UpdateChannel.BETA) R.string.updates_history_beta
        else R.string.updates_history_stable))
    if (loading) KlyroWorkProgress(stringResource(R.string.updates_history_wait))
    if (failed) {
        KlyroInlineNotice(stringResource(R.string.updates_history_error), isError = true)
        KlyroSecondaryButton(onClick = onRetry) { Text(stringResource(R.string.updates_retry)) }
    }
    if (releases.isEmpty() && !loading && !failed) UpdateHint(stringResource(R.string.updates_history_empty))
    releases.forEach { release ->
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = colors.muted.copy(alpha = .18f))
            val isExpanded = expanded == release.key
            val dateMillis = release.date?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            KlyroSettingsControl(
                title = release.name,
                summary = dateMillis?.let { formatUpdateDate(it) },
                expanded = isExpanded,
                onClick = { expanded = if (isExpanded) null else release.key }
            )
            if (isExpanded) {
                UpdateReleaseNotes(release, showTitle = false)
                val tag = release.tag?.takeIf(::isStableHistoryTag)
                val run = release.runId?.takeIf { it.matches(Regex("[0-9]{1,20}")) }
                val url = when {
                    tag != null && release.channel == UpdateChannel.STABLE -> "$releaseRoot/tag/$tag"
                    run != null -> "https://github.com/ja3kies/Klyro-Shell/actions/runs/$run"
                    else -> null
                }
                if (url != null) KlyroExternalLink(
                    label = stringResource(if (tag != null) R.string.updates_github_release else R.string.updates_ci_report),
                    onClick = { onOpen(url) }
                )
            }
        }
    }
    if (betaOptedIn) {
        KlyroExternalLink(stringResource(R.string.updates_github_history), onClick = { onOpen(releaseRoot) })
    }
}

@Composable
private fun UpdateReleaseNotes(release: UpdateReleaseInfo, showTitle: Boolean = true) {
    val colors = LocalKlyroColors.current
    val notes = remember(release.notes) { updateHighlights(release.notes) }
    var expanded by rememberSaveable(release.key) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showTitle) Text(stringResource(R.string.updates_whats_new, release.name),
            Modifier.semantics { heading() }, color = colors.foreground,
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (notes.isEmpty()) UpdateHint(stringResource(R.string.updates_notes_empty))
        for (note in if (expanded) notes else notes.take(3)) {
            Surface(
                color = colors.tile,
                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(KlyroUiMetrics.cardPadding),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(color = colors.sheet, shape = RoundedCornerShape(10.dp)) {
                        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            val glyph = when (note.kind) {
                                UpdateNoteKind.FEATURE -> R.drawable.hugeicons_terminal
                                UpdateNoteKind.FIX -> R.drawable.hugeicons_settings_01
                                UpdateNoteKind.SECURITY -> R.drawable.hugeicons_shield_01
                                UpdateNoteKind.PERFORMANCE -> R.drawable.hugeicons_pulse_rectangle_01
                                UpdateNoteKind.OTHER -> R.drawable.hugeicons_file_01
                            }
                            Icon(painterResource(glyph), null, tint = colors.foreground, modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(note.title, style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold, color = colors.foreground)
                        note.description?.let { UpdateHint(it) }
                    }
                }
            }
        }
        if (notes.size > 3) KlyroSettingsControl(
            title = if (expanded) stringResource(R.string.updates_show_less)
                else stringResource(R.string.updates_show_changes, notes.size),
            expanded = expanded,
            onClick = { expanded = !expanded }
        )
        val scope = when (release.scope) {
            "sincePrevious" -> R.string.updates_notes_since
            "recentHistory" -> R.string.updates_notes_recent
            else -> R.string.updates_notes_legacy
        }
        if (notes.isNotEmpty()) UpdateHint(stringResource(scope))
    }
}

@Composable
internal fun rememberUpdateForeground(): Boolean {
    val lifecycle = LocalView.current.findViewTreeLifecycleOwner()?.lifecycle
    var resumed by remember(lifecycle) {
        mutableStateOf(lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true)
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { owner, _ ->
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    return resumed
}

@Composable
internal fun KlyroInstalledUpdateSheet(release: UpdateReleaseInfo, onHistory: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalKlyroColors.current
    KlyroModalTheme(colors) {
        KlyroSheet(onDismissRequest = onDismiss) {
            Column(Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth).fillMaxWidth()
                .heightIn(max = KlyroUiMetrics.sheetContentMax).navigationBarsPadding()
                .padding(horizontal = KlyroUiMetrics.sheetGutter)
                .padding(bottom = KlyroUiMetrics.spaceXl)
                .testTag("klyro-installed-update-notes"),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KlyroSheetTitle(stringResource(R.string.updates_whats_new, release.name), Modifier.semantics { heading() })
                Text(release.channel.label, style = MaterialTheme.typography.labelMedium, color = colors.muted)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    UpdateReleaseNotes(release, showTitle = false)
                }
                UpdatePrimaryButton(stringResource(R.string.updates_post_done), onDismiss)
                UpdateHistoryLink(onHistory, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun UpdatePrimaryButton(label: String, onClick: () -> Unit) {
    KlyroPrimaryButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label) }
}

@Composable
private fun UpdateHistoryLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    KlyroSettingsControl(
        title = stringResource(R.string.updates_history),
        indicator = R.drawable.hugeicons_chevron_right,
        modifier = modifier,
        onClick = onClick
    )
}

@Composable
private fun UpdateHint(text: String) {
    Text(text, color = LocalKlyroColors.current.muted, style = MaterialTheme.typography.bodySmall)
}

private fun formatUpdateDate(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

private const val releaseRoot = "https://github.com/ja3kies/Klyro-Shell/releases"
