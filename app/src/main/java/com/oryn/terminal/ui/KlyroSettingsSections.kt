package com.oryn.terminal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

@Composable
internal fun KlyroKeyboardSettingsSection(
    activeModifiers: Set<String>,
    onResetModifiers: () -> Unit,
    motionEnabled: Boolean
) {
    val context = LocalContext.current
    val colors = LocalKlyroColors.current
KlyroSectionHeading(stringResource(R.string.settings_modifiers_heading))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                        ) {
                            listOf("Ctrl", "Alt", "Shift", "Fn").forEach { label ->
                                val active = label in activeModifiers
                                Surface(
                                    modifier = Modifier.weight(1f).heightIn(
                    min = KlyroUiMetrics.minTouch
                                    ).semantics {
                    contentDescription = "$label modifier"
                    stateDescription = if (active) "Active" else "Inactive"
                                    },
                                    color = if (active) colors.accent.copy(alpha = .17f) else colors.key,
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                    border = if (active) BorderStroke(
                    KlyroUiMetrics.selectedBorder, colors.accent
                                    ) else null
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                    Text(label,
                        color = if (active) colors.accent else colors.muted,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        KlyroSecondaryButton(
                            onClick = onResetModifiers,
                            enabled = activeModifiers.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().heightIn(
                                min = KlyroUiMetrics.minTouch
                            ),
                            accentAction = false
                        ) {
                            Text(if (activeModifiers.isEmpty()) "All modifiers released"
                                else "Release active modifiers")
                        }
                        Text("Hold a direction key for its extended action.",
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        KlyroSectionHeading(stringResource(R.string.settings_layout_heading),
                            stringResource(R.string.settings_layout_help))
                        val terminalPrefs = remember(context) {
                            context.getSharedPreferences(KlyroTerminalUiPreferences.FILE, Context.MODE_PRIVATE)
                        }
                        var adaptiveHeader by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, false)) }
                        var adaptiveToolbar by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, false)) }
                        var sessionDrawer by remember { mutableStateOf(terminalPrefs.getBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, false)) }
                        fun setBoolean(key: String, enabled: Boolean, assign: (Boolean) -> Unit) {
                            assign(enabled); terminalPrefs.edit().putBoolean(key, enabled).apply()
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            adaptiveHeader, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, it) { value -> adaptiveHeader = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Adaptive header"); Text("Compact header when keyboard open or text is large", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = adaptiveHeader, onCheckedChange = null)
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            adaptiveToolbar, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, it) { value -> adaptiveToolbar = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Adaptive toolbar"); Text("Use one row when the keyboard is open or text is large", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = adaptiveToolbar, onCheckedChange = null)
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).toggleable(
                            sessionDrawer, role = Role.Switch) { setBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, it) { value -> sessionDrawer = value } },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("Session drawer"); Text("Optional session switcher", color = colors.muted, style = MaterialTheme.typography.bodySmall) }
                            Switch(checked = sessionDrawer, onCheckedChange = null)
                        }
                        KlyroPromptPreference(motionEnabled)
}

@Composable
internal fun KlyroFilesSettingsSection(
    authorizedFolderCount: Int,
    onSetupStorage: () -> Boolean,
    onSetupSharedStorage: (() -> Boolean)?,
    onImportStorageFolder: () -> Boolean,
    onImportFile: () -> Boolean,
    onExportFile: () -> Boolean,
    onDismiss: () -> Unit,
    onRetryFolderCheck: () -> Unit
) {
    val colors = LocalKlyroColors.current
val authorized = authorizedFolderCount > 0
                        KlyroSectionHeading(stringResource(R.string.settings_access_heading))
                        Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
                            Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                KlyroFolderAccessSummary(authorizedFolderCount)
                                val chooseFolder: () -> Unit = { if (onSetupStorage()) onDismiss() }
                                when {
                                    authorized || authorizedFolderCount == -2 -> KlyroSettingsControl("Allow access to another folder",
                    icon = R.drawable.hugeicons_folder_01,
                    indicator = R.drawable.hugeicons_arrow_up_right_01,
                    onClick = chooseFolder)
                                    else -> KlyroPrimaryButton(onClick = chooseFolder, modifier = Modifier.fillMaxWidth()) {
                    Text("Allow folder access")
                                    }
                                }
                                if (authorizedFolderCount == -2) {
                                    TextButton(onClick = { onRetryFolderCheck() },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text("Retry folder check")
                                    }
                                }
                            }
                        }
                        Text(stringResource(R.string.shared_storage_scoped_hint),
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        if (onSetupSharedStorage != null) {
                            SettingsRowLink(stringResource(R.string.shared_storage_title),
                                stringResource(R.string.shared_storage_summary), R.drawable.hugeicons_folder_01) {
                                if (onSetupSharedStorage()) onDismiss()
                            }
                        }
                        KlyroSectionHeading(stringResource(R.string.settings_transfers_heading))
                        // The access section owns connecting the first folder.
                        // A failed check is not proof that existing access was revoked.
                        if (authorized || authorizedFolderCount == -2) {
                            SettingsRowLink("Copy from allowed folders",
                                "Copy up to 30 files into ~/storage-imports.",
                                R.drawable.hugeicons_folder_01) {
                                if (onImportStorageFolder()) onDismiss()
                            }
                        }
                        SettingsRowLink(stringResource(R.string.klyro_import_label),
                            stringResource(R.string.klyro_import_description),
                            R.drawable.hugeicons_download_01) {
                            if (onImportFile()) onDismiss()
                        }
                        SettingsRowLink("Export a private file",
                            "Choose a file in HOME and save it with Android's picker.",
                            R.drawable.hugeicons_upload_01) {
                            if (onExportFile()) onDismiss()
                        }
                        LocalKopaMigration.current?.let { KopaMigrationSetting(it) }
}

@Composable
internal fun KlyroPrivacySettingsSection(
    cannotOpenPermissions: Boolean,
    onNavigate: (String) -> Unit,
    onOpenAndroidPermissions: () -> Unit,
    onDismissPermissionsNotice: () -> Unit
) {
    val colors = LocalKlyroColors.current
KlyroSectionHeading(stringResource(R.string.settings_local_data_heading))
                        Text(stringResource(R.string.settings_privacy_storage),
                            style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                        Text(stringResource(R.string.settings_privacy_terminal),
                            style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        KlyroSectionHeading(stringResource(R.string.settings_privacy_network_heading))
                        Text(stringResource(R.string.settings_privacy_network),
                            style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                        KlyroSectionHeading(stringResource(R.string.settings_permissions_heading))
                        SettingsRowLink(stringResource(R.string.settings_privacy_files),
                            stringResource(R.string.settings_privacy_files_summary),
                            R.drawable.hugeicons_folder_01) { onNavigate("files") }
                        SettingsRowLink(stringResource(R.string.settings_privacy_reports),
                            stringResource(R.string.settings_privacy_reports_summary),
                            R.drawable.hugeicons_pulse_rectangle_01) { onNavigate("diagnostics") }
                        SettingsRowLink(stringResource(R.string.settings_privacy_android),
                            stringResource(R.string.settings_privacy_android_summary),
                            R.drawable.hugeicons_settings_01) {
                            onOpenAndroidPermissions()
                        }
                        if (cannotOpenPermissions) {
                            KlyroInlineNotice(
                                stringResource(R.string.settings_privacy_android_unavailable),
                                isError = true
                            )
                            TextButton(onClick = { onDismissPermissionsNotice() },
                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                                Text(stringResource(android.R.string.cancel))
                            }
                        }
}
