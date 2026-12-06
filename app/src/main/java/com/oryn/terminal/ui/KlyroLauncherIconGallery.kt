package com.oryn.terminal.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

@Composable
internal fun klyroLauncherIconLabel(choice: String): String = when (choice) {
    KlyroBrandChoice.RIBBON -> stringResource(R.string.launcher_icon_ribbon)
    KlyroBrandChoice.ALTERNATIVE -> stringResource(R.string.launcher_icon_animal)
    else -> "Neon Obsidian"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KlyroLauncherIconGallery(
    selectedBrand: String,
    brandReady: Boolean,
    enabled: Boolean,
    checking: Boolean,
    updating: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onChoose: (String) -> Unit
) {
    val colors = LocalKlyroColors.current
    KlyroSettingsChoiceGrid(columns = 3, minimumInlineWidth = 272.dp) {
        listOf(KlyroBrandChoice.DEFAULT, KlyroBrandChoice.RIBBON, KlyroBrandChoice.ALTERNATIVE).forEach { choice ->
            val active = brandReady && selectedBrand == choice
            Surface(
                modifier = Modifier.weight(1f)
                    .heightIn(min = KlyroUiMetrics.minTouch)
                    .testTag("launcher-choice-$choice")
                    .selectable(selected = active, enabled = enabled, role = Role.RadioButton) { onChoose(choice) },
                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceSm),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val frame = if (active) Modifier.border(
                        KlyroUiMetrics.selectedBorder, colors.accent,
                        RoundedCornerShape(KlyroUiMetrics.controlCorner)
                    ) else Modifier
                    KlyroLauncherThumbnail(choice, frame.padding(KlyroUiMetrics.spaceXs))
                    Text(klyroLauncherIconLabel(choice), color = colors.foreground,
                        style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    // Visible selection does not rely on accent alone, and does not cover the artwork.
                    if (active) {
                        Icon(painterResource(R.drawable.hugeicons_tick_01), contentDescription = null,
                            tint = colors.accent, modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                    } else {
                        Spacer(Modifier.size(KlyroUiMetrics.glyphSmall))
                    }
                }
            }
        }
    }
    val statusText = when {
        updating -> stringResource(R.string.launcher_icon_updating)
        checking -> stringResource(R.string.launcher_icon_checking)
        failed && brandReady -> stringResource(R.string.launcher_icon_change_failed)
        failed -> stringResource(R.string.launcher_icon_check_failed)
        else -> stringResource(R.string.launcher_icon_home_note)
    }
    Text(statusText, color = if (failed) colors.danger else colors.muted,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    if (failed && !brandReady && enabled) {
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
            Text(stringResource(R.string.launcher_icon_retry))
        }
    }
}

@Composable
private fun KlyroLauncherThumbnail(choice: String, modifier: Modifier = Modifier) {
    val size = 68.dp
    val foreground = when (choice) {
        KlyroBrandChoice.RIBBON -> R.drawable.ic_klyro_brand_ribbon
        KlyroBrandChoice.ALTERNATIVE -> R.drawable.ic_klyro_brand_a
        else -> R.drawable.ic_klyro_launcher_foreground
    }
    Box(modifier.size(size).clip(RoundedCornerShape(KlyroUiMetrics.controlCorner)),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_klyro_launcher_background), contentDescription = null,
            tint = Color.Unspecified, modifier = Modifier.size(size))
        Icon(painterResource(foreground), contentDescription = null, tint = Color.Unspecified,
            modifier = Modifier.size(size))
    }
}
