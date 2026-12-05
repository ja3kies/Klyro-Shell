package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

@Composable
internal fun KlyroAccentRotationSetting(preferences: KlyroAccentRotationPreferences) {
    var open by rememberSaveable { mutableStateOf(false) }
    var cadence by remember(preferences) { mutableStateOf(preferences.cadence) }
    var eligible by remember(preferences) { mutableStateOf(preferences.availableIds().size >= 2) }
    DisposableEffect(preferences) {
        fun read() {
            cadence = preferences.cadence
            eligible = preferences.availableIds().size >= 2
        }
        val unsubscribe = preferences.observe(::read)
        read()
        onDispose(unsubscribe)
    }
    val status = when {
        !eligible && cadence != AccentRotationCadence.OFF -> stringResource(R.string.accent_rotation_waiting)
        else -> stringResource(cadence.labelId())
    }
    TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
        .testTag("appearance-accent-rotation")) {
        Text(stringResource(R.string.accent_rotation_status, status))
    }
    if (open) KlyroModalTheme {
        val colors = LocalKlyroColors.current
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = colors.sheet,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            title = { Text(stringResource(R.string.accent_rotation_title)) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    Text(stringResource(if (eligible) R.string.accent_rotation_about else R.string.accent_rotation_requires_saved),
                        color = colors.muted)
                    Column(Modifier.selectableGroup()) {
                        for (choice in AccentRotationCadence.entries) {
                            val enabled = eligible || choice == AccentRotationCadence.OFF
                            Row(Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                                .selectable(
                                    selected = cadence == choice, enabled = enabled, role = Role.RadioButton,
                                    onClick = {
                                        preferences.setCadence(choice)
                                        open = false
                                    }
                                ), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                                RadioButton(selected = cadence == choice, enabled = enabled, onClick = null)
                                Text(stringResource(choice.labelId()), color = if (enabled) colors.foreground else colors.muted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.accent_done)) }
            }
        )
    }
}

private fun AccentRotationCadence.labelId() = when (this) {
    AccentRotationCadence.OFF -> R.string.accent_rotation_off
    AccentRotationCadence.HOURLY -> R.string.accent_rotation_hourly
    AccentRotationCadence.THREE_DAYS -> R.string.accent_rotation_three_days
    AccentRotationCadence.REOPEN -> R.string.accent_rotation_on_open
}
