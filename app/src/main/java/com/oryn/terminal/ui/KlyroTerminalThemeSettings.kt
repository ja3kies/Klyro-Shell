package com.oryn.terminal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.oryn.terminal.R
import com.oryn.terminal.plugins.KlyroTerminalPackState
import com.oryn.terminal.plugins.KlyroTerminalPacks
import com.oryn.terminal.plugins.TerminalPackEntry
import com.oryn.terminal.plugins.TerminalPackKind
import com.oryn.terminal.plugins.TerminalThemeFamily
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val terminalThemes = KlyroTerminalPacks.entries.filter { it.kind == TerminalPackKind.THEME }
private enum class ThemeDialog { PICKER, CATALOG }

@Composable
internal fun KlyroTerminalThemeSettings() {
    val context = LocalContext.current
    val colors = LocalKlyroColors.current
    val settings = remember(context) { KlyroTerminalPackPreferences(context) }
    val packs = rememberTerminalPackState()
    val scope = rememberCoroutineScope()
    val available = terminalThemes.filter { it.id in packs.installed }
    val current = available.firstOrNull { it.id == packs.theme }
    var dialog by rememberSaveable { mutableStateOf<ThemeDialog?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }

    fun save(transform: (KlyroTerminalPackState) -> KlyroTerminalPackState, completed: () -> Unit) {
        if (saving) return
        saving = true
        saveFailed = false
        scope.launch {
            try {
                withContext(Dispatchers.IO) { settings.update(transform) }
                completed()
            } catch (_: IOException) {
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }

    fun dismiss() {
        if (!saving) {
            saveFailed = false
            dialog = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
        ThemeEntryRow(
            name = stringResource(R.string.terminal_theme_title),
            supporting = current?.name ?: stringResource(R.string.terminal_theme_default),
            modifier = Modifier.testTag("terminal-theme-picker"),
            enabled = !saving
        ) { dialog = ThemeDialog.PICKER }
        TextButton(
            onClick = { dialog = ThemeDialog.CATALOG },
            enabled = !saving,
            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).testTag("terminal-theme-browse")
        ) { Text(stringResource(R.string.terminal_theme_browse), color = colors.accent) }
    }

    when (dialog) {
        ThemeDialog.PICKER -> {
            fun select(id: String?) {
                save({ it.selectTheme(id) }) { dialog = null }
            }
            KlyroModalTheme {
                AlertDialog(
                    onDismissRequest = ::dismiss,
                    properties = themeDialogProperties(saving),
                    shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
                    containerColor = colors.sheet,
                    titleContentColor = colors.foreground,
                    textContentColor = colors.foreground,
                    title = { Text(stringResource(R.string.terminal_theme_choose)) },
                    text = {
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 320.dp).selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                        ) {
                            item {
                                ThemeSelectionRow(
                                    stringResource(R.string.terminal_theme_default),
                                    description = stringResource(R.string.terminal_theme_default_help),
                                    selected = current == null,
                                    enabled = !saving,
                                    modifier = Modifier.testTag("terminal-theme-default")
                                ) { select(null) }
                            }
                            if (available.isEmpty()) item {
                                Text(stringResource(R.string.terminal_theme_no_installed), color = colors.muted)
                            }
                            items(available, key = { it.id }) { theme ->
                                ThemeSelectionRow(
                                    theme.name,
                                    description = theme.themeFamily?.let { stringResource(it.labelResource()) },
                                    selected = current?.id == theme.id,
                                    enabled = !saving,
                                    modifier = Modifier.testTag("terminal-theme-choice-${theme.id}")
                                ) { select(theme.id) }
                            }
                            if (saveFailed) item { ThemeWriteError() }
                        }
                    },
                    dismissButton = {
                        if (packs.themeHistory.isNotEmpty()) TextButton(
                            onClick = { save({ it.restore(TerminalPackKind.THEME) }) { dialog = null } },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)
                        ) { Text(stringResource(R.string.terminal_theme_restore)) }
                    },
                    confirmButton = {
                        ThemeDialogButton(stringResource(R.string.terminal_theme_catalog_close), !saving, ::dismiss)
                    }
                )
            }
        }
        ThemeDialog.CATALOG -> KlyroTerminalThemeCatalogDialog(
            packs = packs,
            saving = saving,
            saveFailed = saveFailed,
            onClearError = { saveFailed = false },
            onInstall = { id -> save({ it.install(id) }) {} },
            onDismiss = ::dismiss
        )
        null -> Unit
    }
}

@Composable
private fun KlyroTerminalThemeCatalogDialog(
    packs: KlyroTerminalPackState,
    saving: Boolean,
    saveFailed: Boolean,
    onClearError: () -> Unit,
    onInstall: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalKlyroColors.current
    var inspectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val inspected = terminalThemes.firstOrNull { it.id == inspectedId }
    val installed = inspected?.id in packs.installed
    val applied = inspected != null && inspected.id == packs.theme
    val listState = rememberLazyListState()
    val backLabel = stringResource(R.string.terminal_theme_catalog_back)
    fun back() {
        if (saving) return
        onClearError()
        if (inspected != null) inspectedId = null else onDismiss()
    }

    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = ::back,
            properties = themeDialogProperties(saving),
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = colors.sheet,
            titleContentColor = colors.foreground,
            textContentColor = colors.foreground,
            title = { Text(inspected?.name ?: stringResource(R.string.terminal_theme_catalog_title)) },
            text = {
                if (inspected == null) {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 392.dp).testTag("terminal-theme-catalog"),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
                    ) {
                        item { Text(stringResource(R.string.terminal_theme_catalog_introduction), color = colors.muted) }
                        TerminalThemeFamily.entries.forEach { family ->
                            item("family-${family.name}") {
                                Text(stringResource(family.labelResource()),
                                    Modifier.padding(top = KlyroUiMetrics.spaceSm).semantics { heading() },
                                    color = colors.foreground, style = MaterialTheme.typography.titleSmall)
                            }
                            items(terminalThemes.filter { it.themeFamily == family }, key = { it.id }) { theme ->
                                val status = themeInstallStatus(theme.id, packs)
                                KlyroTerminalThemeCard(theme.id, theme.name, status,
                                    Modifier.testTag("terminal-theme-catalog-${theme.id}"), !saving) {
                                    onClearError()
                                    inspectedId = theme.id
                                }
                            }
                        }
                    }
                } else Column(
                    Modifier.fillMaxWidth().heightIn(max = 336.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    KlyroTerminalThemeDetails(inspected.id, inspected.description, installed, applied)
                    if (saveFailed) ThemeWriteError()
                }
            },
            dismissButton = {
                if (inspected != null) {
                    ThemeDialogButton(backLabel, !saving, ::back)
                }
            },
            confirmButton = {
                val id = inspected?.id
                when {
                    id == null -> ThemeDialogButton(stringResource(R.string.terminal_theme_catalog_close), !saving, onDismiss)
                    !installed -> Button(
                        onClick = { onInstall(id) },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).testTag("terminal-theme-install-$id")
                    ) { Text(stringResource(R.string.terminal_theme_install)) }
                    else -> Unit
                }
            }
        )
    }
}

private fun themeDialogProperties(saving: Boolean) =
    DialogProperties(dismissOnBackPress = !saving, dismissOnClickOutside = !saving)

@Composable
internal fun themeInstallStatus(id: String, packs: KlyroTerminalPackState): String? = when {
    id == packs.theme -> stringResource(R.string.terminal_theme_applied)
    id in packs.installed -> stringResource(R.string.terminal_theme_installed)
    else -> null
}

private fun TerminalThemeFamily.labelResource(): Int = when (this) {
    TerminalThemeFamily.DARK -> R.string.terminal_theme_family_dark
    TerminalThemeFamily.LIGHT -> R.string.terminal_theme_family_light
    TerminalThemeFamily.OLED -> R.string.terminal_theme_family_oled
    TerminalThemeFamily.HIGH_CONTRAST -> R.string.terminal_theme_family_high_contrast
}

@Composable
internal fun KlyroTerminalThemeDetails(id: String, description: String, installed: Boolean, applied: Boolean) {
    val colors = LocalKlyroColors.current
    if (description.isNotBlank()) Text(description)
    TerminalThemePreview(id, compact = false)
    val hint = when {
        applied -> R.string.terminal_theme_applied_hint
        installed -> R.string.terminal_theme_installed_hint
        else -> R.string.terminal_theme_catalog_introduction
    }
    Text(stringResource(hint), color = colors.muted,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/**
 * A terminal theme is comparable before its detail dialog opens. The same
 * preview component is used in the main catalog and the theme-only browser.
 */
@Composable
internal fun KlyroTerminalThemeCard(
    id: String,
    name: String,
    status: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        color = colors.tile,
        contentColor = colors.foreground
    ) {
        Column(
            modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(KlyroUiMetrics.spaceSm),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    if (status != null) {
                        Text(status, style = MaterialTheme.typography.labelMedium, color = colors.accent)
                    }
                }
                Icon(painterResource(R.drawable.hugeicons_chevron_right), null, tint = colors.muted,
                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
            }
            TerminalThemePreview(id, compact = true)
        }
    }
}

@Composable
private fun TerminalThemePreview(id: String, compact: Boolean) {
    val theme = KlyroTerminalPacks.theme(id) ?: return
    fun color(hex: String) = Color(android.graphics.Color.parseColor(hex))
    val previewSemantics = if (compact) {
        // The example is decorative: announce the theme and its install state, not "ls" 14 times.
        Modifier.clearAndSetSemantics { testTag = "terminal-theme-inline-$id" }
    } else Modifier
    Column(
        previewSemantics.fillMaxWidth()
            .background(color(theme.background), RoundedCornerShape(KlyroUiMetrics.controlCorner))
            .padding(horizontal = KlyroUiMetrics.spaceMd,
                vertical = if (compact) KlyroUiMetrics.spaceXs else KlyroUiMetrics.spaceMd),
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs),
            verticalAlignment = Alignment.CenterVertically) {
            Text("❯ ls", color = color(theme.foreground), fontFamily = FontFamily.Monospace,
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge)
            Box(Modifier.size(width = 4.dp, height = 14.dp).background(color(theme.cursor)))
        }
        if (!compact) {
            Text("documents  projects", color = color(theme.ansi[4]), fontFamily = FontFamily.Monospace)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (slot in 1..6) {
                    Box(Modifier.weight(1f).heightIn(min = 5.dp).background(color(theme.ansi[slot]),
                        RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}

@Composable
private fun ThemeEntryRow(name: String, supporting: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        color = colors.tile,
        contentColor = colors.foreground
    ) {
        Row(
            modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = KlyroUiMetrics.spaceMd, vertical = KlyroUiMetrics.spaceXs),
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(supporting, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Icon(painterResource(R.drawable.hugeicons_chevron_right), null, tint = colors.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        }
    }
}

@Composable
private fun ThemeSelectionRow(
    name: String, description: String?, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val colors = LocalKlyroColors.current
    Row(modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = KlyroUiMetrics.spaceXs, vertical = KlyroUiMetrics.spaceXs),
        horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null, enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = colors.accent, unselectedColor = colors.muted))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
            description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted) }
        }
    }
}

@Composable
private fun ThemeWriteError() {
    Text(stringResource(R.string.terminal_theme_save_error), color = LocalKlyroColors.current.danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun ThemeDialogButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
        Text(label, color = LocalKlyroColors.current.accent)
    }
}
