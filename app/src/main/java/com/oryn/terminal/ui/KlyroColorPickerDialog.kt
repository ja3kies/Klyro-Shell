package com.oryn.terminal.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.oryn.terminal.core.KlyroTextLimit
import android.graphics.Color as AndroidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.Button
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
import androidx.compose.ui.semantics.heading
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/**
 * Native HSV panel and saved-color routes share one dialog, one card and one footer.
 * Entering or leaving the saved-color library never applies the color draft.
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
    val paletteStore = palette ?: remember(context) { KlyroAccentPalettePreferences(context) }
    val favorites = paletteStore.state.favorites
    var favoriteName by rememberSaveable { mutableStateOf("") }
    var pendingFavoriteDeletionHex by rememberSaveable { mutableStateOf<String?>(null) }
    var editingFavoriteHex by rememberSaveable { mutableStateOf<String?>(null) }
    var showFullReset by rememberSaveable { mutableStateOf(false) }
    var rgbMode by rememberSaveable { mutableStateOf(false) }
    var showFormats by remember { mutableStateOf(false) }
    var rgbDraft by rememberSaveable(initialArgb) { mutableStateOf<String?>(null) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var samplingFailed by remember { mutableStateOf(false) }
    var samplingInFlight by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val openImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            samplingInFlight = true
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { readPickerBitmap(context, uri) }
                photo = bitmap
                samplingFailed = bitmap == null
                samplingInFlight = false
            }
        }
    }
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
    val pickerScroll = rememberScrollState()
    val libraryScroll = rememberScrollState()
    fun closeLibrary() { showAdvanced = false }
    val density = androidx.compose.ui.platform.LocalDensity.current
    var hexFocused by remember { mutableStateOf(false) }
    var hexInput by rememberSaveable(initialArgb) {
        mutableStateOf("#%06X".format(initialArgb and 0xFFFFFF))
    }
    fun rgb(): Int = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))
    fun setFromRgb(value: Int, updateOpacity: Boolean = false) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(value or -0x1000000, hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
        hexInput = "#%06X".format(value and 0xFFFFFF)
        if (updateOpacity) alpha = (value ushr 24) / 255f
    }
    fun synchronizeDraft() {
        hexInput = "#%06X".format(rgb() and 0xFFFFFF)
        rgbDraft = null
    }
    fun argb(): Int {
        val hexRgb = hexInput.removePrefix("#").takeIf { KlyroHexInput.isComplete(hexInput) }?.toInt(16)
        return ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or (hexRgb ?: (rgb() and 0xFFFFFF))
    }
    fun position(x: Float, y: Float, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        saturation = pickerPlaneSaturation((x / w).coerceIn(0f, 1f))
        brightness = pickerPlaneValue((y / h).coerceIn(0f, 1f))
        synchronizeDraft()
    }

    // Partial HEX input is a draft too, even when HSV is unchanged.
    val validDraft = KlyroHexInput.isComplete(hexInput) &&
        (rgbDraft == null || parsePickerRgb(rgbDraft.orEmpty()) != null)
    val hasUnsavedColor = argb() != initialArgb || !validDraft
    val chooserTitle = stringResource(if (showAdvanced) R.string.picker_last_colors else R.string.picker_title)
    val currentArgb = argb()
    val currentFavoriteHex = "#%08X".format(currentArgb)
    val canSaveFavorite = KlyroFavoriteColors.canSaveWithoutEviction(favorites, currentFavoriteHex)
    fun saveFavorite() {
        if (!validDraft || !canSaveFavorite) return
        val previous = paletteStore.state
        val next = previous.save(currentFavoriteHex, favoriteName)
        if (previous.visible.any { it.id == colors.accentId } &&
            next.visible.none { it.id == colors.accentId }) commitPalette(next)
        else paletteStore.update(next)
        favoriteName = ""
    }
    val panel = if (colors.dark) colors.sheet else Color.White
    val stroke = colors.modalOutline
    KlyroModalTheme {
        if (pendingFavoriteDeletion == null && editingFavorite == null && !showFullReset && photo == null) Dialog(
            onDismissRequest = {
                if (showAdvanced) closeLibrary()
                else if (!hasUnsavedColor) onDismiss()
            },
            properties = DialogProperties(
                dismissOnBackPress = showAdvanced || !hasUnsavedColor,
                dismissOnClickOutside = !showAdvanced && !hasUnsavedColor,
                decorFitsSystemWindows = false,
                usePlatformDefaultWidth = false
            )
        ) {
            val keyboardController = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            fun closeKeyboard() {
                focusManager.clearFocus()
                keyboardController?.hide()
            }
            Column(
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 370.dp).fillMaxWidth().padding(horizontal = 16.dp)
                    .semantics { paneTitle = chooserTitle },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f, fill = false).testTag("kivii-reference-picker"),
                    shape = RoundedCornerShape(KlyroUiMetrics.pickerCorner), color = panel, contentColor = colors.foreground,
                    border = BorderStroke(KlyroUiMetrics.modalOutlineWidth, stroke)
                ) {
                    if (showAdvanced) PickerSavedColors(
                        favorites = favorites,
                        removedSwatches = paletteStore.state.hidden.filter { item ->
                            favorites.none { it.hex == item.hex }
                        },
                        draftArgb = currentArgb,
                        draftHex = currentFavoriteHex,
                        draftValid = validDraft,
                        favoriteName = favoriteName,
                        canSave = canSaveFavorite,
                        onNameChange = { favoriteName = KlyroTextLimit.takeCodePoints(it, PICKER_NAME_LIMIT) },
                        onImeDone = ::closeKeyboard,
                        onUse = ::applyLibraryColor,
                        onEdit = { editingFavoriteHex = it },
                        onRemove = { pendingFavoriteDeletionHex = it },
                        onReset = { showFullReset = true },
                        modifier = Modifier.verticalScroll(libraryScroll).padding(17.dp)
                    ) else Column(
                        Modifier.verticalScroll(pickerScroll).padding(17.dp)
                    ) {
                        val hueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                        val opaque = Color(rgb())
                        val saturationDescription = stringResource(R.string.picker_plane)
                        val satState = stringResource(R.string.picker_plane_state,
                            (saturation * 100).roundToInt(), (brightness * 100).roundToInt())
                        val planeActions = listOf(
                            stringResource(R.string.picker_more_saturation) to { saturation = (saturation + .05f).coerceIn(0f, 1f) },
                            stringResource(R.string.picker_less_saturation) to { saturation = (saturation - .05f).coerceIn(0f, 1f) },
                            stringResource(R.string.picker_more_brightness) to { brightness = (brightness + .05f).coerceIn(0f, 1f) },
                            stringResource(R.string.picker_less_brightness) to { brightness = (brightness - .05f).coerceIn(0f, 1f) }
                        )
                        Canvas(
                            Modifier.fillMaxWidth().aspectRatio(1.90f)
                                .testTag("kivii-picker-plane")
                                .semantics {
                                    contentDescription = saturationDescription
                                    stateDescription = satState
                                    customActions = planeActions.map { (label, update) ->
                                        CustomAccessibilityAction(label) { update(); synchronizeDraft(); true }
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures { position(it.x, it.y, size.width, size.height) }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures(onDragStart = { position(it.x, it.y, size.width, size.height) }) { change, _ ->
                                        position(change.position.x, change.position.y, size.width, size.height)
                                        change.consume()
                                    }
                                }
                        ) {
                            // Clip only the gradient, not the marker near rounded corners.
                            val gradientClip = Path().apply {
                                addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(22.dp.toPx())))
                            }
                            clipPath(gradientClip) {
                                drawRect(Brush.horizontalGradient(
                                    0f to Color.White,
                                    .5f to androidx.compose.ui.graphics.lerp(Color.White, hueColor, .41f),
                                    1f to hueColor
                                ))
                                drawRect(Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    PICKER_VALUE_KNEE to Color.Black.copy(alpha = 1f - PICKER_VALUE_AT_KNEE),
                                    1f to Color.Black
                                ))
                            }
                            val gutter = 9.dp.toPx()
                            val center = Offset(
                                (pickerPlaneX(saturation) * size.width).coerceIn(gutter, size.width - gutter),
                                (pickerPlaneY(brightness) * size.height).coerceIn(gutter, size.height - gutter)
                            )
                            drawCircle(Color.Black.copy(alpha = .46f), radius = 7.6.dp.toPx(), center = center,
                                style = Stroke(1.dp.toPx()))
                            drawCircle(Color.White, radius = 7.dp.toPx(), center = center,
                                style = Stroke(2.6.dp.toPx()))
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val pick = stringResource(R.string.picker_sample)
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .clickable(enabled = !samplingInFlight, role = Role.Button, onClickLabel = pick) {
                                        samplingFailed = false
                                        openImage.launch("image/*")
                                    }.semantics { contentDescription = pick },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(R.drawable.hugeicons_color_picker), null,
                                    Modifier.size(25.dp), tint = colors.muted)
                            }
                            Column(Modifier.weight(1f)) {
                                val hueLabel = stringResource(R.string.picker_hue)
                                val opacityLabel = stringResource(R.string.picker_opacity)
                                ReferencePickerSlider(
                                    value = (hue + 343f) % 360f, range = 0f..359.99f, description = hueLabel,
                                    spokenValue = "${hue.roundToInt()}°", thumb = hueColor,
                                    onChange = { hue = (it + 17f) % 360f; synchronizeDraft() },
                                    gradient = pickerHueStops
                                )
                                ReferencePickerSlider(
                                    value = alpha, range = 0f..1f, description = opacityLabel,
                                    spokenValue = "${(alpha * 100).roundToInt()}%", thumb = opaque,
                                    onChange = { alpha = it }, gradient = listOf(opaque.copy(alpha = 0f), opaque),
                                    checker = true
                                )
                            }
                        }
                        val formatControl: @Composable (Modifier) -> Unit = { modifier ->
                            Box(modifier) {
                                PickerCapsule(Modifier.fillMaxWidth(), panel, stroke) {
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(role = Role.Button) { showFormats = true }
                                            .padding(horizontal = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(if (rgbMode) "RGB" else "Hex", maxLines = 1)
                                        PickerChevrons(colors.muted)
                                    }
                                }
                                DropdownMenu(expanded = showFormats, onDismissRequest = { showFormats = false }) {
                                    DropdownMenuItem(text = { Text("Hex") }, onClick = {
                                        rgbMode = false; rgbDraft = null; showFormats = false
                                    })
                                    DropdownMenuItem(text = { Text("RGB") }, onClick = {
                                        if (!validDraft) synchronizeDraft()
                                        rgbMode = true; showFormats = false
                                    })
                                }
                            }
                        }
                        val valueControl: @Composable (Modifier) -> Unit = { modifier ->
                            val inputLabel = stringResource(if (rgbMode) R.string.picker_rgb else R.string.picker_hex)
                            PickerCapsule(modifier, panel,
                                if (hexFocused) colors.accent else stroke) {
                                BasicTextField(
                                    value = if (rgbMode) rgbDraft ?: pickerRgbText(rgb()) else hexInput,
                                    onValueChange = { change ->
                                        if (rgbMode) {
                                            rgbDraft = change.take(32)
                                            parsePickerRgb(rgbDraft.orEmpty())?.let { setFromRgb(it) }
                                        } else {
                                            hexInput = KlyroHexInput.sanitize(change)
                                            if (KlyroHexInput.isComplete(hexInput)) {
                                                setFromRgb(hexInput.substring(1).toInt(16))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.labelLarge.copy(color = colors.foreground,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                                    decorationBox = { input ->
                                        Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center) { input() }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                        .onFocusChanged { hexFocused = it.isFocused }
                                        .semantics { contentDescription = inputLabel }
                                        .testTag("kivii-picker-value")
                                )
                            }
                        }
                        val opacityControl: @Composable (Modifier) -> Unit = { modifier ->
                            PickerCapsule(modifier, panel, stroke) {
                                Text("${(alpha * 100).roundToInt()}%", maxLines = 1,
                                    modifier = Modifier.testTag("kivii-picker-opacity-value"))
                            }
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            // At large system text, keep the full editable value on its own row.
                            val stack = maxWidth < 220.dp || (maxWidth < 330.dp && density.fontScale > 1.3f)
                            if (stack) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        formatControl(Modifier.weight(1f))
                                        opacityControl(Modifier.weight(1f))
                                    }
                                    valueControl(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    formatControl(Modifier.weight(if (rgbMode) .8f else 1.08f))
                                    valueControl(Modifier.weight(if (rgbMode) 1.5f else 1f))
                                    opacityControl(Modifier.weight(.7f))
                                }
                            }
                        }
                        if (!validDraft) Text(stringResource(if (rgbMode) R.string.picker_invalid_rgb else R.string.picker_invalid_hex),
                            style = MaterialTheme.typography.labelSmall, color = colors.danger,
                            modifier = Modifier.padding(top = KlyroUiMetrics.spaceXs).semantics { liveRegion = LiveRegionMode.Polite })
                        if (samplingFailed) Text(stringResource(R.string.picker_sample_failed),
                            style = MaterialTheme.typography.labelSmall, color = colors.danger,
                            modifier = Modifier.padding(top = KlyroUiMetrics.spaceXs).semantics { liveRegion = LiveRegionMode.Polite })
                        val lastColors = stringResource(R.string.picker_last_colors)
                        PickerCapsule(Modifier.fillMaxWidth().padding(top = 10.dp), panel, stroke) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch).clickable(role = Role.Button) {
                                    closeKeyboard()
                                    showAdvanced = true
                                }.padding(horizontal = 16.dp).testTag("kivii-picker-last-colors"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(lastColors)
                                Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
                                    Modifier.size(KlyroUiMetrics.glyphSmall), tint = colors.muted)
                            }
                        }
                        if (favorites.isEmpty()) Text(stringResource(R.string.picker_no_saved_colors),
                            color = colors.muted, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = KlyroUiMetrics.spaceMd).testTag("kivii-picker-empty"))
                        else BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 9.dp)) {
                            val columnLimit = if (density.fontScale > 1.3f) 4 else 8
                            val columns = (maxWidth.value / KlyroUiMetrics.minTouch.value)
                                .toInt().coerceIn(1, columnLimit)
                            Column {
                                favorites.chunked(columns).forEach { row ->
                                    Row(Modifier.fillMaxWidth()) {
                                        row.forEach { favorite ->
                                            val (hex, label) = favorite
                                            val swatch = AndroidColor.parseColor(hex)
                                            val isCurrent = swatch == currentArgb
                                            Box(
                                                Modifier.weight(1f).height(KlyroUiMetrics.minTouch)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(role = Role.Button) {
                                                        setFromRgb(swatch, updateOpacity = true)
                                                        rgbDraft = null
                                                    }.semantics { contentDescription = "$label, $hex"; selected = isCurrent }
                                                    .testTag("kivii-picker-swatch-$hex"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    Modifier.size(27.dp).border(2.dp,
                                                        if (isCurrent) colors.foreground else Color.Transparent,
                                                        RoundedCornerShape(7.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Surface(
                                                        Modifier.size(19.dp), RoundedCornerShape(4.dp),
                                                        color = Color(swatch),
                                                        border = BorderStroke(1.dp, colors.foreground.copy(alpha = .23f))
                                                    ) {}
                                                }
                                            }
                                        }
                                        repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
                // Outside the reproduced card: Android action footer keeps Apply explicit and
                // reachable when the keyboard or a short window clips the scrolling body.
                Surface(
                    modifier = Modifier.testTag("kivii-picker-footer"),
                    shape = RoundedCornerShape(KlyroUiMetrics.modalFooterCorner), color = panel, border = BorderStroke(KlyroUiMetrics.modalOutlineWidth, stroke)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showAdvanced) {
                            KlyroModalQuietButton(onClick = { closeKeyboard(); closeLibrary() }) {
                                Text(stringResource(R.string.picker_library_back))
                            }
                            KlyroModalPrimaryButton(enabled = validDraft && canSaveFavorite,
                                onClick = { saveFavorite(); closeKeyboard() }) {
                                Text(stringResource(R.string.picker_library_save),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        } else {
                            KlyroModalQuietButton(onClick = onDismiss) {
                                Text(stringResource(R.string.accent_cancel))
                            }
                            KlyroModalPrimaryButton(enabled = validDraft, onClick = { onApply(KlyroColors.customId(argb())) }) {
                                Text(stringResource(R.string.picker_apply))
                            }
                        }
                    }
                }
            }
        }
        photo?.let { bitmap ->
            KlyroDialog(
                onDismissRequest = { photo = null },
                title = { Text(stringResource(R.string.picker_sample)) },
                text = {
                    val sampleDescription = stringResource(R.string.picker_sample_hint)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(sampleDescription)
                        Image(bitmap.asImageBitmap(), sampleDescription,
                            Modifier.fillMaxWidth().heightIn(max = 280.dp).aspectRatio(bitmap.width.toFloat() / bitmap.height)
                                .pointerInput(bitmap) {
                                    detectTapGestures { point ->
                                        val scale = minOf(size.width.toFloat() / bitmap.width,
                                            size.height.toFloat() / bitmap.height)
                                        val left = (size.width - bitmap.width * scale) / 2f
                                        val top = (size.height - bitmap.height * scale) / 2f
                                        if (scale <= 0f) return@detectTapGestures
                                        val x = kotlin.math.floor((point.x - left) / scale).toInt()
                                        val y = kotlin.math.floor((point.y - top) / scale).toInt()
                                        if (x in 0 until bitmap.width && y in 0 until bitmap.height) {
                                            setFromRgb(bitmap.getPixel(x, y), updateOpacity = true)
                                            rgbDraft = null
                                            photo = null
                                        }
                                    }
                                })
                    }
                },
                confirmButton = { TextButton(onClick = { photo = null }) { Text(stringResource(R.string.accent_cancel)) } }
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
            KlyroDialog(
                onDismissRequest = { showFullReset = false },
                containerColor = colors.sheet,
                title = { Text(stringResource(R.string.accent_full_reset_request)) },
                text = { Text(stringResource(R.string.accent_full_reset_description)) },
                confirmButton = {
                    KlyroModalDangerButton(
                        onClick = {
                            KlyroAccentRotationPreferences(context).setCadence(AccentRotationCadence.OFF)
                            commitPalette(paletteStore.fullReset())
                            showFullReset = false
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                    ) { Text(stringResource(R.string.accent_full_reset)) }
                },
                dismissButton = {
                    KlyroModalQuietButton(onClick = { showFullReset = false },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text(stringResource(R.string.accent_cancel))
                    }
                }
            )
        }
        pendingFavoriteDeletion?.let { favorite ->
            KlyroDialog(
                onDismissRequest = { pendingFavoriteDeletionHex = null },
                containerColor = colors.sheet,
                title = { Text(stringResource(R.string.picker_library_delete_title)) },
                text = { Text(stringResource(R.string.picker_library_delete_body, favorite.label)) },
                confirmButton = {
                    KlyroModalDangerButton(onClick = {
                        commitPalette(paletteStore.state.removeFavorite(favorite.hex))
                        pendingFavoriteDeletionHex = null
                    }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                        Text(stringResource(R.string.accent_remove))
                    }
                },
                dismissButton = {
                    KlyroModalQuietButton(onClick = { pendingFavoriteDeletionHex = null },
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) { Text(stringResource(R.string.accent_cancel)) }
                }
            )
        }
    }
}

/** Management is a page in the picker, not another window. Only Edit and irreversible
 * decisions open their own explicit short dialogs. The footer stays outside this scroll. */
@Composable
private fun PickerSavedColors(
    favorites: List<KlyroFavoriteColors.Favorite>,
    removedSwatches: List<KlyroAccentPalette.Swatch>,
    draftArgb: Int,
    draftHex: String,
    draftValid: Boolean,
    favoriteName: String,
    canSave: Boolean,
    onNameChange: (String) -> Unit,
    onImeDone: () -> Unit,
    onUse: (KlyroAccentPalette.Swatch) -> Unit,
    onEdit: (String) -> Unit,
    onRemove: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKlyroColors.current
    val currentHexLabel = KlyroColorNames.hexLabel(draftArgb)
    val automaticLabel = KlyroColorNames.label(draftArgb)
    val savedLabel = favorites.firstOrNull { it.hex == draftHex }?.label
    Column(
        modifier.fillMaxWidth().testTag("kivii-picker-library"),
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
    ) {
        Text(stringResource(R.string.picker_last_colors), style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() })
        Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)) {
            Column(
                Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceMd),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                    PickerLibrarySwatch(draftArgb)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.picker_library_current_color),
                            style = MaterialTheme.typography.titleSmall)
                        Text(currentHexLabel, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
                OutlinedTextField(
                    shape = KlyroUiMetrics.inputFieldShape,
                    value = favoriteName,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.picker_library_optional_name)) },
                    placeholder = { Text(savedLabel ?: automaticLabel) },
                    supportingText = {
                        Text(stringResource(R.string.picker_library_name_count,
                            KlyroTextLimit.codePointCount(favoriteName), PICKER_NAME_LIMIT))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onImeDone() }),
                    modifier = Modifier.fillMaxWidth().testTag("klyro-accent-favorite-name")
                )
                if (!draftValid) {
                    Text(stringResource(R.string.picker_library_invalid), color = colors.danger,
                        style = MaterialTheme.typography.bodySmall)
                } else if (!canSave) {
                    Text(stringResource(R.string.picker_library_full), color = colors.muted,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (favorites.isEmpty()) {
            Text(stringResource(R.string.picker_no_saved_colors), color = colors.muted,
                style = MaterialTheme.typography.bodySmall)
        }
        favorites.forEach { favorite ->
            val favoriteArgb = AndroidColor.parseColor(favorite.hex)
            val reusableId = KlyroFavoriteColors.selectableAccentId(favorite)
            val active = reusableId == colors.accentId
            val use = stringResource(R.string.picker_library_use_named, favorite.label)
            val unavailable = stringResource(R.string.picker_library_unavailable)
            val current = stringResource(R.string.picker_library_active)
            Surface(shape = RoundedCornerShape(KlyroUiMetrics.controlCorner), color = colors.tile) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                        .padding(end = KlyroUiMetrics.spaceXs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f).heightIn(min = KlyroUiMetrics.minTouch)
                            .clickable(enabled = reusableId != null, role = Role.Button,
                                onClickLabel = use) {
                                if (reusableId != null) onUse(KlyroAccentPalette.Swatch.personal(favorite))
                            }
                            .semantics {
                                if (active) {
                                    selected = true
                                    stateDescription = current
                                } else if (reusableId == null) stateDescription = unavailable
                            }
                            .testTag("saved-color-use-${favorite.hex}")
                            .padding(start = KlyroUiMetrics.spaceSm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                    ) {
                        PickerLibrarySwatch(favoriteArgb)
                        Column(Modifier.weight(1f).padding(vertical = KlyroUiMetrics.spaceXs)) {
                            Text(favorite.label, style = MaterialTheme.typography.bodyMedium)
                            Text(when {
                                active -> current
                                reusableId == null -> unavailable
                                else -> KlyroColorNames.hexLabel(favoriteArgb)
                            }, color = if (active) colors.accent else colors.muted,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = { onEdit(favorite.hex) }, modifier = Modifier.size(KlyroUiMetrics.minTouch)) {
                        Icon(painterResource(R.drawable.hugeicons_pen_01),
                            stringResource(R.string.accent_edit_named, favorite.label),
                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                    }
                    IconButton(onClick = { onRemove(favorite.hex) }, modifier = Modifier.size(KlyroUiMetrics.minTouch)) {
                        Icon(painterResource(R.drawable.hugeicons_trash),
                            stringResource(R.string.picker_library_remove_named, favorite.label),
                            modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
                    }
                }
            }
        }
        if (removedSwatches.isNotEmpty()) {
            Text(stringResource(R.string.picker_archived_colors), style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() })
            removedSwatches.forEach { archived ->
                TextButton(onClick = { onUse(archived) },
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        .testTag("archived-color-use-${archived.id}")) { Text(archived.label) }
            }
        }
        KlyroModalQuietButton(onClick = onReset) { Text(stringResource(R.string.accent_full_reset)) }
    }
}

@Composable
private fun PickerLibrarySwatch(argb: Int) {
    val colors = LocalKlyroColors.current
    Surface(
        modifier = Modifier.size(24.dp),
        shape = CircleShape,
        color = androidx.compose.ui.graphics.lerp(colors.tile, Color(argb).copy(alpha = 1f),
            (argb ushr 24) / 255f),
        border = BorderStroke(1.dp, colors.modalOutline)
    ) {}
}

// Match the reference’s lighter field while keeping black reachable at the
// very bottom. Use the same invertible curves for the field, touch and thumb.
private const val PICKER_NAME_LIMIT = 22
private const val PICKER_VALUE_KNEE = .955f
private const val PICKER_VALUE_AT_KNEE = .32f

private fun pickerPlaneSaturation(x: Float): Float =
    if (x <= .5f) x * .82f else .41f + (x - .5f) * 1.18f

private fun pickerPlaneX(saturation: Float): Float =
    if (saturation <= .41f) saturation / .82f else .5f + (saturation - .41f) / 1.18f

private fun pickerPlaneValue(y: Float): Float =
    if (y <= PICKER_VALUE_KNEE) 1f - y * (1f - PICKER_VALUE_AT_KNEE) / PICKER_VALUE_KNEE
    else (1f - y) * PICKER_VALUE_AT_KNEE / (1f - PICKER_VALUE_KNEE)

private fun pickerPlaneY(value: Float): Float =
    if (value >= PICKER_VALUE_AT_KNEE) (1f - value) * PICKER_VALUE_KNEE / (1f - PICKER_VALUE_AT_KNEE)
    else 1f - value * (1f - PICKER_VALUE_KNEE) / PICKER_VALUE_AT_KNEE

private val pickerHueStops = (0..60).map { index ->
    Color(AndroidColor.HSVToColor(floatArrayOf((index * 6f + 17f) % 360f, 1f, 1f)))
}

internal fun parsePickerRgb(raw: String): Int? {
    val channels = raw.split(',')
    if (channels.size != 3) return null
    val values = channels.map { channel ->
        val value = channel.trim()
        if (value.isEmpty() || value.length > 3 || value.any { it !in '0'..'9' }) return null
        value.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
    }
    return AndroidColor.rgb(values[0], values[1], values[2])
}

private fun pickerRgbText(value: Int): String =
    "${AndroidColor.red(value)}, ${AndroidColor.green(value)}, ${AndroidColor.blue(value)}"

@Composable
private fun PickerCapsule(modifier: Modifier, surface: Color, stroke: Color, content: @Composable () -> Unit) {
    Surface(modifier, RoundedCornerShape(percent = 50), color = surface,
        border = BorderStroke(KlyroUiMetrics.modalOutlineWidth, stroke), shadowElevation = 1.dp) {
        Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

@Composable
private fun PickerChevrons(tint: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
            Modifier.size(12.dp).rotate(-90f), tint = tint)
        Icon(painterResource(R.drawable.hugeicons_chevron_right), null,
            Modifier.size(12.dp).rotate(90f), tint = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReferencePickerSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    description: String,
    spokenValue: String,
    thumb: Color,
    onChange: (Float) -> Unit,
    gradient: List<Color>,
    checker: Boolean = false
) {
    // Slider supplies native tap, drag, D-pad and TalkBack progress actions.
    // The thin custom track and ring are drawn separately from its interactive hit area.
    Slider(
        value = value, onValueChange = onChange, valueRange = range,
        modifier = Modifier.fillMaxWidth().height(29.dp).semantics {
            contentDescription = description
            stateDescription = spokenValue
        },
        thumb = {
            Box(
                Modifier.size(16.dp).background(thumb, CircleShape)
                    .border(2.4.dp, Color.White, CircleShape)
            )
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                if (size.width <= 0f || size.height <= 0f) return@Canvas
                val radius = CornerRadius(size.height / 2f)
                val path = Path().apply {
                    addRoundRect(RoundRect(Rect(Offset.Zero, size), radius))
                }
                clipPath(path) {
                    if (checker) {
                        val square = 4.dp.toPx()
                        val columns = kotlin.math.ceil(size.width / square).toInt()
                        val rows = kotlin.math.ceil(size.height / square).toInt()
                        repeat(rows) { row ->
                            repeat(columns) { col ->
                                drawRect(if ((row + col) % 2 == 0) Color(0xFFE7ECF0) else Color(0xFFBDCAD4),
                                    Offset(col * square, row * square), Size(square, square))
                            }
                        }
                    }
                    drawRect(Brush.horizontalGradient(gradient))
                    drawRoundRect(Color.Black.copy(alpha = .14f), cornerRadius = radius,
                        style = Stroke(1.dp.toPx()))
                }
            }
        }
    )
}

private fun readPickerBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    if (uri.scheme != "content") return null
    return try {
        val resolver = context.contentResolver
        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth < 1 || options.outHeight < 1) return null
        var sampleSize = 1
        val longest = maxOf(options.outWidth, options.outHeight)
        while (longest / sampleSize > 1440) sampleSize *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sampleSize
        options.inPreferredConfig = Bitmap.Config.ARGB_8888
        resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
    } catch (_: java.io.IOException) { null }
    catch (_: SecurityException) { null }
    catch (_: IllegalArgumentException) { null }
}
