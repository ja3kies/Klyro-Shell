package com.oryn.terminal.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R

@Composable
internal fun klyroLauncherIconLabel(choice: String): String {
    val base = klyroLauncherIconName(KlyroBrandChoice.base(choice))
    return when (KlyroBrandChoice.tint(choice)) {
        KlyroBrandChoice.TINT_PINK -> stringResource(R.string.launcher_icon_tint_pink_label, base)
        KlyroBrandChoice.TINT_YELLOW -> stringResource(R.string.launcher_icon_tint_yellow_label, base)
        KlyroBrandChoice.TINT_PURPLE -> stringResource(R.string.launcher_icon_tint_purple_label, base)
        KlyroBrandChoice.TINT_GREEN -> stringResource(R.string.launcher_icon_tint_green_label, base)
        KlyroBrandChoice.TINT_MONO -> stringResource(R.string.launcher_icon_mono_label, base)
        else -> base
    }
}

@Composable
private fun klyroLauncherIconName(choice: String): String = when (choice) {
    KlyroBrandChoice.RIBBON -> stringResource(R.string.launcher_icon_ribbon)
    else -> "Neon Obsidian"
}

@Composable
private fun klyroTintName(tint: String?): String = when (tint) {
        KlyroBrandChoice.TINT_PINK -> stringResource(R.string.launcher_icon_tint_pink)
        KlyroBrandChoice.TINT_YELLOW -> stringResource(R.string.launcher_icon_tint_yellow)
        KlyroBrandChoice.TINT_PURPLE -> stringResource(R.string.launcher_icon_tint_purple)
        KlyroBrandChoice.TINT_GREEN -> stringResource(R.string.launcher_icon_tint_green)
        KlyroBrandChoice.TINT_MONO -> stringResource(R.string.launcher_icon_tint_mono)
        else -> stringResource(R.string.launcher_icon_color)
    }

@Composable
internal fun KlyroLauncherIconGallery(
    selectedBrand: String,
    brandReady: Boolean,
    enabled: Boolean,
    checking: Boolean,
    updating: Boolean,
    failed: Boolean,
    changed: Boolean,
    ribbonWinkEvent: Int,
    motionEnabled: Boolean,
    onRetry: () -> Unit,
    onChoose: (String) -> Unit
) {
    val colors = LocalKlyroColors.current
    val winkProgress = remember { Animatable(0f) }
    var lastWinkEvent by remember { mutableStateOf(0) }
    LaunchedEffect(motionEnabled, ribbonWinkEvent) {
        winkProgress.snapTo(0f)
        if (ribbonWinkEvent != lastWinkEvent) {
            lastWinkEvent = ribbonWinkEvent
            if (motionEnabled && ribbonWinkEvent > 0) {
                winkProgress.animateTo(1f, tween(460, easing = LinearEasing))
            }
        }
    }
    val ribbonWinks by remember(winkProgress) {
        derivedStateOf { winkProgress.value in 0.10f..0.84f }
    }

    val statusText = when {
        updating -> stringResource(R.string.launcher_icon_updating)
        checking -> stringResource(R.string.launcher_icon_checking)
        failed && brandReady -> stringResource(R.string.launcher_icon_change_failed)
        failed -> stringResource(R.string.launcher_icon_check_failed)
        changed -> stringResource(R.string.launcher_icon_changed)
        else -> stringResource(R.string.launcher_icon_home_note)
    }

    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)) {
        // Current icon preview — confirms what's active at a glance.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(KlyroUiMetrics.groupCorner),
            color = colors.surface,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier.padding(KlyroUiMetrics.groupPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
            ) {
                KlyroLauncherThumbnail(
                    selectedBrand,
                    Modifier,
                    wink = motionEnabled && ribbonWinks && brandReady && selectedBrand == KlyroBrandChoice.RIBBON,
                    size = 76.dp
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.launcher_icon_current),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted
                    )
                    Text(
                        if (brandReady) klyroLauncherIconLabel(selectedBrand)
                        else stringResource(R.string.launcher_icon_choose),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.foreground
                    )
                    Text(
                        statusText,
                        color = if (failed) colors.danger else colors.muted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        }
        if (failed && !brandReady && enabled) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                Text(stringResource(R.string.launcher_icon_retry))
            }
        }

        // One group per logo: original + color variants together (less repetition).
        KlyroBrandChoice.BASES.forEach { base ->
            KlyroAppearanceGroup(klyroLauncherIconName(base)) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    val variants = listOf<String?>(null) + KlyroBrandChoice.TINTS
                    KlyroSettingsChoiceGrid(columns = 3, minimumInlineWidth = 260.dp) {
                        variants.forEach { tint ->
                            val choice = if (tint == null) base else KlyroBrandChoice.tinted(base, tint)
                            val label = klyroLauncherIconLabel(choice)
                            val active = brandReady && selectedBrand == choice
                            Surface(
                                modifier = Modifier.weight(1f)
                                    .heightIn(min = KlyroUiMetrics.minTouch)
                                    .testTag("launcher-choice-$choice")
                                    .semantics { contentDescription = label }
                                    .selectable(selected = active, enabled = enabled, role = Role.RadioButton) {
                                        if (!active) onChoose(choice)
                                    },
                                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                color = Color.Transparent
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceSm),
                                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val frame = if (active) Modifier.border(
                                        KlyroUiMetrics.selectedBorder, colors.accent,
                                        RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                    ) else Modifier
                                    KlyroLauncherThumbnail(
                                        choice, frame.padding(KlyroUiMetrics.spaceXs),
                                        wink = motionEnabled && ribbonWinks && active && choice == KlyroBrandChoice.RIBBON
                                    )
                                    Text(klyroTintName(tint), color = colors.foreground,
                                        modifier = Modifier.clearAndSetSemantics { },
                                        style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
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
                }
            }
        }
    }
}

@Composable
private fun KlyroLauncherThumbnail(
    choice: String,
    modifier: Modifier = Modifier,
    wink: Boolean = false,
    size: androidx.compose.ui.unit.Dp = 68.dp
) {
    val base = KlyroBrandChoice.base(choice)
    val tint = KlyroBrandChoice.tint(choice)
    val foreground = when (base) {
        KlyroBrandChoice.RIBBON -> if (tint != null) R.drawable.ic_klyro_ribbon_monochrome else R.drawable.ic_klyro_brand_ribbon
        else -> if (tint != null) R.drawable.ic_klyro_mark_monochrome else R.drawable.ic_klyro_launcher_foreground
    }
    val shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
    Box(modifier.size(size).clip(shape).then(
        when (tint) {
            KlyroBrandChoice.TINT_PINK -> Modifier.background(colorResource(R.color.launcher_icon_pink_background))
            KlyroBrandChoice.TINT_YELLOW -> Modifier.background(colorResource(R.color.launcher_icon_yellow_background))
            KlyroBrandChoice.TINT_PURPLE -> Modifier.background(colorResource(R.color.launcher_icon_purple_background))
            KlyroBrandChoice.TINT_GREEN -> Modifier.background(colorResource(R.color.launcher_icon_green_background))
            KlyroBrandChoice.TINT_MONO -> Modifier.background(colorResource(R.color.launcher_icon_mono_background))
            else -> Modifier
        }
    ), contentAlignment = Alignment.Center) {
        if (tint == null) {
            Icon(painterResource(R.drawable.ic_klyro_launcher_background), contentDescription = null,
                tint = Color.Unspecified, modifier = Modifier.size(size))
        }
        if (wink && base == KlyroBrandChoice.RIBBON && tint == null) {
            Icon(painterResource(R.drawable.ic_klyro_ribbon_body), contentDescription = null,
                tint = Color.Unspecified, modifier = Modifier.size(size))
            Icon(painterResource(R.drawable.ic_klyro_ribbon_hello), contentDescription = null,
                tint = Color.Unspecified, modifier = Modifier.size(size).testTag("launcher-ribbon-wink"))
        } else {
            Icon(painterResource(foreground), contentDescription = null, tint = Color.Unspecified,
                modifier = Modifier.size(size))
        }
    }
}
