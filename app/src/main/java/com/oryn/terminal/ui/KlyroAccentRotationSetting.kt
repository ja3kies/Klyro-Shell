package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R

@Composable
internal fun KlyroAccentRotationSetting(preferences: KlyroAccentRotationPreferences) {
    var open by remember { mutableStateOf(false) }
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
    val title = stringResource(R.string.accent_rotation_title)
    val (focus, restoreFocus) = rememberKlyroMenuFocusReturn()
    fun closeMenu() {
        open = false
        restoreFocus()
    }
    Box {
        KlyroSettingsControl(title, modifier = Modifier.focusRequester(focus).testTag("appearance-accent-rotation"),
            summary = status, expanded = open, onClick = { open = true })
        KlyroAnchoredMenu(title, open, ::closeMenu, singleChoice = true) {
            for (choice in AccentRotationCadence.entries) {
                KlyroMenuChoice(stringResource(choice.labelId()), selected = cadence == choice,
                    enabled = eligible || choice == AccentRotationCadence.OFF) {
                    preferences.setCadence(choice)
                    closeMenu()
                }
            }
            Text(stringResource(if (eligible) R.string.accent_rotation_about else R.string.accent_rotation_requires_saved),
                modifier = Modifier.padding(KlyroUiMetrics.spaceMd),
                color = LocalKlyroColors.current.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun AccentRotationCadence.labelId() = when (this) {
    AccentRotationCadence.OFF -> R.string.accent_rotation_off
    AccentRotationCadence.HOURLY -> R.string.accent_rotation_hourly
    AccentRotationCadence.THREE_DAYS -> R.string.accent_rotation_three_days
    AccentRotationCadence.REOPEN -> R.string.accent_rotation_on_open
}
