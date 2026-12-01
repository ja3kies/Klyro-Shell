package com.oryn.terminal.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.plugins.KlyroDevToolEntry
import com.oryn.terminal.plugins.KlyroDevToolsCatalog

private fun devToolIconRes(iconName: String): Int = when (iconName) {
    "wrench" -> R.drawable.hugeicons_wrench_01
    "refresh" -> R.drawable.hugeicons_reload
    "stethoscope" -> R.drawable.hugeicons_stethoscope
    "archive" -> R.drawable.hugeicons_archive
    "storage" -> R.drawable.hugeicons_database_01
    "cloud_upload" -> R.drawable.hugeicons_cloud_upload
    "cloud" -> R.drawable.hugeicons_cloud
    "folder" -> R.drawable.hugeicons_folder_01
    "folder_open" -> R.drawable.hugeicons_folder_open
    "git_branch" -> R.drawable.hugeicons_git_branch
    "git_diff" -> R.drawable.hugeicons_git_compare
    "git_log" -> R.drawable.hugeicons_history_01
    "search" -> R.drawable.hugeicons_search_01
    "cpu" -> R.drawable.hugeicons_cpu
    "coffee" -> R.drawable.hugeicons_coffee_01
    "build" -> R.drawable.hugeicons_hammer_01
    "tool" -> R.drawable.hugeicons_tool_01
    "help" -> R.drawable.hugeicons_help_circle
    else -> R.drawable.hugeicons_terminal
}

/**
 * Developer tools section within the command palette. Displays categorized,
 * searchable commands imported from external manifests or bundled definitions.
 *
 * All insertions go through the same insert-only path as built-in commands.
 * State-changing commands require explicit confirmation before insertion.
 */
@Composable
internal fun KlyroDevToolsSection(
    devToolEntries: List<KlyroDevToolEntry>,
    availableIds: Set<String>,
    favoriteIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onInsertCommand: (KlyroDevToolEntry, String?) -> Boolean,
    onRequestConfirmation: (KlyroDevToolEntry) -> Unit,
    onUnavailableFeedback: (KlyroDevToolEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalKlyroColors.current
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var argumentInput by remember { mutableStateOf("") }
    var selectedArgEntry by remember { mutableStateOf<String?>(null) }

    val categories = remember(devToolEntries) {
        devToolEntries.map { it.category }.distinct().sorted()
    }

    val filtered = remember(devToolEntries, categoryFilter, favoriteIds) {
        val base = if (categoryFilter == null) devToolEntries
        else devToolEntries.filter { it.category == categoryFilter }
        val (fav, rest) = base.partition { it.id in favoriteIds }
        fav + rest
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
        Text("Developer Tools", color = colors.muted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() })

        if (categories.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("All") },
                    modifier = Modifier.heightIn(min = 36.dp),
                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.tile,
                        labelColor = colors.foreground,
                        selectedContainerColor = colors.accent.copy(alpha = .17f),
                        selectedLabelColor = colors.foreground
                    )
                )
                categories.take(4).forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        label = { Text(cat, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.heightIn(min = 36.dp).weight(1f),
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.tile,
                            labelColor = colors.foreground,
                            selectedContainerColor = colors.accent.copy(alpha = .17f),
                            selectedLabelColor = colors.foreground
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Text("No developer tools imported. Use Settings > Plugins to import a manifest.",
                color = colors.muted, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(8.dp))
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filtered.forEach { entry ->
                    val isAvailable = entry.id in availableIds
                    val needsArg = entry.requiresArgument && selectedArgEntry == entry.id
                    val stateChanging = entry.stateChanging

                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable(
                            role = Role.Button,
                            onClickLabel = if (!isAvailable) "Requirements for ${entry.label}"
                                else if (stateChanging) "Review ${entry.label}"
                                else "Insert ${entry.label}",
                            onClick = {
                                if (!isAvailable) {
                                    onUnavailableFeedback(entry)
                                    return@clickable
                                }
                                if (entry.requiresArgument && selectedArgEntry != entry.id) {
                                    selectedArgEntry = entry.id
                                    argumentInput = ""
                                    return@clickable
                                }
                                if (stateChanging) {
                                    onRequestConfirmation(entry)
                                } else {
                                    val arg = if (entry.requiresArgument) argumentInput else null
                                    onInsertCommand(entry, arg)
                                    selectedArgEntry = null
                                    argumentInput = ""
                                }
                            }
                        ),
                        color = colors.tile,
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = KlyroUiMetrics.minTouch)
                                .padding(KlyroUiMetrics.spaceMd)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                            ) {
                                Icon(
                                    painterResource(devToolIconRes(entry.icon)),
                                    contentDescription = null,
                                    tint = if (!isAvailable) colors.warningInk else colors.muted,
                                    modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(entry.label, fontWeight = FontWeight.SemiBold,
                                        color = if (isAvailable) colors.foreground else colors.muted)
                                    Text(entry.description, color = colors.muted,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (stateChanging && isAvailable) {
                                    Text("Review", color = colors.warningInk,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                if (!isAvailable) {
                                    Text("Unavailable", color = colors.muted,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                val isFav = entry.id in favoriteIds
                                IconToggleButton(
                                    checked = isFav,
                                    onCheckedChange = { onToggleFavorite(entry.id) },
                                    modifier = Modifier.semantics {
                                        contentDescription = if (isFav)
                                            "Unfavorite ${entry.label}" else "Favorite ${entry.label}"
                                    }
                                ) {
                                    Icon(
                                        painterResource(
                                            if (isFav) R.drawable.ic_klyro_pin_filled
                                            else R.drawable.ic_klyro_pin
                                        ),
                                        contentDescription = null,
                                        tint = if (isFav) colors.accent else colors.muted,
                                        modifier = Modifier.size(KlyroUiMetrics.glyphSmall)
                                    )
                                }
                            }
                            if (needsArg) {
                                OutlinedTextField(
                                    value = argumentInput,
                                    onValueChange = { argumentInput = it.take(120) },
                                    label = { Text(entry.argumentHint.ifBlank { "argument" }) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
