package com.oryn.terminal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroTextLimit

@Composable
internal fun KlyroPaletteColorEditor(
    item: KlyroAccentPalette.Swatch,
    canUseHex: (String) -> Boolean,
    onSave: (hex: String, name: String?) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
    savedColors: List<KlyroAccentPalette.Swatch> = emptyList(),
    onReplaceWithSavedColor: ((String) -> Unit)? = null
) {
    val colors = LocalKlyroColors.current
    val currentArgb = item.hex.drop(1).toLong(16).toInt()
    var name by rememberSaveable(item.id) { mutableStateOf(item.label) }
    var hex by rememberSaveable(item.id) { mutableStateOf(KlyroColorNames.hexLabel(currentArgb)) }
    var confirmingRemoval by rememberSaveable(item.id) { mutableStateOf(false) }
    val parsed = editedPaletteHex(hex, item.hex)
    val duplicate = parsed != null && parsed != item.hex && !canUseHex(parsed)
    val valid = parsed?.takeUnless { duplicate }
    val dismiss = { if (confirmingRemoval) confirmingRemoval = false else onDismiss() }
    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = dismiss,
            modifier = Modifier.testTag("accent-edit-dialog"),
            containerColor = colors.sheet,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            title = {
                KlyroSheetTitle(when {
                    confirmingRemoval -> stringResource(R.string.accent_remove_title)
                    onReplaceWithSavedColor != null -> stringResource(R.string.accent_edit_named, item.label)
                    else -> stringResource(R.string.accent_edit)
                })
            },
            text = {
                if (confirmingRemoval) {
                    Text(
                        if (onReplaceWithSavedColor != null)
                            stringResource(R.string.accent_remove_palette_description, item.label)
                        else stringResource(R.string.accent_remove_description, item.label),
                        color = colors.muted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    if (onReplaceWithSavedColor != null && savedColors.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                            Text(
                                stringResource(R.string.accent_replace_with_saved),
                                modifier = Modifier.semantics { heading() },
                                color = colors.foreground,
                                style = MaterialTheme.typography.titleSmall
                            )
                            LazyRow(
                                Modifier.testTag("accent-edit-saved-colors"),
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                            ) {
                                items(savedColors, key = { it.id }) { saved ->
                                    KlyroSavedReplacement(saved) { onReplaceWithSavedColor(saved.id) }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = name, onValueChange = { name = KlyroTextLimit.takeCodePoints(it, 22) },
                        label = { Text(stringResource(R.string.accent_color_name)) },
                        placeholder = { valid?.let { Text(KlyroFavoriteColors.automatic(it).label) } },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hex, onValueChange = { hex = it.trim().take(9) },
                        label = { Text("HEX") },
                        supportingText = {
                            Text(
                                stringResource(if (duplicate) R.string.accent_duplicate_hex else R.string.accent_hex_help),
                                color = if (valid == null) colors.danger else colors.muted
                            )
                        },
                        isError = valid == null, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    if (onRemove != null) {
                        TextButton(onClick = { confirmingRemoval = true },
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                .testTag("accent-edit-delete")) {
                            Text(stringResource(R.string.accent_remove), color = colors.danger)
                        }
                    } else {
                        Text(
                            stringResource(R.string.accent_keep_one),
                            color = colors.muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                if (confirmingRemoval) {
                    TextButton(onClick = { onRemove?.invoke() },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text(stringResource(R.string.accent_remove), color = colors.danger)
                    }
                } else Button(
                    enabled = valid != null,
                    onClick = {
                        valid?.let { onSave(it, name.takeUnless { candidate -> candidate == item.label }) }
                    },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                ) { Text(stringResource(R.string.accent_save)) }
            },
            dismissButton = {
                TextButton(onClick = dismiss,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(R.string.accent_cancel), color = colors.foreground)
                }
            }
        )
    }
}

@Composable
private fun KlyroSavedReplacement(swatch: KlyroAccentPalette.Swatch, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    val argb = swatch.hex.drop(1).toLong(16).toInt()
    val hex = KlyroColorNames.hexLabel(argb)
    Row(
        Modifier.widthIn(min = 124.dp, max = 184.dp)
            .heightIn(min = KlyroUiMetrics.minTouch)
            .testTag("accent-edit-use-${swatch.id}")
            .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
            .background(colors.tile)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.accent_replace_named, swatch.label),
                onClick = onClick
            )
            .padding(horizontal = KlyroUiMetrics.spaceSm, vertical = KlyroUiMetrics.spaceXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
    ) {
        Box(Modifier.size(18.dp).background(Color(argb), CircleShape)
            .border(1.dp, colors.muted.copy(alpha = .45f), CircleShape))
        Column {
            Text(swatch.label, color = colors.foreground, style = MaterialTheme.typography.labelLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (swatch.label != hex) Text(
                hex, color = colors.muted, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
