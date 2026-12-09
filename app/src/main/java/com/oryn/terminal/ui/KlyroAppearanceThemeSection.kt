package com.oryn.terminal.ui


import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroHealthReport
import com.oryn.terminal.updates.KlyroUpdateRepository
import com.oryn.terminal.updates.UpdateChannel
import com.oryn.terminal.updates.UpdateChannelPreferences
import com.oryn.terminal.updates.UpdateReleaseInfo
import com.oryn.terminal.updates.UpdateReleaseJournal
import com.oryn.terminal.updates.mergeReleaseHistory
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.selection.toggleable
import com.oryn.terminal.HomeIllustration
import com.oryn.terminal.HomeIllustrationSettings
import com.oryn.terminal.homeIllustrationPrefs
import com.oryn.terminal.rememberHomeIllustrationSettings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runInterruptible
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity


@Composable
internal fun KlyroAppearanceThemeSection(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    accentId: String,
    showMonochromeThemes: Boolean,
    onShowMonochromeThemesChange: (Boolean) -> Unit,
    motionEnabled: Boolean,
    accentPaletteState: KlyroAccentPalette,
    accentDefaults: List<KlyroAccentPalette.Swatch>,
    editingAccentPalette: Boolean,
    editingAccentId: String?,
    onEditingAccentPaletteChange: (Boolean) -> Unit,
    onEditingAccentIdChange: (String?) -> Unit,
    showColorPicker: Boolean,
    onShowColorPickerChange: (Boolean) -> Unit,
    onSelectManualAccent: (String) -> Unit,
    onUpdateAccentPalette: (KlyroAccentPalette, String) -> Unit,
    rotationContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalKlyroColors.current
    val appearanceInlineWidth = 240.dp
    KlyroAppearanceGroup("App theme") {
                                KlyroSettingsChoiceGrid(columns = 3, minimumInlineWidth = appearanceInlineWidth) {
                                    listOf("system" to "System", "light" to "Light",
                                        "dark" to "Dark").forEach { (mode, label) ->
                                        KlyroThemePreviewCard(
                                            mode = mode, label = label, active = themeMode == mode,
                                            accentId = accentId,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onThemeModeChange(mode) }
                                        )
                                    }
                                }
                                val selectedMonochrome = when (themeMode) {
                                    "mono-contrast" -> "Contrast"
                                    "mono-black" -> "OLED"
                                    "mono-paper" -> "Paper"
                                    else -> null
                                }
                                val monochromeRotation by animateFloatAsState(
                                    if (showMonochromeThemes) 90f else 0f,
                                    if (motionEnabled) tween(180) else androidx.compose.animation.core.snap(),
                                    label = "monochrome-chevron"
                                )
                                Surface(
                                    modifier = Modifier.fillMaxWidth()
                                        .heightIn(min = KlyroUiMetrics.minTouch)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = if (showMonochromeThemes)
                                                "Hide monochrome themes" else "Show monochrome themes"
                                        ) { onShowMonochromeThemesChange(!showMonochromeThemes) }
                                        .semantics {
                                            contentDescription = "Monochrome themes"
                                            stateDescription = (if (showMonochromeThemes) "Expanded" else "Collapsed") +
                                                (selectedMonochrome?.let { ", $it selected" } ?: "")
                                        },
                                    color = colors.sheet,
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(
                                            horizontal = KlyroUiMetrics.spaceMd
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            selectedMonochrome?.let { "Monochrome · $it" }
                                                ?: "Monochrome themes",
                                            modifier = Modifier.weight(1f),
                                            color = colors.foreground,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Icon(
                                            painterResource(R.drawable.hugeicons_chevron_right),
                                            contentDescription = null,
                                            tint = colors.muted,
                                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                                .rotate(monochromeRotation)
                                        )
                                    }
                                }
                                if (showMonochromeThemes) {
                                    KlyroSettingsChoiceGrid(columns = 3, minimumInlineWidth = appearanceInlineWidth) {
                                        listOf("mono-contrast" to "Contrast", "mono-black" to "OLED",
                                            "mono-paper" to "Paper").forEach { (mode, label) ->
                                            KlyroThemePreviewCard(
                                                mode = mode, label = label, active = themeMode == mode,
                                                accentId = accentId,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onThemeModeChange(mode) }
                                            )
                                        }
                                    }
                                }
                                if (!themeMode.startsWith("mono-")) {
                                    Column {
                                        val accents = accentPaletteState.visible
                                        val railState = rememberLazyListState()
                                        val editPhase = rememberAccentEditPhase(
                                            editingAccentPalette && editingAccentId == null && !showColorPicker
                                        )
                                        var previousSwatches by remember { mutableStateOf(accents.map { it.id }) }
                                        val currentSwatches = accents.map { it.id }
                                        LaunchedEffect(currentSwatches, showColorPicker) {
                                            val newSlot = currentSwatches.indexOfFirst { it !in previousSwatches }
                                            if (newSlot >= 0) railState.scrollToItem(newSlot)
                                            previousSwatches = currentSwatches
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(stringResource(R.string.appearance_accent_title),
                                                modifier = Modifier.weight(1f),
                                                color = colors.foreground, style = MaterialTheme.typography.labelLarge)
                                            TextButton(
                                                onClick = { onEditingAccentPaletteChange(!editingAccentPalette) },
                                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                            ) {
                                                Text(stringResource(if (editingAccentPalette) R.string.accent_done
                                                    else R.string.accent_edit_palette))
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            LazyRow(
                                                state = railState,
                                                modifier = (if (editingAccentPalette) Modifier else Modifier.selectableGroup())
                                                    .weight(1f).testTag("appearance-accent-rail"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                itemsIndexed(accents, key = { _, swatch -> swatch.id }) { index, swatch ->
                                                    val argb = AndroidColor.parseColor(swatch.hex)
                                                    val custom = swatch.id.startsWith("custom:")
                                                    val hexLabel = KlyroColorNames.hexLabel(argb)
                                                    val accessible = when {
                                                        editingAccentPalette -> stringResource(R.string.accent_edit_named, swatch.label)
                                                        !custom -> stringResource(R.string.appearance_named_accent, swatch.label)
                                                        swatch.label == hexLabel -> hexLabel
                                                        else -> "${swatch.label}, $hexLabel"
                                                    }
                                                    KlyroAccentSwatch(
                                                        accent = if (custom) androidx.compose.ui.graphics.lerp(
                                                            colors.tile, Color(argb or (0xFF shl 24)), (argb ushr 24) / 255f
                                                        ) else KlyroColors.create(true, swatch.id).accent,
                                                        active = accentId == swatch.id,
                                                        description = accessible,
                                                        editing = editingAccentPalette,
                                                        editPhase = editPhase,
                                                        alternateEditPhase = index % 2 == 1,
                                                        onClick = {
                                                            if (editingAccentPalette) onEditingAccentIdChange(swatch.id)
                                                            else onSelectManualAccent(swatch.id)
                                                        }
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onShowColorPickerChange(true) },
                                                modifier = Modifier.size(KlyroUiMetrics.minTouch),
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    contentColor = colors.foreground
                                                )
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.hugeicons_plus_sign),
                                                    contentDescription = stringResource(R.string.appearance_custom_accent),
                                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall).graphicsLayer {
                                                        val tilt = accentEditTilt(editPhase?.value, accents.size % 2 == 1)
                                                        rotationZ = tilt
                                                        translationY = .8.dp.toPx() * (tilt / 4.5f)
                                                    }
                                                )
                                            }
                                        }
                                        if (!editingAccentPalette) {
                                            rotationContent()
                                        }
                                        if (editingAccentPalette) {
                                            TextButton(
                                                onClick = {
                                                    onUpdateAccentPalette(accentPaletteState.resetVisible(accentDefaults), accentId)
                                                    onEditingAccentPaletteChange(false)
                                                    android.widget.Toast.makeText(
                                                        context, R.string.accent_restore_completed,
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                            ) { Text(stringResource(R.string.accent_restore)) }
                                        }
                                    }
                                }
                            }
}
