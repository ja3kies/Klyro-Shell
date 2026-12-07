package com.oryn.terminal.ui

import com.oryn.terminal.core.KlyroCounts
import com.oryn.terminal.core.KlyroTextLimit
import android.graphics.Color as AndroidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/**
 * Original native Compose translation of the Moduix React color-picker concept.
 * The picker stays INSIDE its dialog; no popup/portal can appear behind it.
 * Custom ARGB colors persist, with AA contrast enforced by KlyroColors.
 */
@Composable
internal fun KlyroColorPickerDialog(
    initialArgb: Int,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
    palette: KlyroAccentPalettePreferences? = null,
    onPaletteAccentChanged: (String) -> Unit = {}
) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val paletteStore = palette ?: remember(context) { KlyroAccentPalettePreferences(context) }
    val favorites = paletteStore.state.favorites
    var favoriteName by rememberSaveable { mutableStateOf("") }
    var pendingFavoriteDeletionHex by rememberSaveable { mutableStateOf<String?>(null) }
    var editingFavoriteHex by rememberSaveable { mutableStateOf<String?>(null) }
    var showFullReset by rememberSaveable { mutableStateOf(false) }
    val pendingFavoriteDeletion = favorites.firstOrNull { it.hex == pendingFavoriteDeletionHex }
    val editingFavorite = favorites.firstOrNull { it.hex == editingFavoriteHex }
    fun commitPalette(next: KlyroAccentPalette, preferred: String = colors.accentId) {
        val selected = next.resolvedAccent(preferred).takeIf { it != colors.accentId }
        paletteStore.update(next, activeId = selected)
        selected?.let(onPaletteAccentChanged)
    }
    fun applyLibraryColor(swatch: KlyroAccentPalette.Swatch) {
        val next = paletteStore.state.show(swatch).use(swatch.id)
        paletteStore.update(next, activeId = swatch.id)
        onApply(swatch.id)
    }
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialArgb or -0x1000000, it) }
    }
    var hue by rememberSaveable(initialArgb) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by rememberSaveable(initialArgb) { mutableFloatStateOf(initialHsv[1]) }
    var brightness by rememberSaveable(initialArgb) { mutableFloatStateOf(initialHsv[2]) }
    var alpha by rememberSaveable(initialArgb) {
        mutableFloatStateOf((initialArgb ushr 24) / 255f)
    }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val smallWindow = LocalConfiguration.current.screenHeightDp < 700 ||
        density.fontScale > 1.15f || WindowInsets.ime.getBottom(density) > 0
    var hexFocused by remember { mutableStateOf(false) }
    var hexInput by rememberSaveable(initialArgb) {
        mutableStateOf("#%06X".format(initialArgb and 0xFFFFFF))
    }
    fun rgb(): Int = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))
    fun argb(): Int {
        val hexRgb = hexInput.removePrefix("#").takeIf { KlyroHexInput.isComplete(hexInput) }?.toInt(16)
        return ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or (hexRgb ?: (rgb() and 0xFFFFFF))
    }
    fun position(x: Float, y: Float, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        saturation = (x / w).coerceIn(0f, 1f)
        brightness = (1f - y / h).coerceIn(0f, 1f)
        hexInput = "#%06X".format(rgb() and 0xFFFFFF)
    }

    // Partial HEX input is a draft too, even when HSV is unchanged.
    val hasUnsavedColor = argb() != initialArgb ||
        hexInput != "#%06X".format(initialArgb and 0xFFFFFF)
    KlyroModalTheme {
        if (!showAdvanced && pendingFavoriteDeletion == null && editingFavorite == null && !showFullReset) AlertDialog(
            onDismissRequest = { if (!hasUnsavedColor) onDismiss() },
            modifier = Modifier.imePadding(),
            properties = DialogProperties(
                dismissOnBackPress = !hasUnsavedColor,
                dismissOnClickOutside = !hasUnsavedColor,
                decorFitsSystemWindows = false
            ),
            containerColor = colors.sheet,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            title = { Text("Custom accent", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = if (smallWindow) 360.dp else 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasUnsavedColor) KlyroInlineNotice("Apply or Cancel to close this color draft.")
                    // 44dp tall, full-width input; shortened vertically, not horizontally.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.tile,
                            border = if (hexFocused) androidx.compose.foundation.BorderStroke(1.dp, colors.accent) else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("HEX", style = MaterialTheme.typography.labelSmall,
                                    color = colors.muted)
                                BasicTextField(
                                    value = hexInput,
                                    onValueChange = { input ->
                                        hexInput = KlyroHexInput.sanitize(input)
                                        if (KlyroHexInput.isComplete(hexInput)) {
                                            val hsv = FloatArray(3)
                                            AndroidColor.colorToHSV(
                                                hexInput.substring(1).toInt(16) or -0x1000000,
                                                hsv
                                            )
                                            hue = hsv[0]
                                            saturation = hsv[1]
                                            brightness = hsv[2]
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { keyboardController?.hide() }
                                    ),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        color = colors.foreground
                                    ),
                                    modifier = Modifier.weight(1f)
                                        .onFocusChanged { hexFocused = it.isFocused }
                                        .semantics { contentDescription = "Hex color value" }
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.size(KlyroUiMetrics.minTouch),
                            color = androidx.compose.ui.graphics.lerp(
                                colors.sheet, Color(argb()).copy(alpha = 1f), alpha
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(.5.dp, colors.foreground.copy(alpha = .28f))
                        ) {}
                    }
                    if (!KlyroHexInput.isComplete(hexInput)) {
                        Text("Enter six hexadecimal digits (0–9, A–F).",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.danger,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    // Native HSV area: white/saturated along X, black/bright along Y.
                    Box(
                        modifier = Modifier.fillMaxWidth().height(112.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .semantics {
                                contentDescription = "Saturation and brightness area, drag to choose"
                                stateDescription =
                                    "Saturation ${(saturation * 100).roundToInt()} percent, " +
                                    "brightness ${(brightness * 100).roundToInt()} percent"
                                // Two-dimensional picker also works with TalkBack without touch dragging.
                                customActions = listOf(
                                    CustomAccessibilityAction("Increase saturation") {
                                        saturation = (saturation + .05f).coerceIn(0f, 1f)
                                        hexInput = "#%06X".format(rgb() and 0xFFFFFF)
                                        true
                                    },
                                    CustomAccessibilityAction("Decrease saturation") {
                                        saturation = (saturation - .05f).coerceIn(0f, 1f)
                                        hexInput = "#%06X".format(rgb() and 0xFFFFFF)
                                        true
                                    },
                                    CustomAccessibilityAction("Increase brightness") {
                                        brightness = (brightness + .05f).coerceIn(0f, 1f)
                                        hexInput = "#%06X".format(rgb() and 0xFFFFFF)
                                        true
                                    },
                                    CustomAccessibilityAction("Decrease brightness") {
                                        brightness = (brightness - .05f).coerceIn(0f, 1f)
                                        hexInput = "#%06X".format(rgb() and 0xFFFFFF)
                                        true
                                    }
                                )
                            }
                    ) {
                        Canvas(
                            modifier = Modifier.fillMaxWidth().height(112.dp)
                                .pointerInput(hue) {
                                    detectTapGestures { offset ->
                                        position(offset.x, offset.y, size.width, size.height)
                                    }
                                }
                                .pointerInput(hue) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            position(offset.x, offset.y, size.width, size.height)
                                        },
                                        onDrag = { change, _ ->
                                            position(change.position.x, change.position.y, size.width, size.height)
                                            change.consume()
                                        }
                                    )
                                }
                        ) {
                            // Smooth GPU gradients: white→hue horizontally,
                            // clear→black vertically. No visible 28×20 tile grid.
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.White, Color(AndroidColor.HSVToColor(
                                        floatArrayOf(hue, 1f, 1f)
                                    )))
                                ),
                                size = size
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black)
                                ),
                                size = size
                            )
                            drawCircle(
                                color = Color.Black,
                                radius = 10.dp.toPx(),
                                center = Offset(saturation * size.width, (1f - brightness) * size.height)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 7.dp.toPx(),
                                center = Offset(saturation * size.width, (1f - brightness) * size.height)
                            )
                            drawCircle(
                                color = if (brightness > .55f) Color.Black else Color.White,
                                radius = 4.dp.toPx(),
                                center = Offset(saturation * size.width, (1f - brightness) * size.height)
                            )
                        }
                    }
                    Text("Hue · ${hue.roundToInt()}°", style = MaterialTheme.typography.labelMedium)
                    // Draw an actual rainbow under the native slider: the
                    // Material3 default accent track gives no hue feedback.
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Canvas(Modifier.fillMaxWidth().height(KlyroUiMetrics.minTouch)) {
                            val track = KlyroUiMetrics.iosSliderTrack.toPx()
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Red, Color.Yellow, Color.Green,
                                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                    )
                                ),
                                topLeft = Offset(0f, (size.height - track) / 2f),
                                size = Size(size.width, track),
                                cornerRadius = CornerRadius(track / 2f)
                            )
                        }
                        KlyroThinSlider(
                            value = hue,
                            onValueChange = {
                                hue = it
                                hexInput = "#%06X".format(rgb() and 0xFFFFFF)
                            },
                            valueRange = 0f..360f,
                            valueLabel = "${hue.roundToInt()}°",
                            showTrack = false,
                            modifier = Modifier.semantics { contentDescription = "Hue in degrees" }
                        )
                    }
                    val hiddenColors = paletteStore.state.hidden
                    if (hiddenColors.isNotEmpty()) {
                        Text(stringResource(R.string.accent_library), style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                            items(hiddenColors, key = { it.id }) { saved ->
                                val swatch = KlyroColors.create(colors.dark, saved.id)
                                Button(
                                    onClick = { applyLibraryColor(saved) },
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                        .testTag("archived-color-use-${saved.id}"),
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = swatch.accent, contentColor = swatch.onAccent
                                    )
                                ) { Text(saved.label) }
                            }
                        }
                    }
                    TextButton(
                        onClick = { showAdvanced = true },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Opacity & saved colors") }
                }
            },
            confirmButton = {
                Button(
                    enabled = KlyroHexInput.isComplete(hexInput),
                    onClick = { onApply(KlyroColors.customId(argb())) },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
            }
        )
        if (showAdvanced && pendingFavoriteDeletion == null && editingFavorite == null && !showFullReset) {
            val currentFavoriteHex = "#%08X".format(argb())
            val hasFavoriteSpace = KlyroFavoriteColors.canSaveWithoutEviction(favorites, currentFavoriteHex)
            AlertDialog(
                onDismissRequest = { showAdvanced = false },
                modifier = Modifier.imePadding(),
                properties = DialogProperties(decorFitsSystemWindows = false),
                containerColor = colors.sheet,
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                title = { Text("Opacity & saved colors") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Opacity · " + (alpha * 100f).roundToInt() + "%",
                            style = MaterialTheme.typography.labelMedium)
                        KlyroThinSlider(
                            value = alpha,
                            onValueChange = { alpha = it },
                            valueRange = 0f..1f,
                            valueLabel = "${(alpha * 100f).roundToInt()}%",
                            modifier = Modifier.fillMaxWidth().semantics {
                                contentDescription = "Opacity"
                            }
                        )
                        Text("My colors", style = MaterialTheme.typography.titleSmall)
                        val previousLabel = favorites.firstOrNull { it.hex == currentFavoriteHex }?.label
                        val colorName = KlyroColorNames.label(argb())
                        val currentHexLabel = KlyroColorNames.hexLabel(argb())
                        Text(if (colorName == currentHexLabel) colorName else "$colorName · $currentHexLabel",
                            style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = favoriteName,
                            onValueChange = { favoriteName = KlyroTextLimit.takeCodePoints(it, 22) },
                            label = { Text("Custom name (optional)") },
                            placeholder = { Text(previousLabel ?: colorName) },
                            supportingText = { Text(KlyroCounts.remainingCharacters(
                                22 - KlyroTextLimit.codePointCount(favoriteName))) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                            modifier = Modifier.fillMaxWidth().testTag("klyro-accent-favorite-name")
                        )
                        if (!hasFavoriteSpace) {
                            Text(
                                "Saved colors are full. Remove a color before adding another.",
                                color = colors.muted, style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (favorites.isNotEmpty()) Text(stringResource(R.string.accent_hidden_hint),
                            color = colors.muted, style = MaterialTheme.typography.labelSmall)
                        favorites.forEach { favorite ->
                            val reusableId = KlyroFavoriteColors.selectableAccentId(favorite)
                            val active = reusableId == colors.accentId
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = KlyroUiMetrics.minTouch),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f)
                                        .heightIn(min = KlyroUiMetrics.minTouch)
                                        .clip(RoundedCornerShape(KlyroUiMetrics.controlCorner))
                                        .clickable(
                                            enabled = reusableId != null,
                                            role = Role.Button,
                                            onClickLabel = if (reusableId != null)
                                                "Use saved color ${favorite.label}" else null
                                        ) {
                                            if (reusableId != null) {
                                                applyLibraryColor(KlyroAccentPalette.Swatch.personal(favorite))
                                            }
                                        }
                                        .semantics {
                                            contentDescription = if (reusableId != null)
                                                "Use saved color ${favorite.label}"
                                            else "Saved color ${favorite.label}, not available as an accent"
                                            if (active) {
                                                selected = true
                                                stateDescription = "Current accent"
                                            } else if (reusableId == null) {
                                                stateDescription = "Only colors from the app palette can be set as the accent"
                                            }
                                        }
                                        .testTag("saved-color-use-${favorite.hex}")
                                        .padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(24.dp),
                                        color = androidx.compose.ui.graphics.lerp(colors.sheet,
                                            Color(AndroidColor.parseColor(favorite.hex)).copy(alpha = 1f),
                                            (AndroidColor.parseColor(favorite.hex) ushr 24) / 255f),
                                        shape = CircleShape,
                                        border = androidx.compose.foundation.BorderStroke(.5.dp, colors.foreground.copy(alpha = .28f))
                                    ) {}
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(favorite.label, maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            when {
                                                active -> "In use"
                                                reusableId == null -> "Not an accent color"
                                                else -> "Use"
                                            },
                                            color = if (active) colors.accent else colors.muted,
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                TextButton(
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                        .semantics { contentDescription = "Edit saved color ${favorite.label}" },
                                    onClick = { editingFavoriteHex = favorite.hex }
                                ) { Text("Edit") }
                                TextButton(
                                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                                        .semantics { contentDescription = "Remove saved color ${favorite.label}" },
                                    onClick = { pendingFavoriteDeletionHex = favorite.hex }
                                ) { Text("Remove", color = colors.danger) }
                            }
                        }

                        TextButton(
                            onClick = { showFullReset = true },
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) { Text(stringResource(R.string.accent_full_reset), color = colors.danger) }

                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val previous = paletteStore.state
                            val next = previous.save(currentFavoriteHex, favoriteName)
                            if (previous.visible.any { it.id == colors.accentId } &&
                                next.visible.none { it.id == colors.accentId }) commitPalette(next)
                            else paletteStore.update(next)
                            favoriteName = ""
                            keyboardController?.hide()
                        },
                        enabled = KlyroHexInput.isComplete(hexInput) && hasFavoriteSpace,
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text("Save current color") }
                },
                dismissButton = {
                    TextButton(onClick = { showAdvanced = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text("Done")
                    }
                }
            )
        }
        editingFavorite?.let { favorite ->
            KlyroPaletteColorEditor(
                item = KlyroAccentPalette.Swatch.personal(favorite),
                canUseHex = { paletteStore.state.canEditColor("custom:${favorite.hex}", it) },
                onSave = { hex, name ->
                    val next = paletteStore.state.editFavorite(favorite.hex, hex, name)
                    val oldId = KlyroFavoriteColors.selectableAccentId(favorite)
                    val newId = "custom:$hex"
                    val wasShown = paletteStore.state.visible.any { it.id == oldId }
                    if (colors.accentId == oldId && wasShown) commitPalette(next, newId)
                    else paletteStore.update(next)
                    editingFavoriteHex = null
                },
                onRemove = {
                    editingFavoriteHex = null
                    pendingFavoriteDeletionHex = favorite.hex
                },
                onDismiss = { editingFavoriteHex = null }
            )
        }
        if (showFullReset) {
            AlertDialog(
                onDismissRequest = { showFullReset = false },
                containerColor = colors.sheet,
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                title = { Text(stringResource(R.string.accent_full_reset_request)) },
                text = { Text(stringResource(R.string.accent_full_reset_description)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            KlyroAccentRotationPreferences(context).setCadence(AccentRotationCadence.OFF)
                            commitPalette(paletteStore.fullReset())
                            showFullReset = false
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text(stringResource(R.string.accent_full_reset), color = colors.danger) }
                },
                dismissButton = {
                    TextButton(onClick = { showFullReset = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text(stringResource(R.string.accent_cancel))
                    }
                }
            )
        }
        pendingFavoriteDeletion?.let { favorite ->
            AlertDialog(
                onDismissRequest = { pendingFavoriteDeletionHex = null },
                shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                containerColor = colors.sheet,
                title = { Text("Remove saved color?") },
                text = { Text("Remove \"${favorite.label}\" from your saved colors?") },
                confirmButton = {
                    TextButton(onClick = {
                        commitPalette(paletteStore.state.removeFavorite(favorite.hex))
                        pendingFavoriteDeletionHex = null
                    }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text("Remove", color = colors.danger)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingFavoriteDeletionHex = null },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text("Cancel") }
                }
            )
        }
    }
}
