package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.OrynPaths
import com.oryn.terminal.workspace.AndroidProjectCheck
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun KlyroAndroidProjectDialog(
    folder: String, onFolderChange: (String) -> Unit, onDismiss: () -> Unit, onPackage: (String) -> Unit
) {
    val context = LocalContext.current
    var requested by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var result by remember { mutableStateOf<AndroidProjectCheck.Result?>(null) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(requested) {
        val folderToCheck = requested?.first ?: return@LaunchedEffect
        result = withContext(Dispatchers.IO) {
            runCatching {
                val paths = OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir))
                AndroidProjectCheck.check(paths.home, paths.prefix, folderToCheck)
            }.getOrElse { AndroidProjectCheck.Result(AndroidProjectCheck.Problem.FOLDER) }
        }
        loading = false
    }
    val colors = LocalKlyroColors.current
    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = colors.sheet,
            title = {
                Text(
                    text = stringResource(R.string.project_check_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.foreground
                )
            },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
                ) {
                    if (result == null && !loading) {
                        Text(
                            stringResource(R.string.project_check_explain),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted
                        )
                    }
                    val problem = result?.problem
                    OutlinedTextField(
                        value = folder,
                        onValueChange = { onFolderChange(it.take(512)); result = null },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !loading,
                        singleLine = true,
                        isError = problem == AndroidProjectCheck.Problem.FOLDER,
                        label = { Text(stringResource(R.string.project_check_folder)) },
                        placeholder = { Text("projects/Oryn") }
                    )
                    if (loading || result != null) Column(
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                    ) {
                        if (loading) {
                            Text(
                                stringResource(R.string.project_check_busy),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.foreground
                            )
                        }
                        result?.let { check ->
                            when (check.problem) {
                                AndroidProjectCheck.Problem.FOLDER -> ProjectCheckStatus(
                                    title = stringResource(R.string.project_check_invalid_title),
                                    detail = stringResource(R.string.project_check_invalid),
                                    status = ProjectCheckTone.ERROR
                                )
                                AndroidProjectCheck.Problem.NOT_GRADLE -> ProjectCheckStatus(
                                    title = stringResource(R.string.project_check_not_gradle_title),
                                    detail = stringResource(R.string.project_check_not_gradle),
                                    status = ProjectCheckTone.WARNING
                                )
                                null -> ProjectCheckResults(check, onPackage)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    enabled = folder.isNotBlank() && !loading,
                    onClick = {
                        loading = true
                        result = null
                        requested = folder.trim() to ((requested?.second ?: 0) + 1)
                    }
                ) { Text(stringResource(R.string.project_check_run)) }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.foreground),
                    onClick = onDismiss
                ) { Text(stringResource(R.string.project_check_back)) }
            }
        )
    }
}

private enum class ProjectCheckTone { READY, WARNING, ERROR }

@Composable
private fun ProjectCheckStatus(title: String, detail: String, status: ProjectCheckTone) {
    val colors = LocalKlyroColors.current
    val statusInk = when (status) {
        ProjectCheckTone.READY -> colors.foreground
        ProjectCheckTone.WARNING -> colors.warningInk
        ProjectCheckTone.ERROR -> colors.danger
    }
    Column(
        Modifier.padding(vertical = KlyroUiMetrics.spaceXs),
        verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = statusInk)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
}

@Composable
private fun ProjectCheckResults(check: AndroidProjectCheck.Result, onPackage: (String) -> Unit) {
    ProjectCheckStatus(
        title = stringResource(when {
            check.wrapper -> R.string.project_check_wrapper_title
            check.gradle -> R.string.project_check_gradle_title
            else -> R.string.project_check_no_gradle_title
        }),
        detail = stringResource(when {
            check.wrapper -> R.string.project_check_wrapper
            check.gradle -> R.string.project_check_gradle
            else -> R.string.project_check_no_gradle
        }),
        status = if (check.wrapper || check.gradle) ProjectCheckTone.READY else ProjectCheckTone.WARNING
    )
    if (!check.wrapper && !check.gradle) {
        ProjectPackageLink(stringResource(R.string.project_check_open_gradle)) { onPackage("gradle") }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    ProjectCheckStatus(
        title = stringResource(if (check.jdk) R.string.project_check_jdk_title else R.string.project_check_no_jdk_title),
        detail = stringResource(if (check.jdk) R.string.project_check_jdk else R.string.project_check_no_jdk),
        status = if (check.jdk) ProjectCheckTone.READY else ProjectCheckTone.WARNING
    )
    if (!check.jdk) {
        ProjectPackageLink(stringResource(R.string.project_check_open_jdk)) { onPackage("openjdk-17") }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    val sdk = check.compileSdk
    ProjectCheckStatus(
        title = stringResource(when {
            sdk == null -> R.string.project_check_sdk_unknown_title
            check.platform -> R.string.project_check_sdk_found_title
            else -> R.string.project_check_sdk_missing_title
        }),
        detail = if (sdk == null) stringResource(R.string.project_check_sdk_unknown)
            else stringResource(if (check.platform) R.string.project_check_sdk_found else R.string.project_check_sdk_missing, sdk),
        status = if (check.platform) ProjectCheckTone.READY else ProjectCheckTone.WARNING
    )
    Text(
        stringResource(R.string.project_check_no_build),
        style = MaterialTheme.typography.bodySmall,
        color = LocalKlyroColors.current.muted
    )
}

@Composable
private fun ProjectPackageLink(label: String, onClick: () -> Unit) {
    TextButton(
        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
        colors = ButtonDefaults.textButtonColors(contentColor = LocalKlyroColors.current.foreground),
        onClick = onClick
    ) { Text(label) }
}
