package com.oryn.terminal.ui

import com.oryn.terminal.ui.motion.klyroPressScale

import androidx.compose.foundation.LocalIndication
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.animation.core.Spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.ripple
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.snapshotFlow
import com.oryn.terminal.LocalHomePatternVisibility
import com.oryn.terminal.homeSheetPlacedBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import com.oryn.terminal.R

internal const val KLYRO_TOUCH_PRESS_ALPHA = .02f

/**
 * Consistent, low-noise touch feedback for the entire Klyro Compose surface.
 *
 * Keep clicks, haptics, drag gestures, selection and accessibility semantics.
 * Press/drag/hover use subtle ripple alpha, while keyboard focus
 * retains a visible accent state. Foundation clickables read LocalIndication;
 * Material3 controls read RippleConfiguration.
 * This intentionally does not change Android system views or the terminal IME.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroTransparentTouchFeedback(content: @Composable () -> Unit) {
    val focusAccent = LocalKlyroColors.current.accent
    val quietAlpha = RippleAlpha(
        pressedAlpha = KLYRO_TOUCH_PRESS_ALPHA,
        draggedAlpha = KLYRO_TOUCH_PRESS_ALPHA,
        hoveredAlpha = KLYRO_TOUCH_PRESS_ALPHA,
        focusedAlpha = .14f
    )
    CompositionLocalProvider(
        LocalIndication provides ripple(color = focusAccent),
        LocalRippleConfiguration provides RippleConfiguration(
            color = focusAccent,
            rippleAlpha = quietAlpha
        ),
        content = content
    )
}

/**
 * Shared presentation primitives for Klyro sheets, menus and action rows.
 * The caller controls state and effects; no terminal session is ever started here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroSheet(
    onDismissRequest: () -> Unit,
    dismissEnabled: Boolean = true,
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalKlyroColors.current
    // Long Settings pages must open in the expanded detent instead of
    // requiring a second swipe that can collide with nested scrolling.
    // Compact root sheets still size naturally to their content.
    val enabled = rememberUpdatedState(dismissEnabled)
    val closeOwner = rememberUpdatedState(onDismissRequest)
    val dismissal = remember { ModalDismissal() }
    DisposableEffect(dismissal) {
        val id = System.identityHashCode(dismissal).toLong()
        com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.MODAL_OPEN, id)
        onDispose {
            dismissal.dispose()
            com.oryn.terminal.diagnostics.FreezeRecorder.event(com.oryn.terminal.diagnostics.FreezeEvents.Code.MODAL_DISPOSE, id)
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || dismissal.canDismiss(enabled.value) }
    )
    val homePattern = LocalHomePatternVisibility.current
    var measuredSheetSize by remember { mutableStateOf(IntSize.Zero) }
    DisposableEffect(homePattern) {
        onDispose { homePattern?.clearSheet() }
    }
    LaunchedEffect(sheetState, homePattern) {
        if (homePattern != null) {
            snapshotFlow {
                sheetState.targetValue == SheetValue.Hidden && sheetState.currentValue != SheetValue.Hidden
            }.collect { homePattern.closing = it }
        }
    }
    LaunchedEffect(homePattern) {
        if (homePattern != null) {
            snapshotFlow { homePattern.sheetBounds }.collectLatest {
                delay(200)
                homePattern.settleMovement()
            }
        }
    }
    val outlineShape = RoundedCornerShape(
        topStart = KlyroUiMetrics.sheetCorner, topEnd = KlyroUiMetrics.sheetCorner
    )
    // Material owns the rounded surface and its moving anchor. A border on
    // the caller modifier paints before that offset and cuts across the sheet.
    ModalBottomSheet(
        modifier = Modifier.testTag("klyro-modal-sheet")
            .then(if (homePattern != null) Modifier.onSizeChanged {
                measuredSheetSize = it
            } else Modifier),
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissEnabled),
        sheetState = sheetState,
        onDismissRequest = { dismissal.dismiss(enabled.value, !sheetState.isVisible) { closeOwner.value() } },
        containerColor = colors.sheet,
        contentColor = colors.foreground,
        shape = outlineShape,
        dragHandle = if (dismissEnabled && showDragHandle) { { BottomSheetDefaults.DragHandle(color = colors.muted) } } else null,
        content = {
            if (homePattern != null) {
                // LocalView here belongs to the modal's own Android window.
                // Observe the actual anchor offset after layout, not the
                // external modifier coordinates before the sheet is placed.
                val dialogView = LocalView.current
                LaunchedEffect(sheetState, homePattern, dialogView) {
                    val origin = IntArray(2)
                    snapshotFlow {
                        measuredSheetSize to runCatching { sheetState.requireOffset() }.getOrNull()
                    }.collect { (sheetSize, offset) ->
                        dialogView.getLocationOnScreen(origin)
                        homePattern.updateSheet(homeSheetPlacedBounds(
                            origin[0], origin[1], dialogView.width, sheetSize, offset
                        ))
                    }
                }
            }
            content()
        }
    )
}

/** Consistent 22sp title for all root Klyro bottom sheets. */
@Composable
internal fun KlyroSheetTitle(title: String, modifier: Modifier = Modifier) {
    val colors = LocalKlyroColors.current
    Text(title, modifier = modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold, color = colors.foreground,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun KlyroSectionHeading(title: String, subtitle: String? = null) {
    val colors = LocalKlyroColors.current
    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.foreground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = colors.muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Display-only: offer line-break opportunities at path separators so a long
 * token (path, identifier) wraps between segments instead of mid-word. */
internal fun String.allowBreaksAtSeparators(): String = replace("/", "/\u200B")

@Composable
internal fun KlyroActionRow(
    label: String,
    icon: Int,
    onClick: () -> Unit,
    subtitle: String? = null,
    destructive: Boolean = false,
    trailing: Boolean = false,
    iconWell: Boolean = false,
    enabled: Boolean = true,
    expanded: Boolean? = null
) {
    val colors = LocalKlyroColors.current
    val motionEnabled = rememberHomeMotionEnabled()
    val chevronRotation by animateFloatAsState(
        if (expanded == true) 90f else 0f,
        if (motionEnabled) tween(180) else snap(),
        label = "action-row-chevron"
    )
    val ink = if (!enabled) colors.muted else if (destructive) colors.danger else colors.muted
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = KlyroUiMetrics.minTouch)
            .clickable(interactionSource = pressSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled, role = Role.Button,
                onClickLabel = label, onClick = onClick)
            .semantics {
                contentDescription = if (subtitle.isNullOrBlank()) label else "$label. $subtitle"
                if (!enabled) stateDescription = "Unavailable"
                else if (destructive) stateDescription = "Destructive action"
            }
            .klyroPressScale(pressed, enabled)
            .padding(horizontal = KlyroUiMetrics.spaceLg, vertical = KlyroUiMetrics.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconWell) {
            Box(
                Modifier.size(KlyroUiMetrics.iconWell)
                    .background(ink.copy(alpha = .09f),
                        RoundedCornerShape(KlyroUiMetrics.controlCorner)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = ink,
                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
            }
        } else {
            Icon(painterResource(icon), contentDescription = null, tint = ink,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        }
        Column(Modifier.weight(1f)) {
            Text(label.allowBreaksAtSeparators(), color = if (!enabled) colors.muted else if (destructive)
                colors.danger else colors.foreground,
                fontWeight = if (subtitle == null) FontWeight.Medium else FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineBreak = LineBreak.Simple, hyphens = Hyphens.None))
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle.allowBreaksAtSeparators(), color = colors.muted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineBreak = LineBreak.Simple, hyphens = Hyphens.None))
            }
        }
        if (trailing || expanded != null) {
            Icon(painterResource(R.drawable.hugeicons_chevron_right),
                contentDescription = null, tint = colors.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                    .rotate(if (expanded != null) chevronRotation else 0f))
        }
    }
}

@Composable
internal fun KlyroMenuItem(
    label: String,
    icon: Int,
    destructive: Boolean = false,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val ink = if (!enabled) colors.muted else if (destructive) colors.danger else colors.foreground
    DropdownMenuItem(
        text = { Text(label, color = ink,
            fontWeight = if (emphasized) FontWeight.SemiBold else null) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = ink,
            modifier = Modifier.size(KlyroUiMetrics.glyphSmall)) },
        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
            .semantics {
                contentDescription = label
                if (!enabled) stateDescription = "Unavailable"
                else if (destructive) stateDescription = "Destructive action"
            },
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
internal fun KlyroLicenseDialog(
    title: String,
    assetPath: String,
    onDismissRequest: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val license by produceState<String?>(null, context, assetPath) {
        value = null
        value = withContext(Dispatchers.IO) {
            try {
                context.assets.open(assetPath).bufferedReader().use { it.readText() }
            } catch (_: java.io.IOException) {
                "Licence unavailable in this build."
            }
        }
    }
    KlyroDialog(
        modifier = Modifier.testTag("klyro-license-dialog"),
        onDismissRequest = onDismissRequest,
        containerColor = colors.sheet,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = KlyroUiMetrics.paletteListMax)
                .verticalScroll(rememberScrollState())) {
                Text(
                    license ?: "Loading licence…",
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.foreground
                )
            }
        },
        confirmButton = {
            KlyroModalQuietButton(onClick = onDismissRequest) { Text(stringResource(R.string.action_close)) }
        }
    )
}

/** Reusable, screen-reader-visible feedback without a modal or repeated toast. */
@Composable
internal fun KlyroInlineNotice(message: String, isError: Boolean = false) {
    val colors = LocalKlyroColors.current
    Surface(
        color = if (isError) colors.dangerContainer else colors.tile,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
    ) {
        Text(
            message.allowBreaksAtSeparators(),
            modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceMd)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = if (isError) colors.danger else colors.foreground,
            style = MaterialTheme.typography.bodySmall.copy(
                lineBreak = LineBreak.Simple, hyphens = Hyphens.None)
        )
    }
}

/** Shared empty state with an explicit, accessible recovery action. */
@Composable
internal fun KlyroEmptyState(
    title: String,
    detail: String,
    actionLabel: String,
    onAction: () -> Unit,
    /** Forward chevrons imply navigation; retry/clear actions are not destinations. */
    trailing: Boolean = true
) {
    val colors = LocalKlyroColors.current
    Surface(color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            Text(title, color = colors.foreground, fontWeight = FontWeight.SemiBold)
            Text(detail, color = colors.muted, style = MaterialTheme.typography.bodySmall)
            KlyroPrimaryButton(onClick = onAction) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
                if (trailing) {
                    Icon(
                        painterResource(R.drawable.hugeicons_chevron_right),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** iOS-inspired restrained slider shared by font, hue and opacity settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroThinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    showTrack: Boolean = true,
    valueLabel: String? = null
) {
    val colors = LocalKlyroColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val dragging by interactionSource.collectIsDraggedAsState()
    val motion = rememberHomeMotionEnabled()
    val thumbScale by animateFloatAsState(if (dragging && motion) 1.13f else 1f,
        if (!motion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "slider-drag-feedback")
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val labelOffset = with(LocalDensity.current) {
        -(KlyroUiMetrics.iosSliderThumb + 8.dp).roundToPx()
    }
    Slider(
        interactionSource = interactionSource,
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch).semantics {
            if (valueLabel != null) stateDescription = valueLabel
        },
        colors = SliderDefaults.colors(
            thumbColor = colors.foreground,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.muted
        ),
        thumb = {
            Box(
                Modifier.size(KlyroUiMetrics.iosSliderThumb)
                    .graphicsLayer {
                        // Stretch along the drag axis, instead of swelling in every direction.
                        scaleX = thumbScale
                        scaleY = 1f - (thumbScale - 1f) * .35f
                    }
                    .shadow(if (dragging || pressed) 4.dp else 2.dp, CircleShape)
                    .background(colors.foreground, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (valueLabel != null && (dragging || pressed || focused)) {
                    Popup(
                        alignment = Alignment.BottomCenter,
                        offset = IntOffset(0, labelOffset),
                        properties = PopupProperties(
                            focusable = false,
                            dismissOnBackPress = false,
                            dismissOnClickOutside = false
                        )
                    ) {
                        Surface(
                            modifier = Modifier.clearAndSetSemantics { },
                            color = colors.foreground,
                            contentColor = colors.chrome,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(valueLabel, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        track = { state ->
            if (showTrack) {
                Box(
                    Modifier.fillMaxWidth().height(KlyroUiMetrics.iosSliderTrack)
                        .background(colors.muted, CircleShape)
                ) {
                    val range = valueRange.endInclusive - valueRange.start
                    val progress = if (range > 0f) {
                        ((state.value - valueRange.start) / range).coerceIn(0f, 1f)
                    } else 0f
                    Box(
                        Modifier.fillMaxWidth(progress)
                            .height(KlyroUiMetrics.iosSliderTrack)
                            .background(colors.accent, CircleShape)
                    )
                }
            } else {
                Spacer(Modifier.fillMaxWidth().height(KlyroUiMetrics.iosSliderTrack))
            }
        }
    )
}


/** Secondary actions use a tonal surface rather than a decorative gray outline.
 *  Native button semantics and a distinct press/focus/disabled state stay intact.
 */
@Composable
internal fun KlyroSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentAction: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalKlyroColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val base = if (accentAction) lerp(colors.key, colors.accent, .10f) else colors.key
    val container = when {
        focused && enabled -> lerp(base, colors.accent, .18f)
        else -> base
    }
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = KlyroUiMetrics.minTouch).klyroPressScale(pressed, enabled),
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        contentPadding = contentPadding,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = if (accentAction) colors.accent else colors.foreground,
            disabledContainerColor = colors.key.copy(alpha = .44f),
            disabledContentColor = colors.muted.copy(alpha = .58f)
        ),
        content = content
    )
}
