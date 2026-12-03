package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.KlyroTextLimit

@Composable
internal fun KlyroPaletteColorEditor(
    item: KlyroAccentPalette.Swatch,
    canUseHex: (String) -> Boolean,
    onSave: (hex: String, name: String?) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val currentArgb = item.hex.drop(1).toLong(16).toInt()
    var name by rememberSaveable(item.id) { mutableStateOf(item.label) }
    var hex by rememberSaveable(item.id) { mutableStateOf(KlyroColorNames.hexLabel(currentArgb)) }
    var confirmingRemoval by rememberSaveable(item.id) { mutableStateOf(false) }
    val parsed = editedPaletteHex(hex, item.hex)
    val duplicate = parsed != null && parsed != item.hex && !canUseHex(parsed)
    val valid = parsed?.takeUnless { duplicate }
    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.sheet,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(KlyroUiMetrics.modalCorner),
            title = { Text(stringResource(if (confirmingRemoval) R.string.accent_remove_title else R.string.accent_edit)) },
            text = {
                if (confirmingRemoval) {
                    Text(stringResource(R.string.accent_remove_description, item.label))
                } else Column(
                    Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = KlyroTextLimit.takeCodePoints(it, 22) },
                        label = { Text(stringResource(R.string.accent_color_name)) },
                        placeholder = { valid?.let { Text(KlyroFavoriteColors.automatic(it).label) } },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hex, onValueChange = { hex = it.trim().take(9) },
                        label = { Text("HEX") },
                        supportingText = { Text(stringResource(if (duplicate) R.string.accent_duplicate_hex
                            else R.string.accent_hex_help)) },
                        isError = valid == null, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    if (onRemove != null) {
                        TextButton(onClick = { confirmingRemoval = true },
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                            Text(stringResource(R.string.accent_remove), color = colors.danger)
                        }
                    } else {
                        Text(stringResource(R.string.accent_keep_one), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = confirmingRemoval || valid != null,
                    onClick = {
                        if (confirmingRemoval) onRemove?.invoke()
                        else valid?.let { onSave(it, name.takeUnless { candidate -> candidate == item.label }) }
                    },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(if (confirmingRemoval) R.string.accent_remove else R.string.accent_save)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (confirmingRemoval) confirmingRemoval = false else onDismiss() },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                ) { Text(stringResource(R.string.accent_cancel)) }
            }
        )
    }
}
