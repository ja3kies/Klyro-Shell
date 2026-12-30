package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroHealthReport

@Composable
internal fun KlyroDiagnosticsSettingsSection(
    healthPhase: KlyroHealthReport.Phase,
    lastEnvironmentCheck: KlyroHealthReport.Check?,
    diagnosticReport: String,
    onRecheckEnvironment: () -> Unit,
    onCopyDiagnostic: () -> Unit,
    onShareDiagnostic: () -> Unit,
    onOpenFreezeReports: () -> Unit,
    automaticDiagnosticChecks: Boolean = false,
    onAutomaticDiagnosticChecks: (Boolean) -> Unit = {}
) {
    val colors = LocalKlyroColors.current
    var showDiagnosticReport by rememberSaveable { mutableStateOf(false) }
    KlyroSectionHeading(stringResource(R.string.settings_environment_heading))
    KlyroEnvironmentVerdict(healthPhase, lastEnvironmentCheck)
    val canRecheck = healthPhase.canRecheck()
    KlyroSecondaryButton(onClick = onRecheckEnvironment, enabled = canRecheck,
        modifier = Modifier.testTag("diagnostics-recheck")) {
        Text(stringResource(if (healthPhase == KlyroHealthReport.Phase.CHECKING)
            R.string.health_checking else R.string.health_recheck))
    }
    KlyroAnimatedSwitchRow(
        title = "Automatic diagnostics",
        subtitle = "Recheck health when opened and every 15 minutes; sharing stays manual.",
        checked = automaticDiagnosticChecks,
        motionEnabled = true,
        onCheckedChange = onAutomaticDiagnosticChecks
    )
    KlyroSectionHeading(stringResource(R.string.settings_reports_heading))
    SettingsRowLink("Freeze reports", "Inspect saved reports and stability checks",
        R.drawable.hugeicons_pulse_rectangle_01) { onOpenFreezeReports() }
    Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.spaceSm)) {
            KlyroSettingsControl(
                "Diagnostic report",
                summary = "Environment details, copy and share",
                icon = R.drawable.hugeicons_clipboard_list,
                expanded = showDiagnosticReport
            ) { showDiagnosticReport = !showDiagnosticReport }
            if (showDiagnosticReport) {
                Column(Modifier.fillMaxWidth().heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())) {
                    Text(
                        diagnosticReport,
                        modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                        color = colors.foreground,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                KlyroSettingsChoiceGrid(columns = 2, selectionGroup = false) {
                    KlyroSecondaryButton(
                        onClick = onCopyDiagnostic,
                        modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                        accentAction = false
                    ) {
                        Icon(painterResource(R.drawable.hugeicons_clipboard_list),
                            contentDescription = null,
                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                        Spacer(Modifier.width(KlyroUiMetrics.spaceSm))
                        Text(stringResource(R.string.action_copy_label))
                    }
                    KlyroSecondaryButton(
                        onClick = onShareDiagnostic,
                        modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                        accentAction = false
                    ) {
                        Icon(painterResource(R.drawable.hugeicons_upload_01),
                            contentDescription = null,
                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                        Spacer(Modifier.width(KlyroUiMetrics.spaceSm))
                        Text(stringResource(R.string.action_share))
                    }
                }
                Text(stringResource(R.string.diagnostic_share_hint),
                    color = colors.muted, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(KlyroUiMetrics.spaceSm))
            }
        }
    }
}

@Composable
internal fun KlyroAboutSettingsSection(
    version: String,
    onShowFontLicense: (Boolean) -> Unit,
    onShowHugeiconsLicense: () -> Unit,
    onShowIllustrationLicense: () -> Unit
) {
    val colors = LocalKlyroColors.current
    KlyroSectionHeading(stringResource(R.string.settings_build_heading))
    Surface(shape = RoundedCornerShape(KlyroUiMetrics.cardCorner), color = colors.tile) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
            ) {
                Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold,
                    color = colors.foreground)
                Text(stringResource(R.string.about_version, version), color = colors.muted,
                    style = MaterialTheme.typography.labelMedium)
            }
            Text(stringResource(R.string.about_termux_base),
                color = colors.foreground,
                style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.about_runtime),
                color = colors.muted,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    KlyroSectionHeading(stringResource(R.string.settings_credits_heading))
    SettingsRowLink(
        "JetBrains Mono licence",
        "SIL Open Font License 1.1 · included in this APK",
        R.drawable.hugeicons_information_square
    ) { onShowFontLicense(false) }
    SettingsRowLink(
        "Source Code Pro licence",
        "SIL Open Font License 1.1 · Adobe",
        R.drawable.hugeicons_information_square
    ) { onShowFontLicense(true) }
    SettingsRowLink(
        "Hugeicons licence", "MIT · vector icon set",
        R.drawable.hugeicons_information_square
    ) { onShowHugeiconsLicense() }
    SettingsRowLink(
        "Home illustration credits", "Uiverse · MIT",
        R.drawable.hugeicons_information_square
    ) { onShowIllustrationLicense() }
}
