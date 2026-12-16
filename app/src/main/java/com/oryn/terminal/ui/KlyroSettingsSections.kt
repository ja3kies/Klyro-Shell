package com.oryn.terminal.ui

import android.content.Context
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
    val kbdPrefs = remember(context) {
        context.getSharedPreferences(KlyroTerminalUiPreferences.FILE, android.content.Context.MODE_PRIVATE)
    }
    var hapticFeedback by remember { mutableStateOf(kbdPrefs.getBoolean("haptic_feedback", true)) }
    KlyroSectionHeading("Feedback")
    Surface(
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            KlyroAnimatedSwitchRow(
                "Haptic feedback",
                "Light vibration on key touches.",
                checked = hapticFeedback,
                motionEnabled = motionEnabled,
                onCheckedChange = { enabled ->
                    hapticFeedback = enabled
                    kbdPrefs.edit().putBoolean("haptic_feedback", enabled).apply()
                }
            )
        }
    }
    KlyroSectionHeading(stringResource(R.string.settings_modifiers_heading))
    Surface(
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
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
    Text(stringResource(R.string.keyboard_hold_hint),
        style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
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
    Surface(
        color = colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            KlyroAnimatedSwitchRow(
                "Adaptive header",
                "Compact header when keyboard is open or text is large.",
                checked = adaptiveHeader,
                motionEnabled = motionEnabled,
                onCheckedChange = { setBoolean(KlyroTerminalUiPreferences.ADAPTIVE_HEADER, it) { value -> adaptiveHeader = value } }
            )
            KlyroAnimatedSwitchRow(
                "Adaptive toolbar",
                "Use one row when the keyboard is open or text is large.",
                checked = adaptiveToolbar,
                motionEnabled = motionEnabled,
                onCheckedChange = { setBoolean(KlyroTerminalUiPreferences.ADAPTIVE_TOOLBAR, it) { value -> adaptiveToolbar = value } }
            )
            KlyroAnimatedSwitchRow(
                "Session drawer",
                "Optional session switcher.",
                checked = sessionDrawer,
                motionEnabled = motionEnabled,
                onCheckedChange = { setBoolean(KlyroTerminalUiPreferences.SESSION_DRAWER, it) { value -> sessionDrawer = value } }
            )
            KlyroPromptPreference(motionEnabled)
        }
    }
}

@Composable
internal fun KlyroFilesSettingsSection(
    authorizedFolderCount: Int,
    onSetupStorage: () -> Boolean,
    onImportStorageFolder: () -> Boolean,
    onDismiss: () -> Unit,
    onRetryFolderCheck: () -> Unit,
    allFilesGranted: Boolean,
    onAllowStorageAccess: () -> Unit
) {
    val authorized = authorizedFolderCount > 0
    KlyroSectionHeading("Storage")
    val chooseFolder: () -> Unit = { if (onSetupStorage()) onDismiss() }
    val storageAccessState = when {
        allFilesGranted -> StorageAccessState.ALL_FILES
        authorized -> StorageAccessState.FOLDER_ONLY
        else -> StorageAccessState.NONE
    }
    if (storageAccessState == StorageAccessState.ALL_FILES) {
        KlyroPrimaryButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.storage_allow_access))
        }
    } else if (!authorized && authorizedFolderCount != -2) {
        KlyroPrimaryButton(onClick = onAllowStorageAccess, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.storage_allow_access))
        }
    } else {
        SettingsRowLink(
            "Folder access",
            if (authorizedFolderCount > 0) "${authorizedFolderCount} folder(s) allowed" else "Could not check access. Tap to retry.",
            R.drawable.hugeicons_folder_01
        ) {
            if (authorizedFolderCount == -2) onRetryFolderCheck() else chooseFolder()
        }
    }
    MagiskRootStatusSetting()

    KlyroSectionHeading("Import / export")
    if (authorized || authorizedFolderCount == -2) {
        SettingsRowLink("Copy from folder", "Copy files into ~/storage-imports.",
            R.drawable.hugeicons_folder_01) {
            if (onImportStorageFolder()) onDismiss()
        }
    }
    TermuxBackupImportSetting()
    EraseLocalDataSetting()
}
