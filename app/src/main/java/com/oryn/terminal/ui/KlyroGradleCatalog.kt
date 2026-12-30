package com.oryn.terminal.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.rotate
import com.oryn.terminal.rememberHomeMotionEnabled
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.plugins.InstallableKind
import com.oryn.terminal.plugins.KlyroGradlePortal
import com.oryn.terminal.plugins.KlyroGradlePortal.Featured
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

internal const val GRADLE_CATALOG_TAB = "GRADLE"

@Composable
internal fun KlyroCatalogTabs(category: String, enabled: Boolean, onSelect: (String) -> Unit) {
    val colors = LocalKlyroColors.current
    val names = listOf(InstallableKind.PACKAGE.name, InstallableKind.EXTENSION.name, GRADLE_CATALOG_TAB)
    val labels = listOf(InstallableKind.PACKAGE.label, InstallableKind.EXTENSION.label,
        stringResource(R.string.gradle_catalog_tab))
    val tabIndex = names.indexOf(category).coerceAtLeast(0)
    TabRow(selectedTabIndex = tabIndex, containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = colors.foreground, indicator = { positions ->
            TabRowDefaults.SecondaryIndicator(
                Modifier.tabIndicatorOffset(positions[tabIndex]), color = colors.accent)
        }) {
        labels.forEachIndexed { index, label ->
            Tab(selected = index == tabIndex, enabled = enabled,
                selectedContentColor = colors.accent, unselectedContentColor = colors.foreground,
                text = { Text(label) }, onClick = { if (index != tabIndex) onSelect(names[index]) })
        }
    }
}

private data class PortalRequest(val query: String, val attempt: Int)
private data class PortalOutcome(val request: PortalRequest, val ids: List<String>?)

@Composable
internal fun KlyroGradleCatalog(
    searchPortal: (String) -> List<String> = KlyroGradlePortal::search
) {
    val colors = LocalKlyroColors.current
    val uriHandler = LocalUriHandler.current
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var request by remember { mutableStateOf<PortalRequest?>(null) }
    var outcome by remember { mutableStateOf<PortalOutcome?>(null) }
    var expanded by rememberSaveable { mutableStateOf(Featured.VIEWLINT.name) }
    var linkFailed by remember { mutableStateOf(false) }
    val validQuery = KlyroGradlePortal.query(query)
    val current = request?.takeIf { it.query == validQuery }
    val result = outcome?.takeIf { it.request == current }

    fun submit() {
        val term = validQuery ?: return
        if (current != null && result == null) return
        request = PortalRequest(term, (request?.attempt ?: 0) + 1)
        focus.clearFocus()
    }

    fun open(url: String) {
        linkFailed = runCatching { uriHandler.openUri(url) }.isFailure
    }

    LaunchedEffect(current) {
        val lookup = current ?: return@LaunchedEffect
        val ids = try {
            runInterruptible(Dispatchers.IO) { searchPortal(lookup.query) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        outcome = PortalOutcome(lookup, ids)
    }

    Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(80); request = null; linkFailed = false },
            modifier = Modifier.fillMaxWidth().testTag("gradle-portal-query"),
            singleLine = true,
            label = { Text(stringResource(R.string.gradle_catalog_search)) },
            shape = KlyroUiMetrics.inputFieldShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.foreground, unfocusedTextColor = colors.foreground,
                focusedBorderColor = colors.accent, unfocusedBorderColor = colors.muted,
                focusedLabelColor = colors.accent, unfocusedLabelColor = colors.muted
            ),
            leadingIcon = {
                IconButton(onClick = ::submit, enabled = validQuery != null,
                    modifier = Modifier.testTag("gradle-portal-submit")) {
                    Icon(painterResource(R.drawable.hugeicons_search_01), stringResource(R.string.gradle_catalog_submit))
                }
            },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = ""; request = null; linkFailed = false }) {
                    Icon(painterResource(R.drawable.hugeicons_cancel_circle), stringResource(R.string.gradle_catalog_clear))
                }
            },
        )
        if (current == null) {
            Text(stringResource(R.string.gradle_catalog_search_hint), color = colors.muted,
                style = MaterialTheme.typography.bodySmall)
        } else {
            GradleHeading(R.string.gradle_catalog_results, R.string.gradle_catalog_online)
            val ids = result?.ids
            when {
                result == null -> KlyroWorkProgress(stringResource(R.string.gradle_catalog_loading))
                ids == null -> {
                    Text(stringResource(R.string.gradle_catalog_unavailable),
                        Modifier.testTag("gradle-portal-error").semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.muted)
                    GradleLink(R.string.gradle_catalog_retry, ::submit)
                }
                ids.isEmpty() -> Text(stringResource(R.string.gradle_catalog_empty),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.muted)
                else -> ids.forEach { id ->
                    val featured = Featured.entries.firstOrNull { it.id == id }
                    val url = KlyroGradlePortal.pluginUrl(id) ?: return@forEach
                    Surface(onClick = { open(url) }, modifier = Modifier.fillMaxWidth().testTag("gradle-result-$id"),
                        color = colors.tile, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                        border = BorderStroke(1.dp, colors.foreground.copy(alpha = .14f))) {
                        Row(Modifier.padding(KlyroUiMetrics.spaceMd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                            Column(Modifier.weight(1f)) {
                                Text(featured?.label ?: id, style = MaterialTheme.typography.titleSmall,
                                    color = colors.foreground)
                                if (featured != null) {
                                    Text(id, style = MaterialTheme.typography.bodySmall, color = colors.muted,
                                        fontFamily = FontFamily.Monospace)
                                    Text(stringResource(R.string.gradle_catalog_curated), color = colors.muted,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Icon(painterResource(R.drawable.hugeicons_arrow_up_right_01),
                                stringResource(R.string.gradle_catalog_open_portal), tint = colors.muted,
                                modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Text(stringResource(R.string.gradle_catalog_results_notice), color = colors.muted,
                style = MaterialTheme.typography.bodySmall)
            KlyroGradlePortal.searchUrl(current.query)?.let { url ->
                GradleLink(R.string.gradle_catalog_open_portal) { open(url) }
            }
        }

        GradleHeading(R.string.gradle_catalog_curated, R.string.gradle_catalog_offline)
        val gradleMotionEnabled = rememberHomeMotionEnabled()
        Featured.entries.forEach { entry ->
            val shown = expanded == entry.name
            val chevronRotation by animateFloatAsState(
                if (shown) 90f else 0f,
                if (gradleMotionEnabled) tween(180) else snap(),
                label = "gradle-featured-chevron")
            Surface(
                modifier = Modifier.fillMaxWidth(), color = colors.tile,
                shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                border = BorderStroke(1.dp, colors.foreground.copy(alpha = .14f))
            ) {
                Column {
                    Surface(onClick = { expanded = if (shown) "" else entry.name },
                        modifier = Modifier.fillMaxWidth().testTag("gradle-featured-${entry.name}"),
                        color = colors.tile) {
                        Row(Modifier.padding(KlyroUiMetrics.spaceMd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.label, color = colors.foreground, style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(when (entry) {
                                    Featured.VIEWLINT -> R.string.gradle_catalog_viewlint
                                    Featured.DETEKT -> R.string.gradle_catalog_detekt
                                    Featured.SPOTLESS -> R.string.gradle_catalog_spotless
                                }), color = colors.muted, style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(painterResource(R.drawable.hugeicons_chevron_right),
                                null, tint = colors.muted,
                                modifier = Modifier.size(20.dp).rotate(chevronRotation))
                        }
                    }
                    if (shown) GradleDeclaration(entry) {
                        open(when (entry) {
                            Featured.VIEWLINT -> "https://github.com/dev-vikas-soni/viewlint#requirements-and-compatibility"
                            Featured.DETEKT -> "https://detekt.dev/docs/1.23.8/gettingstarted/gradle/"
                            Featured.SPOTLESS -> "https://github.com/diffplug/spotless/tree/main/plugin-gradle"
                        })
                    }
                }
            }
        }
        if (linkFailed) Text(stringResource(R.string.gradle_catalog_link_failed),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.warningInk)
    }
}

@Composable
private fun GradleHeading(title: Int, subtitle: Int) {
    val colors = LocalKlyroColors.current
    Column(Modifier.padding(top = KlyroUiMetrics.spaceXs)) {
        Text(stringResource(title), Modifier.semantics { heading() },
            color = colors.foreground, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(subtitle), color = colors.muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun GradleLink(label: Int, onClick: () -> Unit) {
    val colors = LocalKlyroColors.current
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
        Text(stringResource(label), color = colors.foreground, textDecoration = TextDecoration.Underline)
    }
}

@Composable
private fun GradleDeclaration(entry: Featured, openGuide: () -> Unit) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    var groovy by rememberSaveable(entry.name) { mutableStateOf(false) }
    var copied by remember(entry.name, groovy) { mutableStateOf<Boolean?>(null) }
    val declaration = entry.declaration(groovy)
    Column(Modifier.padding(horizontal = KlyroUiMetrics.spaceMd),
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
        Text(stringResource(R.string.gradle_catalog_project), color = colors.muted,
            style = MaterialTheme.typography.labelLarge)
        Text(stringResource(when (entry) {
            Featured.VIEWLINT -> R.string.gradle_catalog_viewlint_requirements
            Featured.DETEKT -> R.string.gradle_catalog_detekt_requirements
            Featured.SPOTLESS -> R.string.gradle_catalog_spotless_requirements
        }), color = colors.muted, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            CatalogFilter("Kotlin DSL", !groovy, true) { groovy = false }
            CatalogFilter("Groovy DSL", groovy, true) { groovy = true }
        }
        Surface(color = colors.sheet, shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
            border = BorderStroke(1.dp, colors.foreground.copy(alpha = .14f))) {
            Row(Modifier.fillMaxWidth().padding(start = KlyroUiMetrics.spaceSm),
                verticalAlignment = Alignment.CenterVertically) {
                Text(declaration, Modifier.weight(1f).padding(vertical = KlyroUiMetrics.spaceXs),
                    color = colors.foreground, fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                IconButton(onClick = {
                    copied = runCatching {
                        checkNotNull(context.getSystemService(ClipboardManager::class.java))
                            .setPrimaryClip(ClipData.newPlainText("Gradle", declaration))
                    }.isSuccess
                }, modifier = Modifier.testTag("gradle-copy-declaration").size(KlyroUiMetrics.minTouch)) {
                    Icon(painterResource(if (copied == true) R.drawable.hugeicons_tick_01 else R.drawable.hugeicons_copy_01),
                        stringResource(R.string.gradle_catalog_copy), tint = colors.foreground,
                        modifier = Modifier.size(20.dp))
                }
            }
        }
        copied?.let {
            Text(stringResource(if (it) R.string.plugin_package_command_copied else R.string.plugin_package_command_copy_error),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.muted)
        }
        GradleLink(R.string.gradle_catalog_guide, openGuide)
    }
}
