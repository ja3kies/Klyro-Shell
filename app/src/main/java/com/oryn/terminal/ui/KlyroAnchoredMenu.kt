package com.oryn.terminal.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.oryn.terminal.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Short anchored actions or single choices; Material owns placement and scrolling. */
@Composable
internal fun KlyroAnchoredMenu(
    title: String,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = KlyroUiMetrics.menuWidth,
    maxHeight: Dp = KlyroUiMetrics.paletteListMax,
    singleChoice: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val window = LocalConfiguration.current
    val density = LocalDensity.current
    val imeHeight = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val width = minOf(maxWidth, window.screenWidthDp.dp - KlyroUiMetrics.spaceLg).coerceAtLeast(1.dp)
    val height = minOf(maxHeight, KlyroUiMetrics.paletteListMax,
        window.screenHeightDp.dp - imeHeight - KlyroUiMetrics.spaceLg)
        .coerceAtLeast(1.dp)
    val colors = LocalKlyroColors.current
    KlyroModalTheme {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier.widthIn(max = width).width(KlyroUiMetrics.menuWidth).heightIn(max = height)
                .then(if (singleChoice) Modifier.selectableGroup() else Modifier)
                .semantics { paneTitle = title },
            offset = DpOffset(0.dp, KlyroUiMetrics.spaceXs),
            shape = RoundedCornerShape(KlyroUiMetrics.selectedCorner),
            containerColor = colors.sheet,
            properties = PopupProperties(
                focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true
            ),
            content = content
        )
    }
}

@Composable
internal fun KlyroMenuChoice(
    label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    DropdownMenuItem(
        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).semantics {
            role = Role.RadioButton
            this.selected = selected
        },
        text = { Text(label, color = if (enabled) colors.foreground else colors.muted,
            fontWeight = if (selected) FontWeight.SemiBold else null) },
        enabled = enabled,
        trailingIcon = {
            if (selected) Icon(
                painterResource(R.drawable.hugeicons_tick_01),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
            ) else Spacer(Modifier.size(KlyroUiMetrics.glyphSmall))
        },
        onClick = onClick
    )
}

/** Return keyboard focus to a retained anchor without reopening the IME on touch. */
@Composable
internal fun rememberKlyroMenuFocusReturn(): Pair<FocusRequester, () -> Unit> {
    val focus = remember { FocusRequester() }
    val input = LocalInputModeManager.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    return focus to {
        if (input.inputMode == InputMode.Keyboard) {
            scope.launch {
                // The native popup may retain window focus until its exit completes.
                withTimeoutOrNull(400) {
                    withFrameNanos { }
                    while (view.isAttachedToWindow && !view.hasWindowFocus()) withFrameNanos { }
                    if (view.isAttachedToWindow && input.inputMode == InputMode.Keyboard) {
                        focus.requestFocus()
                    }
                }
            }
        }
    }
}
